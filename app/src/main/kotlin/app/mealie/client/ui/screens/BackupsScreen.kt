package app.mealie.client.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.rememberPickFile
import app.mealie.client.data.rememberSaveAs
import app.mealie.client.data.stamp
import app.mealie.client.data.str
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

@Composable
fun BackupsScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val save = rememberSaveAs("application/zip") { app.store.say("Sicherung gespeichert") }
    val load = rememberLoad("backups") { one("admin/backups").list("imports") }
    var busy by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    val pick = rememberPickFile { f ->
        if (f.extension.lowercase() != "zip") { app.store.say("Das ist keine Sicherung. Mealie packt sie als Zip-Datei."); return@rememberPickFile }
        sending = true
        app.scope.launch { runCatching { app.api.upload("POST", "admin/backups/upload", "archive", f.name, f.body()) }.onSuccess { app.store.say("Sicherung hochgeladen") }.onFailure(app.store::fail); sending = false; load.reload() }
    }
    LoadPage("Sicherungen", load, actions = { RoundButton(if (sending) Ic.RotateCw else Ic.Upload, "Sicherung hochladen") { if (!sending) pick(arrayOf("application/zip", "application/octet-stream")) } }) { l ->
        item("new") {
            Column(Modifier.padding(bottom = 18.dp), Arrangement.spacedBy(12.dp)) {
                Hint("Eine Sicherung enthält alles auf dem Server: Rezepte, Bilder, Planer und Nutzer. Lade sie herunter, damit sie auch woanders liegt.")
                PillButton(if (busy) "Wird gesichert" else "Jetzt sichern", Modifier.fillMaxWidth(), Ic.Archive, loading = busy) {
                    if (busy) return@PillButton
                    busy = true
                    app.scope.launch { runCatching { app.api.callLong("POST", "admin/backups", null) }.onSuccess { app.store.say("Sicherung erstellt") }.onFailure(app.store::fail); busy = false; load.reload() }
                }
            }
        }
        if (l.isEmpty()) item("e") { Empty(Ic.Archive, "Noch keine Sicherung", "Leg eine an, bevor du etwas Größeres änderst oder Mealie aktualisierst.") }
        itemsIndexed(l, key = { _, b -> b.name }) { i, b ->
            val a = remember { Anchor() }
            GroupLine(i == 0, i == l.lastIndex, Modifier.anchor(a), { tray.open(a.rect) { BackupTray(b, save) { load.reload() } } }) {
                Icon(Ic.FileArchive, null, Modifier.size(22.dp), c.onSurfaceVariant)
                Lines(backupDate(b), "${b.str("size")} · ${b.name}", maxSub = 1)
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

private fun backupDate(b: JsonObject) = stamp(b.str("date")).ifEmpty { b.name }

private enum class BackupPage { Main, Restore, Sure }

@Composable
private fun BackupTray(b: JsonObject, save: (String, suspend (java.io.OutputStream) -> Unit) -> Unit, done: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var page by remember { mutableStateOf(BackupPage.Main) }
    var ok by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val path = "admin/backups/" + android.net.Uri.encode(b.name)
    TrayPages(page, { if (it == BackupPage.Main) 0 else 1 }) { p ->
        when (p) {
            BackupPage.Main -> Column(Modifier.padding(24.dp)) {
                TrayTitle(backupDate(b))
                Hint("${b.name}, ${b.str("size")}", Modifier.padding(bottom = 8.dp))
                MenuRow(Ic.Download, "Auf dem Handy speichern") {
                    tray.close()
                    save(b.name) { out -> val t = (app.api.call("GET", path) as JsonObject).str("fileToken"); app.api.download("utils/download?token=" + android.net.Uri.encode(t), out) }
                }
                MenuRow(Ic.History, "Diesen Stand wiederherstellen") { page = BackupPage.Restore }
                MenuRow(Ic.Trash, "Löschen", c.error) { page = BackupPage.Sure }
            }
            BackupPage.Restore -> Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                BackTitle("Wiederherstellen") { page = BackupPage.Main }
                Text("Der ganze Server springt zurück auf den Stand von ${backupDate(b)}.", style = MaterialTheme.typography.titleMedium)
                Text("Alles, was danach dazukam, ist weg: Rezepte, Bilder, Pläne, Einkaufslisten und Nutzer von allen. Das lässt sich nicht zurücknehmen. Danach musst du dich vielleicht neu anmelden.", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                Group { SwitchRow("Ja, der jetzige Stand darf überschrieben werden", ok, enabled = !busy) { ok = it } }
                Hint("Tipp: Leg vorher noch schnell eine frische Sicherung an.")
                PillButton(if (busy) "Bitte warten, App offen lassen" else "Alles überschreiben", Modifier.fillMaxWidth(), enabled = ok, loading = busy, container = c.error, content = c.onError) {
                    if (busy) return@PillButton
                    busy = true
                    app.scope.launch {
                        runCatching { app.api.callLong("POST", "$path/restore", null) }.onSuccess { tray.close(); app.store.say("Stand wiederhergestellt"); app.store.reloadAll() }
                            .onFailure(app.store::fail)
                        busy = false; done()
                    }
                }
            }
            BackupPage.Sure -> Confirm("Sicherung löschen?", "${backupDate(b)} (${b.name}) wird vom Server gelöscht.", "Löschen", back = { page = BackupPage.Main }) { app.api.call("DELETE", path); tray.close(); done() }
        }
    }
}
