package app.mealie.client.ui.screens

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
import androidx.compose.ui.unit.dp
import app.mealie.client.data.Feature
import app.mealie.client.data.PickedFile
import app.mealie.client.data.Recipe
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

private class Source(val key: String, val title: String, val how: String, val types: String = "Zip-Datei", val since: Feature? = null)

private val Sources = listOf(
    Source("paprika", "Paprika", "Exportiere deine Rezepte in Paprika und ändere die Endung der Datei in .zip."),
    Source("tandoor", "Tandoor", "Exportiere deine Rezepte in Tandoor im Format „Default“."),
    Source("copymethat", "Copy Me That", "Exportiere deine Rezepte dort als HTML. Du bekommst eine Zip-Datei."),
    Source("plantoeat", "Plan to Eat", "Exportiere deine Rezepte dort.", "Zip-, CSV- oder Textdatei"),
    Source("recipekeeper", "Recipe Keeper", "Exportiere deine Rezepte dort als Zip."),
    Source("myrecipebox", "My Recipe Box", "Exportiere deine Rezepte dort als CSV.", "CSV-Datei"),
    Source("nextcloud", "Nextcloud Kochbuch", "Lade den Rezepte-Ordner aus Nextcloud als Zip herunter."),
    Source("cookn", "Cook'n", "Exportiere ein Kochbuch oder Menü im Format „Cook'n“ und ändere die Endung der Datei in .zip.", since = Feature.ImportCookn),
    Source("chowdown", "Chowdown", "Lade das Repository als Zip herunter."),
    Source("mealie_alpha", "Mealie vor Version 1", "Exportiere die Rezepte aus der alten Installation als Zip."),
)

@Composable
fun ImportScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    Hub("Rezepte umziehen") {
        Hint("Hol deine Sammlung aus einem anderen Programm. Was du schon in Mealie hast, bleibt unverändert.", Modifier.padding(bottom = 14.dp))
        Group {
            val sources = Sources.filter { it.since == null || app.session.server supports it.since }
            sources.forEachIndexed { i, s ->
                val a = remember { Anchor() }
                MenuRow(null, s.title, modifier = Modifier.anchor(a), divider = i < sources.lastIndex, chevron = true) { tray.open(a.rect) { SourceTray(s) } }
            }
        }
        Caption("Danach", Modifier.padding(top = 8.dp))
        Group {
            MenuRow(Ic.ClipboardList, "Berichte", duo = Tile.Blue, sub = "Was geklappt hat und was nicht", divider = app.session.server supports Feature.BulkExport, chevron = true) { nav.go(Route.Panel(Sub.Reports)) }
            if (app.session.server supports Feature.BulkExport) MenuRow(Ic.FileArchive, "Exporte", duo = Tile.Sand, sub = "Zip-Dateien aus „Rezepte verwalten“", chevron = true) { nav.go(Route.Panel(Sub.Exports)) }
        }
    }
}

@Composable
private fun SourceTray(s: Source) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var tag by rememberSaveable { mutableStateOf(true) }
    var file by remember { mutableStateOf<PickedFile?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberPickFile { file = it }
    fun go() {
        val f = file ?: return
        if (busy) return
        busy = true
        app.scope.launch {
            runCatching { app.api.upload("POST", "groups/migrations", "archive", f.name, f.body(), "migration_type" to s.key, "add_migration_tag" to "$tag") as JsonObject }
                .onSuccess { tray.close(); app.store.reloadAll(); nav.go(Route.Panel(Sub.Report, it.id)) }.onFailure(app.store::fail)
            busy = false
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text("Aus ${s.title}", style = MaterialTheme.typography.headlineMedium)
        Text(s.how, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
        Group {
            MenuRow(Ic.FileArchive, file?.name ?: "${s.types} auswählen", divider = true, chevron = true) { pick(arrayOf("*/*")) }
            SwitchRow("Neue Rezepte markieren", tag, sub = "Alle bekommen einen eigenen Tag, so findest du sie wieder") { tag = it }
        }
        PillButton(if (busy) "Zieht um, das kann dauern" else "Umziehen", Modifier.fillMaxWidth(), Ic.Upload, enabled = file != null, loading = busy) { go() }
    }
}
