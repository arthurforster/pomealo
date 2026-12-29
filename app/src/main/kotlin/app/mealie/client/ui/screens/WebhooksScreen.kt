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
import app.mealie.client.data.str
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
import app.mealie.client.ui.components.TimePage
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** Mealie rechnet in Weltzeit, hier steht die Uhrzeit von zu Hause. */
internal fun toLocal(t: String, zone: ZoneId = ZoneId.systemDefault()) = runCatching { LocalDate.now().atTime(LocalTime.parse(t.take(5))).atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalTime().toString().take(5) }.getOrDefault("16:00")
internal fun toUtc(t: String, zone: ZoneId = ZoneId.systemDefault()) = LocalDate.now().atTime(LocalTime.parse(t)).atZone(zone).withZoneSameInstant(ZoneOffset.UTC).toLocalTime().toString().take(5)

@Composable
fun WebhooksScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("webhooks") { all("households/webhooks") }
    val plus = remember { Anchor() }
    LoadPage("Webhooks", load, actions = {
        if (!load.value.isNullOrEmpty()) RoundButton(Ic.RotateCw, "Heute noch einmal senden") { app.scope.launch { runCatching { app.api.call("POST", "households/webhooks/rerun") }.onSuccess { app.store.say("Alle Webhooks von heute laufen noch einmal") }.onFailure(app.store::fail) } }
        RoundButton(Ic.Plus, "Neuer Webhook", Modifier.anchor(plus)) { tray.open(plus.rect) { WebhookTray(null, load) } }
    }) { l ->
        if (l.isEmpty()) item("e") { Empty(Ic.Webhook, "Noch keine Webhooks", "Mealie ruft jeden Tag zur gewählten Zeit eine Adresse auf und schickt mit, was heute auf dem Plan steht.") }
        itemsIndexed(l, key = { _, x -> x.id }) { i, x ->
            val a = remember { Anchor() }
            GroupLine(i == 0, i == l.lastIndex, Modifier.anchor(a), { tray.open(a.rect) { WebhookTray(x, load) } }) {
                Dot(if (x.flag("enabled")) c.secondary else c.outline)
                Lines(x.name.ifBlank { "Webhook" }, if (x.flag("enabled")) "Täglich um ${toLocal(x.str("scheduledTime"))}" else "Pausiert")
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

private enum class HookPage { Main, Time, Sure }

@Composable
private fun WebhookTray(x: JsonObject?, load: Load<List<JsonObject>>) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var name by remember { mutableStateOf(x?.name.orEmpty()) }
    var url by remember { mutableStateOf(x?.str("url").orEmpty()) }
    var on by remember { mutableStateOf(x?.flag("enabled") ?: true) }
    var time by remember { mutableStateOf(x?.let { toLocal(it.str("scheduledTime")) } ?: "16:00") }
    var page by remember { mutableStateOf(HookPage.Main) }
    var busy by remember { mutableStateOf(false) }
    fun save() {
        busy = true
        val body = json("enabled" to on, "name" to name.trim(), "url" to url.trim(), "webhookType" to "mealplan", "scheduledTime" to toUtc(time))
        app.scope.launch {
            runCatching { if (x == null) app.api.call("POST", "households/webhooks", body) else app.api.call("PUT", "households/webhooks/${x.id}", JsonObject(x + body)) }.onSuccess { load.reload(); tray.close() }.onFailure(app.store::fail)
            busy = false
        }
    }
    TrayPages(page, { if (it == HookPage.Main) 0 else 1 }) { p ->
        when (p) {
            HookPage.Main -> Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                Text(if (x == null) "Neuer Webhook" else x.name.ifBlank { "Webhook" }, style = MaterialTheme.typography.headlineMedium)
                Group {
                    TextRow("Name", name, { name = it }, hint = "Küchendisplay", divider = true, keyboard = KeyboardOptions(KeyboardCapitalization.Sentences))
                    TextRow("Adresse", url, { url = it }, hint = "https://", divider = true, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false))
                    MenuRow(null, "Uhrzeit", value = time, divider = true, chevron = true) { page = HookPage.Time }
                    SwitchRow("Eingeschaltet", on) { on = it }
                }
                Hint("Läuft nur an Tagen, an denen etwas geplant ist, und bis zu fünf Minuten früher oder später.")
                PillButton(if (x == null) "Anlegen" else "Sichern", Modifier.fillMaxWidth(), enabled = name.isNotBlank() && "://" in url, loading = busy) { save() }
                if (x != null) Column {
                    MenuRow(Ic.Send, "Jetzt ausprobieren") { app.scope.launch { runCatching { app.api.call("POST", "households/webhooks/${x.id}/test") }.onSuccess { app.store.say("Probe ist unterwegs") }.onFailure(app.store::fail) } }
                    MenuRow(Ic.Trash, "Löschen", MaterialTheme.colorScheme.error) { page = HookPage.Sure }
                }
            }
            HookPage.Time -> TimePage("Uhrzeit", time, onBack = { page = HookPage.Main }) { time = it ?: time; page = HookPage.Main }
            HookPage.Sure -> if (x != null) Confirm("„${x.name}“ löschen?", "Mealie ruft die Adresse dann nicht mehr auf.", "Löschen", back = { page = HookPage.Main }) { app.api.call("DELETE", "households/webhooks/${x.id}"); tray.close(); load.reload() }
        }
    }
}
