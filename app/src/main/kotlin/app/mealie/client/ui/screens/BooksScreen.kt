package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.data.supports
import app.mealie.client.data.Feature
import app.mealie.client.data.Files
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.rememberSaveAs
import app.mealie.client.data.str
import app.mealie.client.data.toJson
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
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
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Eigene Kochbücher ordnen und bearbeiten; die anderer Haushalte stehen nur zum Lesen da. */
@Composable
fun BooksScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val haptics = LocalHapticFeedback.current
    val c = MaterialTheme.colorScheme
    val user by app.store.user.collectAsStateWithLifecycle()
    val load = rememberLoad("books") { all("households/cookbooks", "orderBy" to "position", "orderDirection" to "asc") }
    val list = rememberLazyListState()
    val own = load.value.orEmpty().filter { it.str("householdId") == user?.householdId }
    val reorder = rememberReorderableLazyListState(list) { from, to ->
        val l = load.value.orEmpty().toMutableList()
        val a = l.indexOfFirst { it.id == from.key }; val b = l.indexOfFirst { it.id == to.key }
        if (a >= 0 && b >= 0 && l[b].str("householdId") == user?.householdId) { l.add(b, l.removeAt(a)); load.show(l); haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    }
    fun saveOrder() {
        val sorted = own.mapIndexed { i, b -> b.with("position" to i + 1) }
        app.scope.launch { runCatching { app.api.call("PUT", "households/cookbooks", sorted.toJson()) }.onSuccess { app.store.touchRecipes() }.onFailure { app.store.fail(it); load.reload() } }
    }
    LoadPage("Kochbücher", load, list, actions = { RoundButton(Ic.Plus, "Neues Kochbuch") { nav.go(Route.Panel(Route.Sub.Book)) } }) { all ->
        val others = all.filter { it.str("householdId") != user?.householdId }
        if (own.isEmpty()) item("empty") { Empty(Ic.Library, "Noch kein Kochbuch", "Ein Kochbuch sammelt von selbst alle Rezepte, die zu seinen Bedingungen passen.", action = "Kochbuch anlegen") { nav.go(Route.Panel(Route.Sub.Book)) } }
        itemsIndexed(own, key = { _, b -> b.id }) { i, b ->
            ReorderableItem(reorder, b.id) {
                GroupLine(i == 0, i == own.lastIndex, onClick = { nav.go(Route.Panel(Route.Sub.Book, b.id, b.name)) }) {
                    Lines(b.name, b.str("description"))
                    if (b.flag("public")) Icon(Ic.Globe, "Öffentlich", Modifier.size(16.dp), c.onSurfaceVariant)
                    Icon(Ic.GripVertical, "Verschieben", Modifier.draggableHandle(onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }, onDragStopped = { saveOrder() }).size(20.dp), c.outline)
                }
            }
        }
        if (others.isNotEmpty()) {
            item("c") { Caption("Aus anderen Haushalten", Modifier.padding(top = 14.dp)) }
            itemsIndexed(others, key = { _, b -> b.id }) { i, b ->
                GroupLine(i == 0, i == others.lastIndex, onClick = { nav.go(Route.Book(b.str("slug"), b.name, b.str("description"))) }) { Lines(b.name, b.obj("household")?.name); Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline) }
            }
        }
    }
}

/** Ein Kochbuch: Name, Beschreibung und die Bedingungen, nach denen es sich füllt. */
@Composable
fun BookEditScreen(id: String) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("book-$id") { if (id.isEmpty()) json("name" to "", "description" to "", "public" to false, "queryFilterString" to "") else one("households/cookbooks/$id") }
    val start = load.value
    var d by remember { mutableStateOf<JsonObject?>(null) }
    var base by remember { mutableStateOf<JsonObject?>(null) }
    var filter by remember { mutableStateOf<FilterState?>(null) }
    if (d == null && start != null) { d = start; base = start; filter = FilterState(start.str("queryFilterString")) }
    var busy by remember { mutableStateOf(false) }
    var pdf by remember { mutableStateOf(false) }
    val savePdf = rememberSaveAs("application/pdf")
    val v = d; val f = filter
    val dirty = v != null && f != null && (v != base || f.value != base?.str("queryFilterString"))
    fun leave() { if (dirty) tray.confirm(null, "Änderungen verwerfen?", null, "Verwerfen") { nav.back() } else nav.back() }
    androidx.activity.compose.BackHandler(dirty && !tray.isOpen) { leave() }
    val a = remember { Anchor() }
    LoadPage(if (id.isEmpty()) "Neues Kochbuch" else "Kochbuch", load, onBack = { leave() }, actions = {
        SaveButton(dirty && !v?.name.isNullOrBlank(), busy) {
            busy = true
            app.scope.launch {
                val body = v!!.with("name" to v.name.trim(), "queryFilterString" to f!!.value)
                runCatching { if (id.isEmpty()) app.api.call("POST", "households/cookbooks", body.with("position" to app.api.cookbooks().size + 1)) else app.api.call("PUT", "households/cookbooks/$id", body) }
                    .onSuccess { app.store.touchRecipes(); nav.back() }.onFailure(app.store::fail)
                busy = false
            }
        }
    }) { _ ->
        if (v == null || f == null) return@LoadPage
        item("main") {
            Group {
                TextRow("Name", v.name, { d = v.with("name" to it) }, hint = "Sonntagsessen", divider = true, keyboard = KeyboardOptions(KeyboardCapitalization.Sentences))
                TextRow("Beschreibung", v.str("description"), { d = v.with("description" to it) }, singleLine = false, divider = true, keyboard = KeyboardOptions(KeyboardCapitalization.Sentences))
                SwitchRow("Öffentlich", v.flag("public"), sub = "Auch ohne Anmeldung sichtbar, wenn Gruppe und Haushalt öffentlich sind") { d = v.with("public" to it) }
            }
        }
        item("rules") { Caption("Diese Rezepte gehören dazu", Modifier.padding(top = 14.dp)); FilterEditor(f) }
        if (id.isNotEmpty()) item("more") {
            Group(Modifier.padding(top = 24.dp)) {
                MenuRow(Ic.BookOpen, "Kochbuch ansehen", chevron = true, divider = true) { nav.go(Route.Book(v.str("slug"), v.name, v.str("description"))) }
                if (app.session.server supports Feature.PdfExport) MenuRow(Ic.Printer, "Als PDF", sub = if (pdf) "Mealie setzt die Seiten, das dauert etwas" else "Alle Rezepte in einem Dokument", divider = true, trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Icon(Ic.Download, "Speichern", pressIcon { savePdf("${v.name}.pdf") { app.api.download("households/cookbooks/$id/pdf?include_images=true", it) } }.size(20.dp), c.primary)
                    }
                }) {
                    if (!pdf) { pdf = true; app.scope.launch { runCatching { app.api.download("households/cookbooks/$id/pdf?include_images=true", Files.temp(ctx, "${v.name}.pdf")) }.onSuccess { Files.open(ctx, it) }.onFailure(app.store::fail); pdf = false } }
                }
                MenuRow(Ic.Trash, "Kochbuch löschen", c.error, modifier = Modifier.anchor(a)) {
                    tray.confirm(a.rect, "„${v.name}“ löschen?", "Die Rezepte darin bleiben alle erhalten.", "Löschen") { app.api.call("DELETE", "households/cookbooks/$id"); d = base; app.store.touchRecipes(); nav.back() }
                }
            }
        }
    }
}
