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
import app.mealie.client.data.attempt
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
import java.io.OutputStream
import kotlinx.serialization.json.JsonObject

@Composable
fun BackupsScreen() {
    val app = LocalApp.current
    val save = rememberSaveAs("application/zip")
    val load = rememberLoad("backups") { one("admin/backups").list("imports") }
    var creating by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    val pick = rememberPickFile { file ->
        if (file.extension.lowercase() != "zip") {
            app.store.say(R.string.backup_no_zip)
            return@rememberPickFile
        }
        app.scope.launchBusy({ uploading = it }) {
            attempt {
                    app.api.upload(
                        "POST",
                        "admin/backups/upload",
                        "archive",
                        file.name,
                        file.body(),
                    )
                }
                .onSuccess { app.store.say(R.string.backup_uploaded) }
                .onFailure(app.store::fail)
            load.reload()
        }
    }
    fun create() {
        if (creating) return
        app.scope.launchBusy({ creating = it }) {
            attempt { app.api.callLong("POST", "admin/backups", null) }
                .onSuccess { app.store.say(R.string.backup_created) }
                .onFailure(app.store::fail)
            load.reload()
        }
    }
    LoadPage(
        stringResource(R.string.backup_title),
        load,
        actions = {
            RoundButton(
                if (uploading) Ic.RotateCw else Ic.Upload,
                stringResource(R.string.backup_upload),
            ) {
                if (!uploading) pick(arrayOf("application/zip", "application/octet-stream"))
            }
        },
    ) { backups ->
        item("new") {
            Column(Modifier.padding(bottom = 18.dp), Arrangement.spacedBy(12.dp)) {
                Hint(stringResource(R.string.backup_text))
                PillButton(
                    if (creating) stringResource(R.string.backup_busy)
                    else stringResource(R.string.backup_now),
                    Modifier.fillMaxWidth(),
                    Ic.Archive,
                    loading = creating,
                    onClick = ::create,
                )
            }
        }
        if (backups.isEmpty())
            item("e") {
                Empty(
                    Ic.Archive,
                    stringResource(R.string.backup_empty),
                    stringResource(R.string.backup_empty_text),
                )
            }
        itemsIndexed(backups, key = { _, backup -> backup.name }) { i, backup ->
            BackupLine(backup, i == 0, i == backups.lastIndex, save) { load.reload() }
        }
    }
}

@Composable
private fun BackupLine(
    backup: JsonObject,
    first: Boolean,
    last: Boolean,
    save: (String, suspend (OutputStream) -> Unit) -> Unit,
    done: () -> Unit,
) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val anchor = remember { Anchor() }
    GroupLine(
        first,
        last,
        Modifier.anchor(anchor),
        { tray.open(anchor.rect) { BackupTray(backup, save, done) } },
    ) {
        Icon(Ic.FileArchive, null, Modifier.size(22.dp), c.onSurfaceVariant)
        Lines(
            backupDate(backup).text(),
            stringResource(R.string.two_facts, localSize(backup.str("size")), backup.name),
            maxSub = 1,
        )
        Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
    }
}

private fun backupDate(backup: JsonObject): Txt =
    if (moment(backup.str("date")) != null) stamp(backup.str("date")) else plain(backup.name)

private enum class BackupPage {
    Main,
    Restore,
    Delete,
}

@Composable
private fun BackupTray(
    backup: JsonObject,
    save: (String, suspend (OutputStream) -> Unit) -> Unit,
    done: () -> Unit,
) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var page by remember { mutableStateOf(BackupPage.Main) }
    val toMain = { page = BackupPage.Main }
    val path = "admin/backups/" + Uri.encode(backup.name)
    // Kept here, so that leaving the page and coming back cannot start it twice.
    var agreed by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    fun restore() {
        if (restoring) return
        app.scope.launchBusy({ restoring = it }) {
            attempt { app.api.callLong("POST", "$path/restore", null) }
                .onSuccess {
                    tray.close()
                    app.store.say(R.string.backup_restored)
                    app.store.reloadAll()
                }
                .onFailure(app.store::fail)
            done()
        }
    }
    TrayPages(page, { if (it == BackupPage.Main) 0 else 1 }) { current ->
        when (current) {
            BackupPage.Main ->
                Column(Modifier.padding(24.dp)) {
                    TrayTitle(backupDate(backup).text())
                    Hint(
                        stringResource(
                            R.string.backup_file,
                            backup.name,
                            localSize(backup.str("size")),
                        ),
                        Modifier.padding(bottom = 8.dp),
                    )
                    MenuRow(Ic.Download, stringResource(R.string.backup_download)) {
                        tray.close()
                        save(backup.name) { out ->
                            val token = app.api.one(path).str("fileToken")
                            app.api.download("utils/download?token=" + Uri.encode(token), out)
                        }
                    }
                    MenuRow(Ic.History, stringResource(R.string.backup_restore_row)) {
                        page = BackupPage.Restore
                    }
                    MenuRow(
                        Ic.Trash,
                        stringResource(R.string.action_delete),
                        MaterialTheme.colorScheme.error,
                    ) {
                        page = BackupPage.Delete
                    }
                }
            BackupPage.Restore ->
                RestorePage(backup, agreed, { agreed = it }, restoring, toMain, ::restore)
            BackupPage.Delete ->
                Confirm(
                    stringResource(R.string.backup_delete_title),
                    stringResource(
                        R.string.backup_delete_text,
                        backupDate(backup).text(),
                        backup.name,
                    ),
                    stringResource(R.string.action_delete),
                    back = toMain,
                ) {
                    app.api.call("DELETE", path)
                    tray.close()
                    done()
                }
        }
    }
}

/** Restoring replaces everything on the server, so it takes a switch and a button. */
@Composable
private fun RestorePage(
    backup: JsonObject,
    agreed: Boolean,
    onAgree: (Boolean) -> Unit,
    busy: Boolean,
    back: () -> Unit,
    restore: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(12.dp),
    ) {
        BackTitle(stringResource(R.string.backup_restore), back)
        Text(
            stringResource(
                R.string.backup_restore_title,
                stampWritten(backup.str("date")).ifEmpty { backup.name },
            ),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            stringResource(R.string.backup_restore_text),
            style = MaterialTheme.typography.bodyLarge,
            color = c.onSurfaceVariant,
        )
        Group {
            SwitchRow(
                stringResource(R.string.backup_restore_ok),
                agreed,
                enabled = !busy,
                onChange = onAgree,
            )
        }
        Hint(stringResource(R.string.backup_restore_tip))
        PillButton(
            if (busy) stringResource(R.string.backup_restore_busy)
            else stringResource(R.string.backup_restore_go),
            Modifier.fillMaxWidth(),
            enabled = agreed,
            loading = busy,
            container = c.error,
            content = c.onError,
            onClick = restore,
        )
    }
}
