package app.mealie.client.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Txt
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.list
import app.mealie.client.data.plain
import app.mealie.client.data.stamp
import app.mealie.client.data.stampWritten
import app.mealie.client.data.str
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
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
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject

/** What Mealie says while a report is still being written. */
private const val RUNNING = "in-progress"

@StringRes
private fun title(category: String) =
    when (category) {
        "bulk_import" -> R.string.report_links
        "migration" -> R.string.report_migration
        "restore" -> R.string.report_restore
        "backup" -> R.string.report_backup
        else -> R.string.report_other
    }

private fun status(status: String): Txt =
    when (status) {
        RUNNING -> txt(R.string.report_running)
        "success" -> txt(R.string.report_success)
        "partial" -> txt(R.string.report_partial)
        "failure" -> txt(R.string.report_failed)
        else -> plain(status)
    }

@Composable
private fun StatusIcon(status: String) {
    val c = MaterialTheme.colorScheme
    val size = Modifier.size(22.dp)
    when (status) {
        RUNNING -> Spinner(size, c.primary)
        "success" -> Icon(Ic.CircleCheck, null, size, c.primary)
        "failure" -> Icon(Ic.TriangleAlert, null, size, c.error)
        else -> Icon(Ic.TriangleAlert, null, size, c.tertiary)
    }
}

/** The results of all imports of one [type], or of every type if it is empty. */
@Composable
fun ReportsScreen(type: String) {
    val nav = LocalNav.current
    val load =
        rememberLoad("reports-$type") {
            all("groups/reports", "report_type" to type.ifEmpty { null }).sortedByDescending {
                it.str("timestamp")
            }
        }
    LaunchedEffect(load.value) {
        if (load.value?.any { it.str("status") == RUNNING } == true) {
            delay(2500)
            load.reload()
        }
    }
    LoadPage(stringResource(R.string.reports_title), load) { reports ->
        if (reports.isEmpty())
            item {
                Empty(
                    Ic.ClipboardList,
                    stringResource(R.string.reports_empty),
                    stringResource(R.string.reports_empty_text),
                )
            }
        itemsIndexed(reports, key = { _, report -> report.id }) { i, report ->
            GroupLine(
                i == 0,
                i == reports.lastIndex,
                onClick = { nav.go(Route.Panel(Route.Sub.Report, report.id)) },
            ) {
                StatusIcon(report.str("status"))
                Lines(
                    stringResource(title(report.str("category"))),
                    stringResource(
                        R.string.report_line,
                        status(report.str("status")).text(),
                        stamp(report.str("timestamp")).text(),
                    ),
                )
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), MaterialTheme.colorScheme.outline)
            }
        }
    }
}

/** One report. It fills up by itself while the server is working. */
@Composable
fun ReportScreen(id: String) {
    val app = LocalApp.current
    val load = rememberLoad("report-$id") { one("groups/reports/$id") }
    val current = load.value
    LaunchedEffect(current) {
        if (current?.str("status") == RUNNING) {
            delay(2000)
            load.reload()
        }
    }
    // An import that ends while somebody is watching has brought new recipes.
    val wasRunning = remember { booleanArrayOf(false) }
    LaunchedEffect(current?.str("status")) {
        if (current?.str("status") == RUNNING) wasRunning[0] = true
        else if (current != null && wasRunning[0]) {
            wasRunning[0] = false
            app.store.reloadAll()
        }
    }
    LoadPage(
        stringResource(title(current?.str("category").orEmpty())),
        load,
        actions = {
            if (current != null && current.str("status") != RUNNING) DeleteReport(id, current)
        },
    ) { report ->
        val entries = report.list("entries").reversed()
        item("state") { ReportState(report, entries) }
        if (report.str("status") == RUNNING)
            item("hint") {
                Hint(stringResource(R.string.report_server_works), Modifier.padding(bottom = 14.dp))
            }
        itemsIndexed(entries, key = { _, entry -> entry.id }) { i, entry ->
            GroupLine(i == 0, i == entries.lastIndex, onClick = null) { ReportEntry(entry) }
        }
    }
}

@Composable
private fun DeleteReport(id: String, report: JsonObject) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val anchor = remember { Anchor() }
    RoundButton(Ic.Trash, stringResource(R.string.report_delete), Modifier.anchor(anchor)) {
        tray.confirm(
            anchor.rect,
            txt(R.string.report_delete_title),
            txt(R.string.report_delete_text, stampWritten(report.str("timestamp"))),
            txt(R.string.action_delete),
        ) {
            app.api.call("DELETE", "groups/reports/$id")
            nav.back()
        }
    }
}

@Composable
private fun ReportState(report: JsonObject, entries: List<JsonObject>) {
    val failed = entries.count { !it.flag("success") }
    GroupLine(true, true, Modifier.padding(bottom = 16.dp), null) {
        StatusIcon(report.str("status"))
        Lines(
            status(report.str("status")).text(),
            when {
                entries.isEmpty() -> stamp(report.str("timestamp")).text()
                failed > 0 ->
                    stringResource(R.string.report_done_and_failed, entries.size - failed, failed)
                else -> pluralStringResource(R.plurals.report_done, entries.size, entries.size)
            },
        )
    }
}

@Composable
private fun RowScope.ReportEntry(entry: JsonObject) {
    val c = MaterialTheme.colorScheme
    val ok = entry.flag("success")
    Icon(
        if (ok) Ic.Check else Ic.X,
        if (ok) stringResource(R.string.report_entry_ok)
        else stringResource(R.string.report_entry_failed),
        Modifier.size(18.dp),
        if (ok) c.primary else c.error,
    )
    Lines(entry.str("message"), entry.str("exception").takeIf { it.isNotBlank() }, maxSub = 4)
}
