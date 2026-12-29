package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.Files
import app.mealie.client.data.attempt
import app.mealie.client.data.day
import app.mealie.client.data.id
import app.mealie.client.data.moment
import app.mealie.client.data.rememberSaveAs
import app.mealie.client.data.str
import app.mealie.client.data.txt
import app.mealie.client.data.written
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** Finished zip files from "Manage recipes". */
@Composable
fun ExportsScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val load =
        rememberLoad("exports") {
            all("recipes/bulk-actions/export").sortedByDescending { it.str("expires") }
        }
    val delete = remember { Anchor() }
    val save = rememberSaveAs("application/zip")
    LoadPage(
        stringResource(R.string.exports_title),
        load,
        actions = {
            if (!load.value.isNullOrEmpty())
                RoundButton(
                    Ic.Trash,
                    stringResource(R.string.exports_delete_all),
                    Modifier.anchor(delete),
                ) {
                    tray.confirm(
                        delete.rect,
                        txt(R.string.exports_delete_title),
                        txt(R.string.exports_delete_text),
                        txt(R.string.action_delete),
                    ) {
                        app.api.call("DELETE", "recipes/bulk-actions/export/purge")
                        load.reload()
                    }
                }
        },
    ) { exports ->
        if (exports.isEmpty())
            item {
                Empty(
                    Ic.FileArchive,
                    stringResource(R.string.exports_empty),
                    stringResource(R.string.exports_empty_text),
                )
            }
        else
            item("h") {
                Hint(stringResource(R.string.exports_text), Modifier.padding(bottom = 14.dp))
            }
        itemsIndexed(exports, key = { _, export -> export.id }) { i, export ->
            val name = stringResource(R.string.exports_file, export.str("filename").take(8))
            GroupLine(
                i == 0,
                i == exports.lastIndex,
                onClick = { save(name) { app.api.download(app.exportPath(export.id), it) } },
            ) {
                ExportLine(export, name)
            }
        }
    }
}

/** Every download needs a token of its own. */
private suspend fun MealieApp.exportPath(id: String): String {
    val token = api.one("recipes/bulk-actions/export/$id/download").str("fileToken")
    return "utils/download?token=$token"
}

@Composable
private fun RowScope.ExportLine(export: JsonObject, name: String) {
    val app = LocalApp.current
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    val until = moment(export.str("expires"))?.day()?.written()
    fun share() {
        app.scope.launch {
            attempt { app.api.download(app.exportPath(export.id), Files.temp(context, name)) }
                .onSuccess { Files.share(context, it) }
                .onFailure(app.store::fail)
        }
    }
    Icon(Ic.FileArchive, null, Modifier.size(22.dp), c.onSurfaceVariant)
    Lines(
        stringResource(R.string.exports_row, localSize(export.str("size"))),
        until?.let { stringResource(R.string.exports_until, it) },
    )
    Icon(
        Ic.Share,
        stringResource(R.string.action_share),
        pressIcon { share() }.size(20.dp),
        c.primary,
    )
}
