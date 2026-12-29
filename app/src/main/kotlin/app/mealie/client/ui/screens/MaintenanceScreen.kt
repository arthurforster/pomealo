package app.mealie.client.ui.screens

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.obj
import app.mealie.client.data.str
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.InfoRow
import app.mealie.client.ui.components.Load
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.serialization.json.JsonObject

/** What takes up space on the server, and what of it can go. */
@Composable
fun MaintenanceScreen() {
    val load =
        rememberLoad("maintenance") {
            json(
                "summary" to one("admin/maintenance"),
                "storage" to one("admin/maintenance/storage"),
            )
        }
    LoadPage(stringResource(R.string.clean_title), load) { loaded ->
        val summary = loaded.obj("summary") ?: return@LoadPage
        val storage = loaded.obj("storage") ?: return@LoadPage
        item("s") {
            Caption(stringResource(R.string.clean_storage))
            Group {
                Rows(
                    R.string.clean_recipes to localSize(storage.str("recipesDirSize")),
                    R.string.clean_backups to localSize(storage.str("backupsDirSize")),
                    R.string.clean_groups to localSize(storage.str("groupsDirSize")),
                    R.string.clean_avatars to localSize(storage.str("userDirSize")),
                    R.string.clean_temp to localSize(storage.str("tempDirSize")),
                    R.string.clean_total to localSize(summary.str("dataDirSize")),
                )
            }
        }
        item("c") {
            Caption(stringResource(R.string.clean_heading), Modifier.padding(top = 14.dp))
            Group {
                val images = summary.int("cleanableImages")
                val folders = summary.int("cleanableDirs")
                Clean(
                    "temp",
                    R.string.clean_temp_action,
                    localSize(storage.str("tempDirSize")),
                    R.string.clean_temp_title,
                    R.string.clean_temp_text,
                    load,
                )
                Clean(
                    "images",
                    R.string.clean_images_action,
                    countOrNothing(R.plurals.clean_images_count, images),
                    R.string.clean_images_title,
                    R.string.clean_images_text,
                    load,
                )
                Clean(
                    "recipe-folders",
                    R.string.clean_folders_action,
                    countOrNothing(R.plurals.clean_folders_count, folders),
                    R.string.clean_folders_title,
                    R.string.clean_folders_text,
                    load,
                    last = true,
                )
            }
        }
    }
}

/** Rows that only show something: a name and its value. */
@Composable
internal fun Rows(vararg rows: Pair<Int, String>) = rows.forEachIndexed { i, (name, value) ->
    InfoRow(stringResource(name), value, i < rows.lastIndex)
}

@Composable
private fun countOrNothing(@PluralsRes id: Int, count: Int) =
    if (count == 0) stringResource(R.string.clean_nothing)
    else pluralStringResource(id, count, count)

/** Asks with [title] and [text], then lets Mealie clean up [path]. */
@Composable
private fun Clean(
    path: String,
    @StringRes action: Int,
    sub: String,
    @StringRes title: Int,
    @StringRes text: Int,
    load: Load<JsonObject>,
    last: Boolean = false,
) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val anchor = remember { Anchor() }
    MenuRow(
        Ic.Eraser,
        stringResource(action),
        sub = sub,
        modifier = Modifier.anchor(anchor),
        divider = !last,
        chevron = true,
    ) {
        tray.confirm(anchor.rect, txt(title), txt(text), txt(R.string.clean_heading)) {
            app.api.callLong("POST", "admin/maintenance/clean/$path", null)
            tray.close()
            app.store.say(R.string.clean_done)
            load.reload()
        }
    }
}
