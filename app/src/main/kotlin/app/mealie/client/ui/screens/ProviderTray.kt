package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.data.AiProviderSummary
import app.mealie.client.data.AiSettings
import app.mealie.client.data.Feature
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.readable
import app.mealie.client.data.str
import app.mealie.client.data.supports
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private enum class ProviderPage { Main, Edit, Remove }

/** Ein eingerichteter KI-Anbieter: wofür er zuständig ist, prüfen, bearbeiten, entfernen. */
@Composable
internal fun ProviderMenu(p: AiProviderSummary) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var page by remember { mutableStateOf(ProviderPage.Main) }
    TrayPages(page, { it.ordinal }) { at ->
        when (at) {
            ProviderPage.Main -> ProviderRoles(p, { page = ProviderPage.Edit }, { page = ProviderPage.Remove })
            ProviderPage.Edit -> ProviderEdit(p) { page = ProviderPage.Main }
            ProviderPage.Remove -> Confirm("„${p.name}“ entfernen?", "Mealie vergisst den Schlüssel. Was der Anbieter übernommen hat, geht dann nicht mehr.", "Entfernen", back = { page = ProviderPage.Main }) {
                app.api.deleteAiProvider(p.id); app.store.refreshAi(); tray.close()
            }
        }
    }
}

@Composable
private fun ProviderRoles(p: AiProviderSummary, edit: () -> Unit, remove: () -> Unit) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val ai by app.store.ai.collectAsStateWithLifecycle()
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val s = ai ?: return
    fun save(n: AiSettings) { app.store.setAi(n); scope.launch { runCatching { app.api.saveAiSettings(n) }.onSuccess { app.store.setAi(it) }.onFailure { app.store.fail(it); app.store.refreshAi() } } }
    fun test() {
        if (testing) return
        testing = true; result = null
        scope.launch {
            result = try {
                val t = app.api.testAiProvider(p.id, app.api.aiProvider(p.id))
                when { !t.success -> t.message ?: "Keine Antwort vom Anbieter."; t.supportsImages == true -> "Alles gut, auch mit Fotos."; else -> "Alles gut." }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { e.readable() }
            testing = false
        }
    }
    Column(Modifier.padding(24.dp)) {
        TrayTitle(p.name)
        MenuRow(Ic.Type, "Für Texte und Links", trailing = { Toggle(s.defaultProviderId == p.id) }) { save(s.copy(defaultProviderId = if (s.defaultProviderId == p.id) null else p.id)) }
        MenuRow(Ic.Camera, "Für Fotos", trailing = { Toggle(s.imageProviderId == p.id) }) { save(s.copy(imageProviderId = if (s.imageProviderId == p.id) null else p.id)) }
        MenuRow(Ic.Video, "Für Videos", sub = "Braucht ein Modell zur Transkription", trailing = { Toggle(s.audioProviderId == p.id) }) { save(s.copy(audioProviderId = if (s.audioProviderId == p.id) null else p.id)) }
        if (app.session.server supports Feature.AiProviderTest) MenuRow(Ic.Activity, "Verbindung prüfen", sub = result, trailing = { if (testing) Spinner(Modifier.size(20.dp), c.primary) }) { test() }
        MenuRow(Ic.Pencil, "Bearbeiten", chevron = true, onClick = edit)
        MenuRow(Ic.Trash, "Entfernen", c.error, onClick = remove)
    }
}

@Composable
private fun ProviderEdit(p: AiProviderSummary, back: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var old by remember { mutableStateOf<JsonObject?>(null) }
    var d by remember { mutableStateOf(json()) }
    var key by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var force by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { runCatching { app.api.aiProvider(p.id) }.onSuccess { old = it; d = it }.onFailure { if (it !is CancellationException) error = it.readable() } }
    fun set(vararg v: Pair<String, Any?>) { d = d.with(*v); force = false }
    // Gespeicherte Geheimnisse gehen nie an eine andere Adresse, deshalb verlangt Mealie sie dann neu.
    val moved = old != null && d.str("baseUrl").trim() != old!!.str("baseUrl")
    val stale = moved && listOf("requestHeaders", "requestParams").any { k -> d.obj(k).orEmpty().any { (n, v) -> old!!.obj(k)?.get(n) == v } }
    fun save() {
        busy = true; error = null
        scope.launch {
            try {
                val body = d.with("name" to d.name.trim(), "model" to d.str("model").trim(), "baseUrl" to d.str("baseUrl").trim().ifEmpty { null })
                    .let { if (key.isBlank()) it else it.with("apiKey" to key.trim()) }
                val t = if (force || !(app.session.server supports Feature.AiProviderTest)) null else app.api.testAiProvider(p.id, body)
                if (t?.success == false) { error = t.message ?: "Der Anbieter antwortet nicht."; force = true }
                else { app.api.saveAiProvider(p.id, body); app.store.refreshAi(); app.store.say("Gesichert"); tray.close() }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.readable() }
            busy = false
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
        BackTitle(p.name, back)
        if (old != null) {
            Group {
                TextRow("Name", d.name, { set("name" to it) }, divider = true)
                TextRow("Modell", d.str("model"), { set("model" to it) }, divider = true)
                TextRow("Adresse", d.str("baseUrl"), { set("baseUrl" to it) }, hint = "Leer heißt OpenAI", divider = true, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri))
                TextRow("Schlüssel", key, { key = it; force = false }, hint = if (moved) "Bitte neu eingeben" else "Bleibt, wie er ist", visual = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailing = { Icon(if (show) Ic.EyeOff else Ic.Eye, "Schlüssel zeigen", pressIcon { show = !show }.size(20.dp), c.onSurfaceVariant) })
            }
            Fold(moved && key.isBlank()) { Hint("Für eine neue Adresse braucht Mealie den Schlüssel noch einmal. Kommt dein Anbieter ohne aus, trag irgendein Wort ein.", Modifier.padding(top = 8.dp)) }
            Fold(stale) { Hint("Trag unter „Erweitert“ auch die Header und Parameter neu ein oder entferne sie.", Modifier.padding(top = 8.dp)) }
            MenuRow(Ic.SlidersHorizontal, "Erweitert", modifier = Modifier.padding(top = 6.dp), chevron = true) { more = !more }
            Fold(more) {
                Group { TextRow("Wartezeit in Sekunden", if (d.int("timeout") == 0) "" else "${d.int("timeout")}", { t -> set("timeout" to (t.filter(Char::isDigit).take(5).toIntOrNull() ?: 0)) }, hint = "Ohne Grenze", keyboard = KeyboardOptions(keyboardType = KeyboardType.Number)) }
                Pairs("Zusätzliche Header", d.obj("requestHeaders") ?: json()) { set("requestHeaders" to it) }
                Pairs("Zusätzliche Parameter", d.obj("requestParams") ?: json()) { set("requestParams" to it) }
            }
        }
        Fold(error != null) { Text(error.orEmpty(), Modifier.padding(top = 12.dp), c.error, style = MaterialTheme.typography.bodyMedium) }
        if (old != null) PillButton(if (force) "Trotzdem sichern" else "Prüfen und sichern", Modifier.fillMaxWidth().padding(top = 14.dp), enabled = d.name.isNotBlank() && d.str("model").isNotBlank() && (!moved || key.isNotBlank()) && !stale, loading = busy) { save() }
    }
}

/** Paare aus Name und Wert. Gespeicherte Werte zeigt Mealie nur verdeckt, sie bleiben beim Sichern trotzdem erhalten. */
@Composable
private fun Pairs(title: String, all: JsonObject, onChange: (JsonObject) -> Unit) {
    val c = MaterialTheme.colorScheme
    var name by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    Text(title, Modifier.padding(top = 14.dp, bottom = 8.dp), c.onSurfaceVariant, style = MaterialTheme.typography.titleSmall)
    Group {
        all.forEach { (k, v) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextRow(k, (v as? JsonPrimitive)?.content.orEmpty(), { t -> onChange(all.with(k to t)) }, Modifier.weight(1f), divider = true)
                Icon(Ic.X, "$k entfernen", pressIcon { onChange(JsonObject(all - k)) }.size(18.dp), c.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextRow("Name", name, { name = it }, Modifier.weight(1f))
            TextRow("Wert", value, { value = it }, Modifier.weight(1f))
            if (name.isNotBlank() && value.isNotBlank()) Icon(Ic.Plus, "Hinzufügen", pressIcon { onChange(all.with(name.trim() to value.trim())); name = ""; value = "" }.size(20.dp), c.primary)
        }
    }
}
