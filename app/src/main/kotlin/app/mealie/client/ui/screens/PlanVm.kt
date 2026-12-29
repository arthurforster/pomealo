package app.mealie.client.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mealie.client.data.Feature
import app.mealie.client.data.MealType
import app.mealie.client.data.PlanEntry
import app.mealie.client.data.Store
import app.mealie.client.data.attempt
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.supports
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Collections
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray

class PlanVm(val store: Store) : ViewModel() {
    /** The day the week starts on; a Monday for most people. */
    var monday by mutableStateOf(weekOf(LocalDate.now()))
        private set

    /** Every week loaded so far, so that changing weeks shows content at once. */
    val entries = mutableStateMapOf<Int, PlanEntry>()
    private var job: Job? = null

    init {
        load()
        viewModelScope.launch {
            store.planChanged.drop(1).collect {
                // The first day of the week may have been changed in the settings meanwhile.
                val start = weekOf(monday.plusDays(3))
                if (start != monday) monday = start
                load()
            }
        }
        viewModelScope.launch { adoptWeekStart() }
    }

    /** Takes over the first day of the week from the household preferences. */
    private suspend fun adoptWeekStart() {
        val session = store.session
        val day =
            attempt { store.api.one("households/preferences").int("firstDayOfWeek") }.getOrNull()
                ?: return
        if (day != session.weekStart && (day != 0 || session.weekChosen)) {
            session.weekStart = day
            monday = weekOf(LocalDate.now())
            load()
        }
    }

    /** First day of the week [day] is in. Mealie counts Sunday as 0. */
    fun weekOf(day: LocalDate): LocalDate {
        val start = store.session.weekStart.let { if (it == 0) 7 else it }
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.of(start)))
    }

    fun week(start: LocalDate) {
        monday = start
        load()
    }

    fun of(day: LocalDate): List<PlanEntry> {
        val date = day.toString()
        return entries.values.filter { it.date == date && it.endDate == null }.inOrder()
    }

    /** Planned for the whole week starting at [start], without a fixed day. */
    fun whole(start: LocalDate): List<PlanEntry> {
        val first = start.toString()
        val last = start.plusDays(6).toString()
        return entries.values
            .filter { it.endDate != null && it.date <= last && it.endDate >= first }
            .inOrder()
    }

    private fun List<PlanEntry>.inOrder() =
        sortedWith(compareBy({ it.entryType.ordinal }, { it.position }, { it.id }))

    /** Loads the current week along with its neighbours. */
    fun load() {
        job?.cancel()
        val from = monday.minusDays(7).toString()
        val to = monday.plusDays(13).toString()
        job = viewModelScope.launch {
            attempt { store.api.plan(from, to, true) }
                .onSuccess { loaded ->
                    val ids = loaded.mapTo(HashSet()) { it.id }
                    entries.keys
                        .filter { entries[it]!!.date in from..to && it !in ids }
                        .forEach { entries.remove(it) }
                    loaded.forEach { entries[it.id] = it }
                }
                .onFailure(store::fail)
        }
    }

    /** What stands in the same place as [entry]: on its day, or for the same whole week. */
    private fun around(entry: PlanEntry): List<PlanEntry> {
        val day = LocalDate.parse(entry.date)
        return if (entry.endDate == null) of(day) else whole(day).filter { it.date == entry.date }
    }

    /** The neighbour of the same meal that [entry] can swap places with. */
    fun beside(entry: PlanEntry, by: Int): PlanEntry? {
        val list = around(entry)
        val neighbour = list.getOrNull(list.indexOfFirst { it.id == entry.id } + by) ?: return null
        return neighbour.takeIf {
            it.entryType == entry.entryType && store.session.server supports Feature.PlanOrder
        }
    }

    fun shift(entry: PlanEntry, by: Int) {
        val old = around(entry)
        val from = old.indexOfFirst { it.id == entry.id }
        val to = from + by
        if (from < 0 || to !in old.indices) return
        val new = old.toMutableList()
        Collections.swap(new, from, to)
        new.forEachIndexed { n, moved -> entries[moved.id] = moved.copy(position = n) }
        viewModelScope.launch {
            attempt {
                val order =
                    json(
                        "date" to entry.date,
                        "endDate" to entry.endDate,
                        "entryIds" to new.map { it.id },
                    )
                store.api.call("PUT", "households/mealplans/reorder", JsonArray(listOf(order)))
            }
                .onSuccess { store.touchPlan() }
                .onFailure {
                    old.forEach { entries[it.id] = it }
                    store.fail(it)
                }
        }
    }

    fun move(entry: PlanEntry, day: LocalDate) =
        update(entry, entry.copy(date = day.toString(), endDate = null))

    fun update(entry: PlanEntry, new: PlanEntry) {
        entries[entry.id] = new
        viewModelScope.launch {
            attempt { store.api.updatePlan(new) }
                .onSuccess { store.touchPlan() }
                .onFailure {
                    entries[entry.id] = entry
                    store.fail(it)
                }
        }
    }

    fun remove(entry: PlanEntry) {
        entries.remove(entry.id)
        viewModelScope.launch {
            attempt { store.api.deletePlan(entry.id) }
                .onSuccess { store.touchPlan() }
                .onFailure {
                    entries[entry.id] = entry
                    store.fail(it)
                }
        }
    }

    /**
     * Mealie rolls without a memory. Whatever is already planned that day is therefore rolled again
     * a few times.
     */
    private suspend fun roll(date: String, type: MealType, end: String? = null): PlanEntry {
        val there =
            entries.values.filter { it.date == date }.mapNotNullTo(HashSet()) { it.recipeId }
        var rolled = store.api.randomPlan(date, type, end)
        repeat(4) {
            if (rolled.recipeId !in there) return rolled
            val old = rolled
            rolled = store.api.randomPlan(date, type, end)
            attempt { store.api.deletePlan(old.id) }
        }
        return rolled
    }

    fun dice(day: LocalDate, type: MealType) {
        viewModelScope.launch {
            attempt { roll(day.toString(), type) }
                .onSuccess {
                    entries[it.id] = it
                    store.touchPlan()
                }
                .onFailure(store::fail)
        }
    }

    /** Rolls again: old dish out, new one in. */
    fun reroll(entry: PlanEntry) {
        viewModelScope.launch {
            attempt { roll(entry.date, entry.entryType, entry.endDate) }
                .onSuccess {
                    entries[it.id] = it
                    entries.remove(entry.id)
                    attempt { store.api.deletePlan(entry.id) }
                    store.touchPlan()
                }
                .onFailure(store::fail)
        }
    }
}
