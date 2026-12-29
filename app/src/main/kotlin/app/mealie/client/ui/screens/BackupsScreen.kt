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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Txt
import app.mealie.client.data.list
import app.mealie.client.data.moment
import app.mealie.client.data.name
import app.mealie.client.data.plain
import app.mealie.client.data.rememberPickFile
import app.mealie.client.data.rememberSaveAs
import app.mealie.client.data.stamp
import app.mealie.client.data.stampWritten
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
import app.mealie.client.ui.components.text
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

@Composable
fun BackupsScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val save = rememberSaveAs("application/zip") { app.store.say(R.string.backup_saved) }
    val load = rememberLoad("backups") { one("admin/backups").list("imports") }
    var busy by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    val pick = rememberPickFile { f ->
        if (f.extension.lowercase() != "zip") {
            app.store.say(R.string.backup_no_zip)
            return@rememberPickFile
        }
        sending = true
        app.scope.launch {
            runCatching {
                    app.api.upload("POST", "admin/backups/upload", "archive", f.name, f.body())
                }
                .onSuccess { app.store.say(R.string.backup_uploaded) }
                .onFailure(app.store::fail)
            sending = false
            load.reload()
        }
    }
    LoadPage(
        stringResource(R.string.backup_title),
        load,
        actions = {
            RoundButton(
                if (sending) Ic.RotateCw else Ic.Upload,
                stringResource(R.string.backup_upload),
            ) {
                if (!sending) pick(arrayOf("application/zip", "application/octet-stream"))
            }
        },
    ) { l ->
        item("new") {
            Column(Modifier.padding(bottom = 18.dp), Arrangement.spacedBy(12.dp)) {
                Hint(stringResource(R.string.backup_text))
                PillButton(
                    if (busy) stringResource(R.string.backup_busy)
                    else stringResource(R.string.backup_now),
                    Modifier.fillMaxWidth(),
                    Ic.Archive,
                    loading = busy,
                ) {
                    if (busy) return@PillButton
                    busy = true
                    app.scope.launch {
                        runCatching { app.api.callLong("POST", "admin/backups", null) }
                            .onSuccess { app.store.say(R.string.backup_created) }
                            .onFailure(app.store::fail)
                        busy = false
                        load.reload()
                    }
                }
            }
        }
        if (l.isEmpty())
            item("e") {
                Empty(
                    Ic.Archive,
                    stringResource(R.string.backup_empty),
                    stringResource(R.string.backup_empty_text),
                )
            }
        itemsIndexed(l, key = { _, b -> b.name }) { i, b ->
            val a = remember { Anchor() }
            GroupLine(
                i == 0,
                i == l.lastIndex,
                Modifier.anchor(a),
                { tray.open(a.rect) { BackupTray(b, save) { load.reload() } } },
            ) {
                Icon(Ic.FileArchive, null, Modifier.size(22.dp), c.onSurfaceVariant)
                Lines(
                    backupDate(b).text(),
                    stringResource(R.string.two_facts, b.str("size"), b.name),
                    maxSub = 1,
                )
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

private fun backupDate(b: JsonObject): Txt =
    if (moment(b.str("date")) != null) stamp(b.str("date")) else plain(b.name)

private enum class BackupPage {
    Main,
    Restore,
    Sure,
}

@Composable
private fun BackupTray(
    b: JsonObject,
    save: (String, suspend (java.io.OutputStream) -> Unit) -> Unit,
    done: () -> Unit,
) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var page by remember { mutableStateOf(BackupPage.Main) }
    var ok by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val path = "admin/backups/" + android.net.Uri.encode(b.name)
    TrayPages(page, { if (it == BackupPage.Main) 0 else 1 }) { p ->
        when (p) {
            BackupPage.Main ->
                Column(Modifier.padding(24.dp)) {
                    TrayTitle(backupDate(b).text())
                    Hint(
                        stringResource(R.string.backup_file, b.name, b.str("size")),
                        Modifier.padding(bottom = 8.dp),
                    )
                    MenuRow(Ic.Download, stringResource(R.string.backup_download)) {
                        tray.close()
                        save(b.name) { out ->
                            val t = (app.api.call("GET", path) as JsonObject).str("fileToken")
                            app.api.download(
                                "utils/download?token=" + android.net.Uri.encode(t),
                                out,
                            )
                        }
                    }
                    MenuRow(Ic.History, stringResource(R.string.backup_restore_row)) {
                        page = BackupPage.Restore
                    }
                    MenuRow(Ic.Trash, stringResource(R.string.action_delete), c.error) {
                        page = BackupPage.Sure
                    }
                }
            BackupPage.Restore ->
                Column(
                    Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
                    Arrangement.spacedBy(12.dp),
                ) {
                    BackTitle(stringResource(R.string.backup_restore)) { page = BackupPage.Main }
                    Text(
                        stringResource(
                            R.string.backup_restore_title,
                            stampWritten(b.str("date")).ifEmpty { b.name },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(R.string.backup_restore_text),
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.onSurfaceVariant,
                    )
                    Group {
                        SwitchRow(stringResource(R.string.backup_restore_ok), ok, enabled = !busy) {
                            ok = it
                        }
                    }
                    Hint(stringResource(R.string.backup_restore_tip))
                    PillButton(
                        if (busy) stringResource(R.string.backup_restore_busy)
                        else stringResource(R.string.backup_restore_go),
                        Modifier.fillMaxWidth(),
                        enabled = ok,
                        loading = busy,
                        container = c.error,
                        content = c.onError,
                    ) {
                        if (busy) return@PillButton
                        busy = true
                        app.scope.launch {
                            runCatching { app.api.callLong("POST", "$path/restore", null) }
                                .onSuccess {
                                    tray.close()
                                    app.store.say(R.string.backup_restored)
                                    app.store.reloadAll()
                                }
                                .onFailure(app.store::fail)
                            busy = false
                            done()
                        }
                    }
                }
            BackupPage.Sure ->
                Confirm(
                    stringResource(R.string.backup_delete_title),
                    stringResource(R.string.backup_delete_text, backupDate(b).text(), b.name),
                    stringResource(R.string.action_delete),
                    back = { page = BackupPage.Main },
                ) {
                    app.api.call("DELETE", path)
                    tray.close()
                    done()
                }
        }
    }
}
