package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Dot
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.Load
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private val Events = listOf(
    "Rezepte" to listOf("recipeCreated" to "Neues Rezept", "recipeUpdated" to "Rezept geändert", "recipeDeleted" to "Rezept gelöscht"),
    "Planer" to listOf("mealplanEntryCreated" to "Etwas eingeplant", "mealplanEntryUpdated" to "Plan geändert", "mealplanEntryDeleted" to "Aus dem Plan genommen"),
    "Einkauf" to listOf("shoppingListCreated" to "Neue Liste", "shoppingListUpdated" to "Liste geändert", "shoppingListDeleted" to "Liste gelöscht"),
    "Menschen" to listOf("userSignup" to "Jemand ist dazugekommen"),
    "Kochbücher" to listOf("cookbookCreated" to "Neues Kochbuch", "cookbookUpdated" to "Kochbuch geändert", "cookbookDeleted" to "Kochbuch gelöscht"),
    "Tags" to listOf("tagCreated" to "Neuer Tag", "tagUpdated" to "Tag geändert", "tagDeleted" to "Tag gelöscht"),
    "Kategorien" to listOf("categoryCreated" to "Neue Kategorie", "categoryUpdated" to "Kategorie geändert", "categoryDeleted" to "Kategorie gelöscht"),
    "Einkaufskategorien" to listOf("labelCreated" to "Neue Einkaufskategorie", "labelUpdated" to "Einkaufskategorie geändert", "labelDeleted" to "Einkaufskategorie gelöscht"),
)

@Composable
fun NotifiersScreen() {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("notifiers") { all("households/events/notifications") }
    val plus = remember { Anchor() }
    LoadPage("Benachrichtigungen", load, actions = { RoundButton(Ic.Plus, "Neue Benachrichtigung", Modifier.anchor(plus)) { tray.open(plus.rect) { NotifierTray(null, load) } } }) { l ->
        if (l.isEmpty()) item("e") { Empty(Ic.Bell, "Noch keine Benachrichtigungen", "Mealie kann sich melden, wenn etwas passiert: über ntfy, Telegram, Discord, Home Assistant und viele andere Dienste.") }
        itemsIndexed(l, key = { _, x -> x.id }) { i, x ->
            val a = remember { Anchor() }
            GroupLine(i == 0, i == l.lastIndex, Modifier.anchor(a), { tray.open(a.rect) { NotifierTray(x, load) } }) {
                Dot(if (x.flag("enabled")) c.secondary else c.outline)
                val n = Events.sumOf { (_, e) -> e.count { x.obj("options")?.flag(it.first) == true } }
                Lines(x.name, if (!x.flag("enabled")) "Pausiert" else if (n == 0) "Noch kein Anlass gewählt" else if (n == 1) "1 Anlass" else "$n Anlässe")
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

@Composable
private fun NotifierTray(x: JsonObject?, load: Load<List<JsonObject>>) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(x?.name.orEmpty()) }
    var url by remember { mutableStateOf("") }
    var on by remember { mutableStateOf(x?.flag("enabled") ?: true) }
    var opts by remember { mutableStateOf(x?.obj("options") ?: json()) }
    var sure by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val path = "households/events/notifications"
    fun save() {
        busy = true
        app.scope.launch {
            runCatching {
                val o = x ?: app.api.call("POST", path, json("name" to name.trim(), "appriseUrl" to url.trim())) as JsonObject
                // Die Adresse bleibt geheim: Ohne neue Eingabe behält Mealie die alte.
                app.api.call("PUT", "$path/${o.id}", o.with("name" to name.trim(), "appriseUrl" to url.trim().ifEmpty { null }, "enabled" to on, "options" to (o.obj("options") ?: json()).let { b -> JsonObject(b + opts) }))
            }.onSuccess { load.reload(); tray.close() }.onFailure { app.store.fail(it); load.reload() }
            busy = false
        }
    }
    TrayPages(sure, { if (it) 1 else 0 }) { s ->
        if (s && x != null) Confirm("„${x.name}“ löschen?", "Dorthin schickt Mealie dann nichts mehr.", "Löschen", back = { sure = false }) { app.api.call("DELETE", "$path/${x.id}"); tray.close(); load.reload() }
        else Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
            Text(if (x == null) "Neue Benachrichtigung" else x.name, style = MaterialTheme.typography.headlineMedium)
            Group {
                TextRow("Name", name, { name = it }, hint = "Mein Handy", divider = true, keyboard = KeyboardOptions(KeyboardCapitalization.Sentences))
                TextRow("Adresse", url, { url = it }, hint = if (x == null) "ntfy://ntfy.sh/mein-thema" else "Hinterlegt. Hier eine neue eingeben", divider = x != null, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false))
                if (x != null) SwitchRow("Eingeschaltet", on) { on = it }
            }
            Hint("Die Adresse folgt dem Muster von Apprise, zum Beispiel tgram:// für Telegram, discord:// für Discord oder hassio:// für Home Assistant.")
            Events.forEach { (title, l) ->
                Label(title)
                Group { l.forEachIndexed { i, (k, t) -> SwitchRow(t, opts.flag(k), divider = i < l.lastIndex) { opts = opts.with(k to it) } } }
            }
            PillButton(if (x == null) "Anlegen" else "Sichern", Modifier.fillMaxWidth(), enabled = name.isNotBlank() && (x != null || "://" in url), loading = busy) { save() }
            if (x != null) Column {
                MenuRow(Ic.Send, "Probe schicken") { app.scope.launch { runCatching { app.api.call("POST", "$path/${x.id}/test") }.onSuccess { app.store.say("Probe ist unterwegs") }.onFailure(app.store::fail) } }
                MenuRow(Ic.Trash, "Löschen", c.error) { sure = true }
            }
        }
    }
}
