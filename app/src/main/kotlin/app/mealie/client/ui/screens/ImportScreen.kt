package app.mealie.client.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.PickedFile
import app.mealie.client.data.attempt
import app.mealie.client.data.id
import app.mealie.client.data.name
import app.mealie.client.data.rememberPickFile
import app.mealie.client.data.supports
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.Tile
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** An app recipes can be taken over from. [how] explains how to get the export file there. */
private class Source(
    val key: String,
    @param:StringRes val title: Int,
    @param:StringRes val how: Int,
    @param:StringRes val choose: Int = R.string.migrate_choose_zip,
    val since: Feature? = null,
)

private val Sources =
    listOf(
        Source("paprika", R.string.migrate_name_paprika, R.string.migrate_paprika),
        Source("tandoor", R.string.migrate_name_tandoor, R.string.migrate_tandoor),
        Source("copymethat", R.string.migrate_name_copymethat, R.string.migrate_copymethat),
        Source(
            "plantoeat",
            R.string.migrate_name_plantoeat,
            R.string.migrate_plantoeat,
            R.string.migrate_choose_any,
        ),
        Source("recipekeeper", R.string.migrate_name_recipekeeper, R.string.migrate_recipekeeper),
        Source(
            "myrecipebox",
            R.string.migrate_name_myrecipebox,
            R.string.migrate_myrecipebox,
            R.string.migrate_choose_csv,
        ),
        Source("nextcloud", R.string.migrate_name_nextcloud, R.string.migrate_nextcloud),
        Source(
            "cookn",
            R.string.migrate_name_cookn,
            R.string.migrate_cookn,
            since = Feature.ImportCookn,
        ),
        Source("chowdown", R.string.migrate_name_chowdown, R.string.migrate_chowdown),
        Source("mealie_alpha", R.string.migrate_name_mealie_alpha, R.string.migrate_mealie_alpha),
    )

@Composable
fun ImportScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    Hub(stringResource(R.string.migrate_title)) {
        Hint(stringResource(R.string.migrate_text), Modifier.padding(bottom = 14.dp))
        Group {
            val sources = Sources.filter {
                it.since == null || app.session.server supports it.since
            }
            sources.forEachIndexed { i, source ->
                val anchor = remember { Anchor() }
                MenuRow(
                    null,
                    stringResource(source.title),
                    modifier = Modifier.anchor(anchor),
                    divider = i < sources.lastIndex,
                    chevron = true,
                ) {
                    tray.open(anchor.rect) { SourceTray(source) }
                }
            }
        }
        Caption(stringResource(R.string.migrate_afterwards), Modifier.padding(top = 8.dp))
        Group {
            MenuRow(
                Ic.ClipboardList,
                stringResource(R.string.migrate_reports),
                duo = Tile.Blue,
                sub = stringResource(R.string.migrate_reports_sub),
                divider = app.session.server supports Feature.BulkExport,
                chevron = true,
            ) {
                nav.go(Route.Panel(Sub.Reports))
            }
            if (app.session.server supports Feature.BulkExport)
                MenuRow(
                    Ic.FileArchive,
                    stringResource(R.string.migrate_exports),
                    duo = Tile.Sand,
                    sub = stringResource(R.string.migrate_exports_sub),
                    chevron = true,
                ) {
                    nav.go(Route.Panel(Sub.Exports))
                }
        }
    }
}

@Composable
private fun SourceTray(source: Source) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var tag by rememberSaveable { mutableStateOf(true) }
    var file by remember { mutableStateOf<PickedFile?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberPickFile { file = it }
    fun start() {
        val picked = file ?: return
        if (busy) return
        busy = true
        app.scope.launch {
            try {
                attempt {
                        app.api.upload(
                            "POST",
                            "groups/migrations",
                            "archive",
                            picked.name,
                            picked.body(),
                            "migration_type" to source.key,
                            "add_migration_tag" to "$tag",
                        ) as JsonObject
                    }
                    .onSuccess {
                        tray.close()
                        app.store.reloadAll()
                        nav.go(Route.Panel(Sub.Report, it.id))
                    }
                    .onFailure(app.store::fail)
            } finally {
                busy = false
            }
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.migrate_from, stringResource(source.title)),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            stringResource(source.how),
            style = MaterialTheme.typography.bodyLarge,
            color = c.onSurfaceVariant,
        )
        Group {
            MenuRow(
                Ic.FileArchive,
                file?.name ?: stringResource(source.choose),
                divider = true,
                chevron = true,
            ) {
                pick(arrayOf("*/*"))
            }
            SwitchRow(
                stringResource(R.string.migrate_tag),
                tag,
                sub = stringResource(R.string.migrate_tag_sub),
            ) {
                tag = it
            }
        }
        PillButton(
            if (busy) stringResource(R.string.migrate_busy)
            else stringResource(R.string.migrate_start),
            Modifier.fillMaxWidth(),
            Ic.Upload,
            enabled = file != null,
            loading = busy,
        ) {
            start()
        }
    }
}
