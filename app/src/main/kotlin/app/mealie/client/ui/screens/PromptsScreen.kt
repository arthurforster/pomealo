package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.unit.dp
import app.mealie.client.data.flag
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.str
import app.mealie.client.data.strOrNull
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Dot
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.SaveButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private val PromptNames = mapOf(
    "recipes.build-recipe" to ("Rezept erstellen" to "Macht aus einer Website, einem Foto oder Text ein Rezept"),
    "recipes.enrich-instructions" to ("Schritte ergänzen" to "Verknüpft Schritte mit Zutaten, Dauer und Überschrift"),
    "recipes.parse-recipe-ingredients" to ("Zutaten zerlegen" to "Trennt Menge, Einheit, Lebensmittel und Notiz"),
    "recipes.parse-recipe-video" to ("Rezept aus Video" to "Liest das Gesprochene und die Beschreibung"),
    "recipes.resolve-organizers" to ("Kategorien und Tags zuordnen" to "Wählt Tags, Kategorien und Küchengeräte"),
    "recipes.translate-recipe" to ("Rezept übersetzen" to "Übersetzt importierte Rezepte"),
    "system.compile-source" to ("Quelle lesen" to "Überträgt Webseiten, Fotos und Texte in reinen Text"),
    "system.transcribe-audio" to ("Ton abschreiben" to "Für Anbieter ohne eigene Spracherkennung"),
)
private fun promptTitle(name: String) = PromptNames[name.replaceFirst("recipes-", "recipes.").replaceFirst("system-", "system.")]

@Composable
fun PromptsScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("prompts") { one("groups/ai-providers/prompts") }
    var text by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val old = load.value?.str("globalInstructions").orEmpty()
    if (text == null && load.value != null) text = old
    LoadPage("KI-Anweisungen", load, actions = {
        SaveButton(text != null && text!!.trim() != old.trim(), busy) {
            busy = true
            val t = text!!.trim()
            app.scope.launch {
                runCatching { (if (t.isEmpty()) app.api.call("DELETE", "groups/ai-providers/prompts/global") else app.api.call("PUT", "groups/ai-providers/prompts/global", json("mode" to "append", "content" to t))) as JsonObject }
                    .onSuccess { load.show(it); app.store.say("Gesichert") }.onFailure(app.store::fail)
                busy = false
            }
        }
    }) { v ->
        item("g") {
            Caption("Gilt immer")
            Group { TextRow("Deine Anweisung an die KI", text.orEmpty(), { text = it }, hint = "Zum Beispiel: Verwende immer Gramm und Milliliter.", singleLine = false, minLines = 3, keyboard = KeyboardOptions(KeyboardCapitalization.Sentences)) }
            Hint("Mealie hängt das an jede Aufgabe an, bei der Rezepte entstehen.", Modifier.padding(top = 8.dp))
        }
        val l = v.list("prompts")
        item("c") { Caption("Einzelne Aufgaben", Modifier.padding(top = 14.dp)) }
        itemsIndexed(l, key = { _, p -> p.name }) { i, p ->
            val a = remember { Anchor() }
            val (t, s) = promptTitle(p.name) ?: (p.name to "")
            GroupLine(i == 0, i == l.lastIndex, Modifier.anchor(a), { tray.open(a.rect) { PromptTray(p, t) { load.show(it) } } }) {
                Lines(t, s)
                when { p.flag("defaultChanged") -> Dot(c.error); p.strOrNull("mode") != null -> Text(if (p.str("mode") == "append") "Ergänzt" else "Eigene", style = MaterialTheme.typography.labelMedium, color = c.primary) }
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

@Composable
private fun PromptTray(p: JsonObject, title: String, done: (JsonObject) -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var mode by remember { mutableStateOf(p.strOrNull("mode")) }
    var text by remember { mutableStateOf(p.str("content")) }
    var show by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val path = "groups/ai-providers/prompts/${p.name}"
    fun save() {
        busy = true
        app.scope.launch {
            runCatching { (if (mode == null) app.api.call("DELETE", path) else app.api.call("PUT", path, json("mode" to mode, "content" to text.trim()))) as JsonObject }.onSuccess { done(it); tray.close(); app.store.say("Gesichert") }.onFailure(app.store::fail)
            busy = false
        }
    }
    Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        if (p.flag("isSystem")) Hint("Diese Aufgabe überträgt nur, was in der Quelle steht. Änderungen können Importe unzuverlässiger machen.")
        if (p.flag("defaultChanged")) Hint("Mealie hat seine Vorlage geändert, seit du sie ersetzt hast. Vergleiche beide oder geh zurück auf Standard.", color = c.error)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Standard", mode == null) { mode = null }
            Chip("Ergänzen", mode == "append") { mode = "append" }
            Chip("Ersetzen", mode == "override") { if (text.isBlank()) text = p.str("defaultContent"); mode = "override" }
        }
        Fold(mode != null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Group { TextRow(if (mode == "override") "Deine Vorlage" else "Zusätzliche Anweisung", text, { text = it }, singleLine = false, minLines = 4, keyboard = KeyboardOptions(KeyboardCapitalization.Sentences)) }
                Hint(if (mode == "override") "Ersetzt Mealies Vorlage ganz. Verbesserungen aus neuen Versionen kommen dann nicht mehr an." else "Kommt zu Mealies Vorlage dazu und geht vor, wenn sich beide widersprechen.")
            }
        }
        PillButton("Sichern", Modifier.fillMaxWidth(), enabled = mode != p.strOrNull("mode") && (mode == null || text.isNotBlank()) || mode != null && text.isNotBlank() && text != p.str("content"), loading = busy) { save() }
        MenuRow(if (show) Ic.EyeOff else Ic.Eye, if (show) "Mealies Vorlage ausblenden" else "Mealies Vorlage ansehen") { show = !show }
        Fold(show) { Group { Text(p.str("defaultContent"), Modifier.padding(vertical = 14.dp), style = MaterialTheme.typography.bodySmall) } }
    }
}
