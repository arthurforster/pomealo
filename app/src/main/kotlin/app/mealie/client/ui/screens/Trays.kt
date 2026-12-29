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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.data.CookTimer
import app.mealie.client.data.Durations
import app.mealie.client.data.MealType
import app.mealie.client.data.ShoppingListSummary
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.motion.LiquidDial
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.rememberSlosh
import app.mealie.client.ui.rememberNow
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.NumberStyle
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Fragt beim ersten Timer nach der Benachrichtigungs-Erlaubnis, nicht vorher. */
@Composable
fun rememberNotificationAsk(): () -> Unit {
    if (Build.VERSION.SDK_INT < 33) return {}
    val l = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return {
        if (ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) l.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@Composable
fun ToShoppingTray(recipes: List<Pair<String, Double>>) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val scope = rememberCoroutineScope()
    var lists by remember { mutableStateOf<List<ShoppingListSummary>?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { runCatching { app.api.shoppingLists() }.onSuccess { lists = it }.onFailure { app.store.fail(it); tray.close() } }
    fun add(id: String) {
        if (busy != null) return
        busy = id
        scope.launch {
            runCatching { app.api.addRecipesToShopping(id, recipes) }.onSuccess {
                app.session.lastShoppingList = id; app.store.touchShopping()
                app.store.say(if (recipes.size == 1) "Zutaten stehen auf der Liste" else "Zutaten aus ${recipes.size} Rezepten hinzugefügt"); tray.close()
            }.onFailure { app.store.fail(it); busy = null }
        }
    }
    Column(Modifier.padding(24.dp)) {
        TrayTitle("Auf welche Liste?")
        lists?.forEach { l -> MenuRow(Ic.ListChecks, l.name ?: "Liste", sub = if (busy == l.id) "Wird hinzugefügt" else null) { add(l.id) } }
        if (lists?.isEmpty() == true) PillButton("Neue Liste anlegen", Modifier.fillMaxWidth(), Ic.Plus) {
            scope.launch { runCatching { app.api.createShoppingList("Einkauf") }.onSuccess { add(it.id) }.onFailure(app.store::fail) }
        }
    }
}

fun LocalDate.dayName(): String = when (this) {
    LocalDate.now() -> "Heute"; LocalDate.now().plusDays(1) -> "Morgen"
    else -> dayOfWeek.getDisplayName(TextStyle.FULL, Locale.GERMAN)
}

@Composable
fun DayPicker(selected: LocalDate, days: List<LocalDate> = remember { List(14) { LocalDate.now().plusDays(it.toLong()) } }, onSelect: (LocalDate) -> Unit) {
    val c = MaterialTheme.colorScheme
    LazyRow(Modifier.bleed(24), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 24.dp)) {
        items(days) { d ->
            val on = d == selected
            val bg by animateColorAsState(if (on) c.primary else c.surfaceContainer, Springs.fade(), label = "bg")
            val fg by animateColorAsState(if (on) c.onPrimary else c.onSurface, Springs.fade(), label = "fg")
            Column(
                Modifier.pressable(scale = 0.9f, haptic = HapticFeedbackType.SegmentTick) { onSelect(d) }.width(58.dp).clip(RoundedCornerShape(16.dp)).background(bg).padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.GERMAN).trimEnd('.'), style = MaterialTheme.typography.labelMedium, color = fg.copy(alpha = 0.75f))
                Text("${d.dayOfMonth}", style = NumberStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize), color = fg)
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
        MorphText("${day.dayName()} kochen", style = MaterialTheme.typography.headlineMedium)
        DayPicker(day) { day = it }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { MealType.entries.forEach { t -> Chip(t.label, t == type) { type = t } } }
        PillButton("Einplanen", Modifier.fillMaxWidth(), Ic.CalendarDays, loading = busy) {
            busy = true
            scope.launch {
                runCatching { app.api.addPlan(day.toString(), type, recipeId, "") }
                    .onSuccess { app.store.touchPlan(); app.store.say("Eingeplant: ${day.dayName()}, ${type.label}"); tray.close() }
                    .onFailure { app.store.fail(it); busy = false }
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
        TrayTitle(if (timers.size == 1) "Timer" else "${timers.size} Timer")
        Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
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
    Row(Modifier.fillMaxWidth().background(c.surfaceContainer, RoundedCornerShape(20.dp)).padding(14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        LiquidDial({ if (done) 1f else t.leftMillis() / t.total.toFloat() }, slosh, if (done) c.secondary else c.primary, c.surfaceContainerHighest, Modifier.size(78.dp), 5f)
        Column(Modifier.weight(1f)) {
            MorphText(if (done) "Fertig" else Durations.clock((t.leftMillis(now) + 999) / 1000), style = NumberStyle.copy(fontSize = MaterialTheme.typography.headlineMedium.fontSize), mode = MorphMode.Digits)
            Text(t.label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(t.recipeName, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!done) {
                    RoundButton(if (t.paused) Ic.PlayFilled else Ic.PauseFilled, if (t.paused) "Weiter" else "Pause", size = 42.dp, container = c.surfaceContainerHighest) { app.timers.toggle(t.id); slosh.kick(3f) }
                }
                RoundButton(if (done) Ic.Check else Ic.X, "Timer entfernen", size = 42.dp, container = c.surfaceContainerHighest) { app.timers.remove(t.id) }
            }
            Text("+1 Min", pressIcon { app.timers.addMinute(t.id); slosh.kick(-4f) }.padding(6.dp).align(Alignment.CenterHorizontally), c.primary, style = MaterialTheme.typography.labelLarge)
        }
    }
}
