package app.mealie.client.ui.screens

import androidx.annotation.StringRes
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

@StringRes
private fun title(category: String) =
    when (category) {
        "bulk_import" -> R.string.report_links
        "migration" -> R.string.report_migration
        "restore" -> R.string.report_restore
        "backup" -> R.string.report_backup
        else -> R.string.report_other
    }

internal fun status(s: String): Txt =
    when (s) {
        "in-progress" -> txt(R.string.report_running)
        "success" -> txt(R.string.report_success)
        "partial" -> txt(R.string.report_partial)
        "failure" -> txt(R.string.report_failed)
        else -> plain(s)
    }

@Composable
private fun StatusIcon(s: String) {
    val c = MaterialTheme.colorScheme
    when (s) {
        "in-progress" -> Spinner(Modifier.size(22.dp), c.primary)
        "success" -> Icon(Ic.CircleCheck, null, Modifier.size(22.dp), c.primary)
        else ->
            Icon(
                Ic.TriangleAlert,
                null,
                Modifier.size(22.dp),
                if (s == "failure") c.error else c.tertiary,
            )
    }
}

/** Ergebnisse aller Importe einer Art. */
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
        if (load.value?.any { it.str("status") == "in-progress" } == true) {
            delay(2500)
            load.reload()
        }
    }
    LoadPage(stringResource(R.string.reports_title), load) { l ->
        if (l.isEmpty())
            item {
                Empty(
                    Ic.ClipboardList,
                    stringResource(R.string.reports_empty),
                    stringResource(R.string.reports_empty_text),
                )
            }
        itemsIndexed(l, key = { _, r -> r.id }) { i, r ->
            GroupLine(
                i == 0,
                i == l.lastIndex,
                onClick = { nav.go(Route.Panel(Route.Sub.Report, r.id)) },
            ) {
                StatusIcon(r.str("status"))
                Lines(
                    stringResource(title(r.str("category"))),
                    stringResource(
                        R.string.report_line,
                        status(r.str("status")).text(),
                        stamp(r.str("timestamp")).text(),
                    ),
                )
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), MaterialTheme.colorScheme.outline)
            }
        }
    }
}

/** Ein Bericht. Solange der Server arbeitet, füllt er sich von selbst. */
@Composable
fun ReportScreen(id: String) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("report-$id") { one("groups/reports/$id") }
    val r = load.value
    LaunchedEffect(r) {
        if (r?.str("status") == "in-progress") {
            delay(2000)
            load.reload()
        }
    }
    val ran = remember { booleanArrayOf(false) }
    LaunchedEffect(r?.str("status")) {
        if (r?.str("status") == "in-progress") ran[0] = true
        else if (r != null && ran[0]) {
            ran[0] = false
            app.store.reloadAll()
        }
    }
    val a = remember { Anchor() }
    LoadPage(
        stringResource(title(r?.str("category").orEmpty())),
        load,
        actions = {
            if (r != null && r.str("status") != "in-progress")
                RoundButton(Ic.Trash, stringResource(R.string.report_delete), Modifier.anchor(a)) {
                    tray.confirm(
                        a.rect,
                        txt(R.string.report_delete_title),
                        txt(R.string.report_delete_text, stampWritten(r.str("timestamp"))),
                        txt(R.string.action_delete),
                    ) {
                        app.api.call("DELETE", "groups/reports/$id")
                        nav.back()
                    }
                }
        },
    ) { v ->
        val e = v.list("entries").reversed()
        item("state") {
            GroupLine(true, true, Modifier.padding(bottom = 16.dp), null) {
                StatusIcon(v.str("status"))
                val bad = e.count { !it.flag("success") }
                Lines(
                    status(v.str("status")).text(),
                    if (e.isEmpty()) stamp(v.str("timestamp")).text()
                    else if (bad > 0)
                        stringResource(R.string.report_done_and_failed, e.size - bad, bad)
                    else pluralStringResource(R.plurals.report_done, e.size, e.size),
                )
            }
        }
        if (v.str("status") == "in-progress")
            item("hint") {
                Hint(stringResource(R.string.report_server_works), Modifier.padding(bottom = 14.dp))
            }
        itemsIndexed(e, key = { _, x -> x.id }) { i, x ->
            GroupLine(i == 0, i == e.lastIndex, onClick = null) {
                val ok = x.flag("success")
                Icon(
                    if (ok) Ic.Check else Ic.X,
                    if (ok) stringResource(R.string.report_entry_ok)
                    else stringResource(R.string.report_entry_failed),
                    Modifier.size(18.dp),
                    if (ok) c.primary else c.error,
                )
                Lines(x.str("message"), x.str("exception").takeIf { it.isNotBlank() }, maxSub = 4)
            }
        }
    }
}
