package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.MealType
import app.mealie.client.data.PlanEntry
import app.mealie.client.data.Quantities
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.Rules
import app.mealie.client.data.attempt
import app.mealie.client.data.ruleFilter
import app.mealie.client.data.supports
import app.mealie.client.data.written
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.DishRow
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.NumberStyle
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** Everything one can do with a planned entry. */
@Composable
internal fun EntryTray(start: PlanEntry, vm: PlanVm) {
    val tray = LocalTray.current
    var entry by remember { mutableStateOf(start) }
    fun change(new: PlanEntry) {
        val old = entry
        entry = new
        vm.update(old, new)
    }
    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(6.dp),
    ) {
        TrayTitle(
            entry.recipe?.name ?: entry.title.ifBlank { stringResource(R.string.plan_entry_note) }
        )
        // Planned for the whole week: no day is selected.
        DayPicker(if (entry.endDate == null) LocalDate.parse(entry.date) else LocalDate.MIN) {
            vm.move(entry, it)
            tray.close()
        }
        FlowRow(
            Modifier.padding(vertical = 8.dp),
            Arrangement.spacedBy(8.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            MealType.entries.forEach { type ->
                Chip(stringResource(type.label), type == entry.entryType) {
                    if (type != entry.entryType) change(entry.copy(entryType = type))
                }
            }
            if (vm.store.session.server supports Feature.WholeWeek)
                Chip(
                    stringResource(R.string.plan_whole_week),
                    entry.endDate != null,
                    icon = Ic.CalendarDays,
                ) {
                    if (entry.endDate == null) {
                        val first = vm.weekOf(LocalDate.parse(entry.date))
                        val last = first.plusDays(6)
                        change(entry.copy(date = first.toString(), endDate = last.toString()))
                    } else change(entry.copy(endDate = null))
                }
        }
        if (entry.recipeId != null && vm.store.session.server supports Feature.PlanAmount)
            AmountRow(entry.recipeScale) { step ->
                change(entry.copy(recipeScale = entry.recipeScale + step))
            }
        if (entry.recipeId == null)
            NoteFields(entry) { title, text ->
                change(entry.copy(title = title, text = text))
                tray.close()
            }
        EntryActions(entry, vm)
    }
}

/** How often the recipe gets cooked, in steps of a half. */
@Composable
private fun AmountRow(scale: Double, onStep: (Double) -> Unit) =
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.plan_amount),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.plan_amount_sub),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        RoundButton(Ic.Minus, stringResource(R.string.plan_less), size = 38.dp) {
            if (scale > 0.5) onStep(-0.5)
        }
        MorphText(
            "${Quantities.format(scale, false)}×",
            Modifier.widthIn(min = 40.dp),
            style = NumberStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize),
        )
        RoundButton(Ic.Plus, stringResource(R.string.plan_more), size = 38.dp) {
            onStep(0.5)
        }
    }

/** Title and text of a free note; the save button appears once something has changed. */
@Composable
private fun ColumnScope.NoteFields(entry: PlanEntry, onSave: (String, String) -> Unit) {
    var title by remember { mutableStateOf(entry.title) }
    var text by remember { mutableStateOf(entry.text) }
    Group {
        TextRow(
            stringResource(R.string.word_title),
            title,
            { title = it },
            hint = stringResource(R.string.plan_note_title_hint),
            divider = true,
            keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
        TextRow(
            stringResource(R.string.plan_entry_note),
            text,
            { text = it },
            hint = stringResource(R.string.plan_note_text_hint),
            singleLine = false,
            keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
    }
    Fold(title != entry.title || text != entry.text) {
        PillButton(
            stringResource(R.string.action_save),
            Modifier.fillMaxWidth().padding(top = 10.dp),
            enabled = title.isNotBlank() || text.isNotBlank(),
        ) {
            onSave(title.trim(), text.trim())
        }
    }
}

@Composable
private fun ColumnScope.EntryActions(entry: PlanEntry, vm: PlanVm) {
    val tray = LocalTray.current
    if (vm.beside(entry, -1) != null)
        MenuRow(Ic.ArrowUp, stringResource(R.string.plan_move_up)) {
            vm.shift(entry, -1)
            tray.close()
        }
    if (vm.beside(entry, 1) != null)
        MenuRow(Ic.ArrowDown, stringResource(R.string.plan_move_down)) {
            vm.shift(entry, 1)
            tray.close()
        }
    MenuRow(
        Ic.Dices,
        if (entry.recipeId != null) stringResource(R.string.plan_reroll)
        else stringResource(R.string.plan_roll_recipe),
        modifier = Modifier.padding(top = 4.dp),
    ) {
        vm.reroll(entry)
        tray.close()
    }
    if (entry.recipeId != null)
        MenuRow(Ic.ShoppingBasket, stringResource(R.string.plan_entry_to_shopping)) {
            tray.open { ToShoppingTray(listOf(entry.recipeId to entry.recipeScale)) }
        }
    MenuRow(Ic.Trash, stringResource(R.string.plan_remove), MaterialTheme.colorScheme.error) {
        vm.remove(entry)
        tray.drop()
    }
}

/** Tapping a meal rolls the dice right away. */
@Composable
internal fun DiceTray(day: LocalDate, vm: PlanVm) {
    val nav = LocalNav.current
    val tray = LocalTray.current
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.plan_roll_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            when (day) {
                LocalDate.now() -> stringResource(R.string.plan_roll_today)
                LocalDate.now().plusDays(1) -> stringResource(R.string.plan_roll_tomorrow)
                else -> stringResource(R.string.plan_roll_on, day.dayOfWeek.written())
            },
            Modifier.padding(bottom = 10.dp),
            MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MealType.entries.forEach { type ->
                Chip(stringResource(type.label), false) {
                    vm.dice(day, type)
                    tray.close()
                }
            }
        }
        MenuRow(
            Ic.SlidersHorizontal,
            stringResource(R.string.plan_roll_rules),
            modifier = Modifier.padding(top = 8.dp),
            chevron = true,
        ) {
            tray.close()
            nav.go(Route.Panel(Route.Sub.Rules))
        }
    }
}

/** Picks a recipe or writes a free note for a day. */
@Composable
internal fun PickTray(day: LocalDate, vm: PlanVm) {
    val tray = LocalTray.current
    val scope = rememberCoroutineScope()
    val store = vm.store
    val pager = remember { RecipePager(store, scope) }
    var text by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(MealType.Dinner) }
    var whole by remember { mutableStateOf(false) }
    // The rules for rolling can apply here as well, if wanted.
    var rules by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var strict by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        attempt { store.api.all("households/mealplans/rules") }.onSuccess { rules = it }
    }
    val where = remember(rules, type, whole) { ruleFilter(rules, day.takeIf { !whole }, type) }
    LaunchedEffect(text, where, strict) {
        if (text.isNotEmpty()) delay(200)
        pager.load(RecipeQuery(search = text, where = where.takeIf { strict }))
    }
    fun add(recipeId: String?, title: String) {
        val first = if (whole) vm.weekOf(day) else day
        val last = if (whole) first.plusDays(6).toString() else null
        scope.launch {
            attempt { store.api.addPlan(first.toString(), type, recipeId, title, last) }
                .onSuccess {
                    vm.entries[it.id] = it
                    store.touchPlan()
                    tray.close()
                }
                .onFailure(store::fail)
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        val meal = stringResource(type.label)
        MorphText(
            if (whole) stringResource(R.string.plan_pick_title_week, meal)
            else stringResource(R.string.plan_pick_title, meal, day.dayName().text()),
            style = MaterialTheme.typography.headlineMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MealType.entries.forEach { option ->
                Chip(stringResource(option.label), option == type) { type = option }
            }
            if (store.session.server supports Feature.WholeWeek)
                Chip(stringResource(R.string.plan_whole_week), whole, icon = Ic.CalendarDays) {
                    whole = !whole
                }
            if (where != null)
                Chip(stringResource(R.string.plan_by_rules), strict, icon = Ic.SlidersHorizontal) {
                    strict = !strict
                }
        }
        Field(text, { text = it }, stringResource(R.string.plan_pick_hint), icon = Ic.Search)
        LazyColumn(
            Modifier.heightIn(max = 330.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (text.isNotBlank())
                item("note") {
                    MenuRow(
                        Ic.Pencil,
                        stringResource(R.string.plan_pick_note, text.trim()),
                        modifier = Modifier.animateItem(),
                    ) {
                        add(null, text.trim())
                    }
                }
            items(pager.items, key = { it.id }) { recipe ->
                DishRow(recipe, Modifier.animateItem(placementSpec = Springs.offset)) {
                    add(recipe.id, "")
                }
            }
        }
    }
}
