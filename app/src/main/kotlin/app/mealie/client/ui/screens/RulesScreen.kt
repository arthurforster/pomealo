package app.mealie.client.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.data.LabelPlace
import app.mealie.client.data.MealType
import app.mealie.client.data.Rules
import app.mealie.client.data.copyText
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.shareText
import app.mealie.client.data.str
import app.mealie.client.data.toJson
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Dot
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SaveButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TimePage
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.net.URLEncoder
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

private fun dayLabel(d: String) = DayOfWeek.entries.firstOrNull { it.name.equals(d, true) }?.getDisplayName(TextStyle.FULL, Locale.GERMAN)
private fun mealLabel(t: String) = MealType.entries.firstOrNull { it.name.equals(t, true) }?.label

/** Regeln, an die sich der Würfel im Planer hält. */
@Composable
fun RulesScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("rules") { all("households/mealplans/rules") }
    val names = remember { mutableStateMapOf<String, String>() }
    val l = load.value
    LaunchedEffect(l) {
        l.orEmpty().flatMap { Rules.parse(it.str("queryFilterString")).orEmpty() }.mapNotNull { it.field?.source }.filter { it.isNotEmpty() }.distinct()
            .forEach { src -> runCatching { app.api.all(src) }.onSuccess { all -> all.forEach { names[it.id] = it.title } } }
    }
    LoadPage("Würfelregeln", load, actions = { RoundButton(Ic.Plus, "Neue Regel") { nav.go(Route.Panel(Route.Sub.Rule)) } }) { rules ->
        if (rules.isEmpty()) item("e") { Empty(Ic.Dices, "Noch keine Regeln", "Zum Beispiel: montags abends nur Rezepte unter 30 Minuten. Der Würfel im Planer hält sich dann daran.", action = "Regel anlegen") { nav.go(Route.Panel(Route.Sub.Rule)) } }
        else item("h") { Hint("Passen mehrere Regeln, gelten sie zusammen.", Modifier.padding(bottom = 14.dp)) }
        itemsIndexed(rules, key = { _, r -> r.id }) { i, r ->
            GroupLine(i == 0, i == rules.lastIndex, onClick = { nav.go(Route.Panel(Route.Sub.Rule, r.id)) }) {
                val f = r.str("queryFilterString")
                Lines(
                    (dayLabel(r.str("day")) ?: "Jeden Tag") + ", " + (mealLabel(r.str("entryType")) ?: "jede Mahlzeit"),
                    if (f.isBlank()) "Alle Rezepte" else Rules.parse(f)?.withIndex()?.joinToString(" ") { (n, x) -> (if (n == 0) "" else if (x.or) "oder " else "und ") + (x.field?.label ?: x.attr) + " " + x.words(names) } ?: f, maxSub = 3,
                )
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

@Composable
fun RuleScreen(id: String) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val load = rememberLoad("rule-$id") { if (id.isEmpty()) json("day" to "unset", "entryType" to "unset", "queryFilterString" to "") else one("households/mealplans/rules/$id") }
    var base by remember { mutableStateOf<JsonObject?>(null) }
    var day by remember { mutableStateOf("unset") }
    var type by remember { mutableStateOf("unset") }
    var filter by remember { mutableStateOf<FilterState?>(null) }
    var busy by remember { mutableStateOf(false) }
    load.value?.let { v -> if (base == null) { base = v; day = v.str("day").ifEmpty { "unset" }; type = v.str("entryType").ifEmpty { "unset" }; filter = FilterState(v.str("queryFilterString")) } }
    val f = filter; val b = base
    val dirty = b != null && f != null && (day != b.str("day") || type != b.str("entryType") || f.value != b.str("queryFilterString"))
    fun leave() { if (dirty) tray.confirm(null, "Änderungen verwerfen?", null, "Verwerfen") { nav.back() } else nav.back() }
    androidx.activity.compose.BackHandler(dirty && !tray.isOpen) { leave() }
    LoadPage(if (id.isEmpty()) "Neue Regel" else "Regel", load, onBack = { leave() }, actions = {
        SaveButton(dirty && !f?.value.isNullOrBlank(), busy) {
            busy = true
            app.scope.launch {
                val body = json("day" to day, "entryType" to type, "queryFilterString" to f!!.value)
                runCatching { if (id.isEmpty()) app.api.call("POST", "households/mealplans/rules", body) else app.api.call("PUT", "households/mealplans/rules/$id", body) }.onSuccess { nav.back() }.onFailure(app.store::fail)
                busy = false
            }
        }
    }) { _ ->
        if (f == null) return@LoadPage
        item("day") {
            Caption("Tag")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Jeden Tag", day == "unset") { day = "unset" }
                DayOfWeek.entries.forEach { d -> val n = d.name.lowercase(); Chip(d.getDisplayName(TextStyle.FULL, Locale.GERMAN), day == n) { day = n } }
            }
        }
        item("type") {
            Caption("Mahlzeit", Modifier.padding(top = 14.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Jede Mahlzeit", type == "unset") { type = "unset" }
                MealType.entries.forEach { t -> val n = t.name.lowercase(); Chip(t.label, type == n) { type = n } }
            }
        }
        item("rules") { Caption("Diese Rezepte kommen in Frage", Modifier.padding(top = 14.dp)); FilterEditor(f) }
        if (id.isNotEmpty()) item("del") {
            val a = remember { Anchor() }
            Group(Modifier.padding(top = 24.dp)) {
                MenuRow(Ic.Trash, "Regel löschen", MaterialTheme.colorScheme.error, modifier = Modifier.anchor(a)) {
                    tray.confirm(a.rect, "Regel löschen?", "Die Regel für ${(dayLabel(day) ?: "jeden Tag")}, ${mealLabel(type) ?: "jede Mahlzeit"}. Deine Rezepte bleiben.", "Löschen") { app.api.call("DELETE", "households/mealplans/rules/$id"); nav.back() }
                }
            }
        }
    }
}

/** Der Essensplan als Abo für jede Kalender-App. */
@Composable
fun CalendarScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val user by app.store.user.collectAsStateWithLifecycle()
    val can = user?.canManageHousehold == true
    val load = rememberLoad("ical") { one("households/mealplans/ical") }
    val types = remember { mutableStateMapOf<MealType, Boolean>().apply { MealType.entries.forEach { put(it, true) } } }
    val times = remember { mutableStateMapOf<MealType, String>() }
    var notes by rememberSaveable { mutableStateOf(true) }
    var length by rememberSaveable { mutableStateOf("60") }
    var title by rememberSaveable { mutableStateOf("") }
    val token = load.value?.str("mealplanIcalToken").orEmpty()
    fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    val on = MealType.entries.filter { types[it] == true }
    val url = app.session.baseUrl.orEmpty().trimEnd('/') + "/api/households/mealplans/ical/$token?lang=de-DE" +
        (if (on.size < MealType.entries.size) on.joinToString("") { "&types=${it.name.lowercase()}" } else "") + (if (notes) "" else "&includeNotes=false") +
        on.mapNotNull { t -> times[t]?.let { "&${t.name.lowercase()}=${enc(it)}" } }.joinToString("") +
        (if (on.any { times[it] != null }) "&tz=${enc(ZoneId.systemDefault().id)}" + (length.toIntOrNull()?.takeIf { it in 1..1440 && it != 60 }?.let { "&duration=$it" } ?: "") else "") +
        (if (title.isBlank()) "" else "&summary=${enc(title.trim())}")
    LoadPage("Kalender-Abo", load) { _ ->
        if (token.isEmpty()) item("off") {
            Empty(Ic.CalendarPlus, "Dein Essensplan im Kalender", if (can) "Mealie erstellt einen geheimen Link. Den abonnierst du in deiner Kalender-App, und der Plan steht immer aktuell neben deinen Terminen." else "Bitte jemanden, der euren Haushalt verwaltet, das Abo einzuschalten.", action = if (can) "Einschalten" else null) {
                app.scope.launch { runCatching { app.api.call("POST", "households/mealplans/ical") }.onSuccess { load.reload() }.onFailure(app.store::fail) }
            }
        } else {
            item("what") {
                Caption("Was in den Kalender soll")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { MealType.entries.forEach { t -> Chip(t.label, types[t] == true) { if (types[t] != true || on.size > 1) types[t] = types[t] != true } } }
                Group(Modifier.padding(top = 14.dp)) { SwitchRow("Notizen zum Plan", notes) { notes = it } }
            }
            item("when") {
                Caption("Uhrzeiten", Modifier.padding(top = 14.dp))
                Group {
                    on.forEachIndexed { i, t ->
                        val a = remember(t) { Anchor() }
                        MenuRow(null, t.label, value = times[t] ?: "Ganztägig", modifier = Modifier.anchor(a), divider = i < on.lastIndex, chevron = true) {
                            tray.open(a.rect) { TimePage(t.label, times[t] ?: when (t) { MealType.Breakfast -> "08:00"; MealType.Lunch -> "12:30"; MealType.Dinner -> "18:30"; else -> "15:00" }, "Ganztägig") { if (it == null) times.remove(t) else times[t] = it; tray.close() } }
                        }
                    }
                }
                Group(Modifier.padding(top = 14.dp)) {
                    if (on.any { times[it] != null }) TextRow("Dauer in Minuten", length, { length = it.filter(Char::isDigit).take(4) }, divider = true, keyboard = KeyboardOptions(keyboardType = KeyboardType.Number))
                    TextRow("Titel im Kalender", title, { title = it }, hint = "\${type}: \${title}")
                }
                Hint("\${type} ist die Mahlzeit, \${title} das Gericht.", Modifier.padding(top = 8.dp))
            }
            item("link") {
                Column(Modifier.padding(top = 20.dp), Arrangement.spacedBy(10.dp)) {
                    PillButton("Im Kalender abonnieren", Modifier.fillMaxWidth(), Ic.CalendarPlus) {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, url.replaceFirst(Regex("^https?"), "webcal").toUri())) }
                            .onFailure { copyText(ctx, url); app.store.say("Keine App dafür gefunden. Der Link ist kopiert.") }
                    }
                    Group {
                        MenuRow(Ic.Copy, "Link kopieren", divider = true) { copyText(ctx, url); app.store.say("Link kopiert") }
                        MenuRow(Ic.Share, "Link teilen") { shareText(ctx, url) }
                    }
                    Hint("Google Kalender nimmt neue Abos nur am Computer an, unter „Weitere Kalender“ und „Per URL“. Nach einer Änderung hier abonnierst du den Link neu.")
                }
            }
            if (can) item("manage") {
                val a = remember { Anchor() }; val b = remember { Anchor() }
                Group(Modifier.padding(top = 20.dp)) {
                    MenuRow(Ic.RotateCw, "Neuen Link erzeugen", modifier = Modifier.anchor(a), divider = true) { tray.confirm(a.rect, "Neuen Link erzeugen?", "Der bisherige Link hört auf zu funktionieren. Alle müssen den neuen abonnieren.", "Erzeugen") { app.api.call("POST", "households/mealplans/ical"); load.reload() } }
                    MenuRow(Ic.Ban, "Abo ausschalten", c.error, modifier = Modifier.anchor(b)) { tray.confirm(b.rect, "Abo ausschalten?", "In allen Kalendern, die den Link nutzen, kommt nichts mehr an.", "Ausschalten") { app.api.call("DELETE", "households/mealplans/ical"); load.reload() } }
                }
            }
        }
    }
}

/** In welcher Reihenfolge die Kategorien auf dieser Einkaufsliste stehen. */
@Composable
fun LabelOrderScreen(listId: String) {
    val app = LocalApp.current
    val haptics = LocalHapticFeedback.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("order-$listId") { shoppingList(listId).labelSettings.sortedBy { it.position } }
    val list = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(list) { from, to ->
        val l = load.value.orEmpty().toMutableList()
        val a = l.indexOfFirst { it.id == from.key }; val b = l.indexOfFirst { it.id == to.key }
        if (a >= 0 && b >= 0) { l.add(b, l.removeAt(a)); load.show(l); haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    }
    fun save(l: List<LabelPlace>) {
        app.scope.launch {
            runCatching { app.api.call("PUT", "households/shopping/lists/$listId/label-settings", l.mapIndexed { i, x -> json("id" to x.id, "shoppingListId" to x.shoppingListId, "labelId" to x.labelId, "position" to i) }.toJson()) }
                .onSuccess { app.store.touchShopping() }.onFailure { app.store.fail(it); load.reload() }
        }
    }
    LoadPage("Reihenfolge", load, list) { l ->
        if (l.isEmpty()) item("e") { Empty(Ic.Tags, "Noch keine Kategorien", "Lege zuerst Kategorien an, dann kannst du sie hier so ordnen wie die Gänge in deinem Laden.") }
        else item("h") { Hint("Ziehe die Kategorien in die Reihenfolge, in der du durch den Laden gehst. Sie gilt nur für diese Liste.", Modifier.padding(bottom = 14.dp)) }
        itemsIndexed(l, key = { _, x -> x.id }) { i, x ->
            ReorderableItem(reorder, x.id) {
                GroupLine(i == 0, i == l.lastIndex, onClick = null) {
                    Dot(x.label.tint(), size = 12.dp)
                    Lines(x.label?.name.orEmpty())
                    Icon(Ic.GripVertical, "Verschieben", Modifier.draggableHandle(onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }, onDragStopped = { load.value?.let(::save) }).size(20.dp), c.outline)
                }
            }
        }
    }
}
