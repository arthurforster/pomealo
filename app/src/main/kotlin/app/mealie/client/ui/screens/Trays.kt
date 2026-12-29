package app.mealie.client.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.CookTimer
import app.mealie.client.data.Durations
import app.mealie.client.data.MealType
import app.mealie.client.data.Quantities
import app.mealie.client.data.ShoppingListSummary
import app.mealie.client.data.Txt
import app.mealie.client.data.label
import app.mealie.client.data.list
import app.mealie.client.data.obj
import app.mealie.client.data.plain
import app.mealie.client.data.plural
import app.mealie.client.data.str
import app.mealie.client.data.strings
import app.mealie.client.data.txt
import app.mealie.client.data.written
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.Waiting
import app.mealie.client.ui.components.shrink
import app.mealie.client.ui.motion.LiquidDial
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.rememberSlosh
import app.mealie.client.ui.rememberNow
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.NumberStyle
import java.time.LocalDate
import java.time.format.TextStyle
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** Fragt beim ersten Timer nach der Benachrichtigungs-Erlaubnis, nicht vorher. */
@Composable
fun rememberNotificationAsk(): () -> Unit {
    if (Build.VERSION.SDK_INT < 33) return {}
    val l = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return {
        if (
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
        )
            l.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/**
 * Eine Zutat, die auf die Liste kommt oder nicht. Was immer im Haus ist, ist von Anfang an
 * abgewählt.
 */
private class Part(val recipe: String, val o: JsonObject, on: Boolean) {
    var on by mutableStateOf(on)
}

@Composable
fun ToShoppingTray(recipes: List<Pair<String, Double>>) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val scope = rememberCoroutineScope()
    var lists by remember { mutableStateOf<List<ShoppingListSummary>?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        runCatching { app.api.shoppingLists() }
            .onSuccess { lists = it }
            .onFailure {
                app.store.fail(it)
                tray.close()
            }
    }
    var choosing by remember { mutableStateOf(false) }
    var parts by remember { mutableStateOf<List<Part>?>(null) }
    fun add(id: String) {
        if (busy != null) return
        busy = id
        scope.launch {
            runCatching {
                    app.api.addRecipesToShopping(
                        id,
                        recipes,
                        parts?.groupBy({ it.recipe }, { it.o to it.on })?.mapValues { (_, l) ->
                            l.filter { it.second }.map { it.first }
                        },
                    )
                }
                .onSuccess {
                    app.session.lastShoppingList = id
                    app.store.touchShopping()
                    app.store.say(
                        if (recipes.size == 1) txt(R.string.to_list_done)
                        else plural(R.plurals.to_list_done_many, recipes.size)
                    )
                    tray.close()
                }
                .onFailure {
                    app.store.fail(it)
                    busy = null
                }
        }
    }
    TrayPages(choosing, { if (it) 1 else 0 }) { p ->
        val l = parts
        if (!p)
            Column(Modifier.padding(24.dp)) {
                TrayTitle(stringResource(R.string.to_list_title))
                lists?.forEach { x ->
                    MenuRow(
                        Ic.ListChecks,
                        x.name ?: stringResource(R.string.to_list_unnamed),
                        sub = if (busy == x.id) stringResource(R.string.to_list_adding) else null,
                    ) {
                        add(x.id)
                    }
                }
                val name = stringResource(R.string.to_list_default_name)
                if (lists?.isEmpty() == true)
                    PillButton(
                        stringResource(R.string.to_list_new),
                        Modifier.fillMaxWidth(),
                        Ic.Plus,
                    ) {
                        scope.launch {
                            runCatching { app.api.createShoppingList(name) }
                                .onSuccess { add(it.id) }
                                .onFailure(app.store::fail)
                        }
                    }
                MenuRow(
                    Ic.SlidersHorizontal,
                    if (l == null) stringResource(R.string.to_list_choose)
                    else
                        pluralStringResource(
                            R.plurals.to_list_picked,
                            l.size,
                            l.size,
                            l.count { it.on },
                        ),
                    MaterialTheme.colorScheme.primary,
                    chevron = true,
                ) {
                    choosing = true
                }
            }
        else
            Column(Modifier.padding(24.dp)) {
                BackTitle(stringResource(R.string.to_list_need)) { choosing = false }
                LaunchedEffect(Unit) {
                    if (parts == null)
                        runCatching {
                            val mine = app.store.user.value?.householdSlug
                            recipes
                                .distinctBy { it.first }
                                .flatMap { (id, _) ->
                                    app.api.one("recipes/$id").list("recipeIngredient").map { o ->
                                        Part(
                                            id,
                                            o,
                                            mine == null ||
                                                mine !in
                                                    o.obj("food")
                                                        ?.strings("householdsWithIngredientFood")
                                                        .orEmpty(),
                                        )
                                    }
                                }
                        }
                            .onSuccess { parts = it }
                            .onFailure {
                                app.store.fail(it)
                                choosing = false
                            }
                }
                if (l == null) Waiting()
                else {
                    LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(l) { x ->
                            TickRow(
                                x.o
                                    .str("display")
                                    .ifBlank { x.o.str("note") }
                                    .ifBlank { stringResource(R.string.to_list_ingredient) },
                                x.on,
                            ) {
                                x.on = !x.on
                            }
                        }
                    }
                    PillButton(
                        stringResource(R.string.action_continue),
                        Modifier.fillMaxWidth().padding(top = 12.dp),
                        enabled = l.any { it.on },
                    ) {
                        choosing = false
                    }
                }
            }
    }
}

fun LocalDate.dayName(): Txt =
    when (this) {
        LocalDate.now() -> txt(R.string.date_today)
        LocalDate.now().plusDays(1) -> txt(R.string.date_tomorrow)
        else -> plain(dayOfWeek.label())
    }

@Composable
fun DayPicker(
    selected: LocalDate,
    days: List<LocalDate> = remember { List(14) { LocalDate.now().plusDays(it.toLong()) } },
    onSelect: (LocalDate) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    LazyRow(
        Modifier.bleed(24),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
    ) {
        items(days) { d ->
            val on = d == selected
            val bg by
                animateColorAsState(
                    if (on) c.primary else c.surfaceContainer,
                    Springs.fade(),
                    label = "bg",
                )
            val fg by
                animateColorAsState(
                    if (on) c.onPrimary else c.onSurface,
                    Springs.fade(),
                    label = "fg",
                )
            Column(
                Modifier.pressable(scale = 0.9f, haptic = HapticFeedbackType.SegmentTick) {
                        onSelect(d)
                    }
                    .width(58.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    d.dayOfWeek.label(TextStyle.SHORT_STANDALONE),
                    Modifier.padding(horizontal = 4.dp).shrink(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                    color = fg.copy(alpha = 0.75f),
                )
                Text(
                    Quantities.number(d.dayOfMonth.toDouble(), 0),
                    style =
                        NumberStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize),
                    color = fg,
                )
            }
        }
    }
}

/** Plant ein Rezept ein. Ohne [recipeId] wählt der Aufrufer das Rezept später. */
@Composable
fun ToPlanTray(recipeId: String, preset: LocalDate?) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val scope = rememberCoroutineScope()
    var day by remember { mutableStateOf(preset ?: LocalDate.now()) }
    var type by remember { mutableStateOf(MealType.Dinner) }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(16.dp)) {
        MorphText(
            when (day) {
                LocalDate.now() -> stringResource(R.string.to_plan_today)
                LocalDate.now().plusDays(1) -> stringResource(R.string.to_plan_tomorrow)
                else -> stringResource(R.string.to_plan_on, day.dayOfWeek.written())
            },
            style = MaterialTheme.typography.headlineMedium,
        )
        DayPicker(day) { day = it }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MealType.entries.forEach { t -> Chip(stringResource(t.label), t == type) { type = t } }
        }
        PillButton(
            stringResource(R.string.to_plan_add),
            Modifier.fillMaxWidth(),
            Ic.CalendarDays,
            loading = busy,
        ) {
            busy = true
            scope.launch {
                runCatching { app.api.addPlan(day.toString(), type, recipeId, "") }
                    .onSuccess {
                        app.store.touchPlan()
                        app.store.say(R.string.to_plan_done, day.dayName(), txt(type.label))
                        tray.close()
                    }
                    .onFailure {
                        app.store.fail(it)
                        busy = false
                    }
            }
        }
    }
}

@Composable
fun TimersTray() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val timers by app.timers.timers.collectAsStateWithLifecycle()
    LaunchedEffect(timers.isEmpty()) { if (timers.isEmpty()) tray.close() }
    Column(Modifier.padding(24.dp)) {
        TrayTitle(pluralStringResource(R.plurals.timers_title, timers.size, timers.size))
        Column(
            Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(12.dp),
        ) {
            timers.forEach { t -> key(t.id) { TimerCard(t) } }
        }
    }
}

@Composable
private fun TimerCard(t: CookTimer) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val now = rememberNow(!t.paused)
    val slosh = rememberSlosh(true)
    val done = t.done(now)
    Row(
        Modifier.fillMaxWidth()
            .background(c.surfaceContainer, RoundedCornerShape(20.dp))
            .padding(14.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        LiquidDial(
            { if (done) 1f else t.leftMillis() / t.total.toFloat() },
            slosh,
            if (done) c.secondary else c.primary,
            c.surfaceContainerHighest,
            Modifier.size(78.dp),
            5f,
        )
        Column(Modifier.weight(1f)) {
            MorphText(
                if (done) stringResource(R.string.timer_finished)
                else Durations.clock((t.leftMillis(now) + 999) / 1000),
                style =
                    NumberStyle.copy(fontSize = MaterialTheme.typography.headlineMedium.fontSize),
                mode = MorphMode.Digits,
            )
            Text(t.label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(
                t.recipeName,
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!done) {
                    RoundButton(
                        if (t.paused) Ic.PlayFilled else Ic.PauseFilled,
                        if (t.paused) stringResource(R.string.timers_resume)
                        else stringResource(R.string.timers_pause),
                        size = 42.dp,
                        container = c.surfaceContainerHighest,
                    ) {
                        app.timers.toggle(t.id)
                        slosh.kick(3f)
                    }
                }
                RoundButton(
                    if (done) Ic.Check else Ic.X,
                    stringResource(R.string.timers_remove),
                    size = 42.dp,
                    container = c.surfaceContainerHighest,
                ) {
                    app.timers.remove(t.id)
                }
            }
            Text(
                stringResource(R.string.timer_add_minute),
                pressIcon {
                        app.timers.addMinute(t.id)
                        slosh.kick(-4f)
                    }
                    .padding(6.dp)
                    .align(Alignment.CenterHorizontally),
                c.primary,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
