package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.str
import app.mealie.client.data.txt
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SaveButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

@Composable
fun HouseholdsScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("households") { all("admin/households") }
    val plus = remember { Anchor() }
    LoadPage(
        stringResource(R.string.households_title),
        load,
        actions = {
            RoundButton(Ic.Plus, stringResource(R.string.households_new), Modifier.anchor(plus)) {
                tray.open(plus.rect) { NewHouseholdTray { load.reload() } }
            }
        },
    ) { l ->
        itemsIndexed(l, key = { _, h -> h.id }) { i, h ->
            GroupLine(
                i == 0,
                i == l.lastIndex,
                Modifier,
                { nav.go(Route.Panel(Sub.HouseholdEdit, h.id)) },
            ) {
                val n = h.list("users").size
                Lines(
                    h.name,
                    stringResource(
                        R.string.two_facts,
                        h.str("group"),
                        pluralStringResource(R.plurals.people_count, n, n),
                    ),
                )
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

@Composable
private fun NewHouseholdTray(done: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val me by app.store.user.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var groups by remember { mutableStateOf<List<JsonObject>?>(null) }
    var group by remember { mutableStateOf<JsonObject?>(null) }
    var page by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        runCatching { app.api.all("admin/groups") }
            .onSuccess {
                groups = it
                group = it.firstOrNull { g -> g.name == me?.group } ?: it.firstOrNull()
            }
            .onFailure(app.store::fail)
    }
    TrayPages(page, { it }) { p ->
        if (p == 1)
            Choose(
                stringResource(R.string.households_group),
                groups,
                { it.id == group?.id },
                { it.name },
                onBack = { page = 0 },
            ) {
                group = it ?: group
                page = 0
            }
        else
            Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.households_new),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Group {
                    TextRow(
                        stringResource(R.string.households_name),
                        name,
                        { name = it },
                        divider = (groups?.size ?: 0) > 1,
                        keyboard = KeyboardOptions(KeyboardCapitalization.Words),
                    )
                    if ((groups?.size ?: 0) > 1)
                        MenuRow(
                            null,
                            stringResource(R.string.households_group),
                            value = group?.name,
                            chevron = true,
                        ) {
                            page = 1
                        }
                }
                Hint(stringResource(R.string.households_hint))
                PillButton(
                    stringResource(R.string.action_create),
                    Modifier.fillMaxWidth(),
                    enabled = name.isNotBlank() && group != null,
                    loading = busy,
                ) {
                    busy = true
                    app.scope.launch {
                        runCatching {
                                app.api.call(
                                    "POST",
                                    "admin/households",
                                    json("name" to name.trim(), "groupId" to group!!.id),
                                )
                            }
                            .onSuccess {
                                tray.close()
                                done()
                            }
                            .onFailure(app.store::fail)
                        busy = false
                    }
                }
            }
    }
}

@Composable
fun HouseholdEditScreen(id: String) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val me by app.store.user.collectAsStateWithLifecycle()
    val load = rememberLoad("household-$id") { one("admin/households/$id") }
    val h = load.value
    var name by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    if (name == null && h != null) name = h.name
    fun body(x: JsonObject) =
        json(
            "id" to x.id,
            "groupId" to x.str("groupId"),
            "name" to x.name,
            "preferences" to x.obj("preferences"),
        )
    LoadPage(
        h?.name ?: stringResource(R.string.households_one),
        load,
        actions = {
            SaveButton(h != null && !name.isNullOrBlank() && name != h.name, busy) {
                busy = true
                val n = h!!.with("name" to name!!.trim())
                app.scope.launch {
                    runCatching { app.api.call("PUT", "admin/households/$id", body(n)) }
                        .onSuccess {
                            load.show(n)
                            app.store.refreshProfile()
                            app.store.say(R.string.message_saved)
                        }
                        .onFailure(app.store::fail)
                    busy = false
                }
            }
        },
    ) { v ->
        item("n") {
            Group {
                TextRow(
                    stringResource(R.string.households_name),
                    name.orEmpty(),
                    { name = it },
                    keyboard = KeyboardOptions(KeyboardCapitalization.Words),
                )
            }
        }
        // Frisch angelegte Haushalte haben noch keine Einstellungen; dann gilt, was Mealie sonst
        // vorgibt.
        (v.obj("preferences")
                ?: json(
                    "privateHousehold" to true,
                    "showAnnouncements" to true,
                    "lockRecipeEditsFromOtherHouseholds" to true,
                    "firstDayOfWeek" to 1,
                ))
            .let { p ->
                item("p") {
                    Column(Modifier.padding(top = 14.dp)) {
                        HouseholdSwitches(p) { ch ->
                            val n = v.with("preferences" to p.with(ch))
                            load.change(n) {
                                app.api.call("PUT", "admin/households/$id", body(n))
                                if (id == me?.householdId && ch.first == "firstDayOfWeek") {
                                    app.session.weekStart = ch.second as Int
                                    app.session.weekChosen = true
                                    app.store.touchPlan()
                                }
                            }
                        }
                    }
                }
            }
        item("d") {
            val n = v.list("users").size
            Column(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp)) {
                if (n > 0) Hint(pluralStringResource(R.plurals.households_not_empty, n, n))
                else
                    Group {
                        val a = remember { Anchor() }
                        MenuRow(
                            Ic.Trash,
                            stringResource(R.string.households_delete),
                            c.error,
                            modifier = Modifier.anchor(a),
                        ) {
                            tray.confirm(
                                a.rect,
                                txt(R.string.households_delete_title, v.name),
                                txt(R.string.households_delete_text),
                                txt(R.string.action_delete),
                            ) {
                                app.api.call("DELETE", "admin/households/$id")
                                tray.close()
                                nav.back()
                            }
                        }
                    }
            }
        }
    }
}

@Composable
fun GroupsScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("groups") { all("admin/groups") }
    val plus = remember { Anchor() }
    LoadPage(
        stringResource(R.string.groups_title),
        load,
        actions = {
            RoundButton(Ic.Plus, stringResource(R.string.groups_new), Modifier.anchor(plus)) {
                tray.open(plus.rect) { GroupTray(null) { load.reload() } }
            }
        },
    ) { l ->
        item("h") { Hint(stringResource(R.string.groups_hint), Modifier.padding(bottom = 14.dp)) }
        itemsIndexed(l, key = { _, g -> g.id }) { i, g ->
            val a = remember { Anchor() }
            GroupLine(
                i == 0,
                i == l.lastIndex,
                Modifier.anchor(a),
                { tray.open(a.rect) { GroupTray(g) { load.reload() } } },
            ) {
                val h = g.list("households").size
                val u = g.list("users").size
                Lines(
                    g.name,
                    stringResource(
                        R.string.two_facts,
                        pluralStringResource(R.plurals.households_count, h, h),
                        pluralStringResource(R.plurals.people_count, u, u),
                    ),
                )
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

@Composable
private fun GroupTray(g: JsonObject?, done: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(g?.name.orEmpty()) }
    var prefs by remember { mutableStateOf(g?.obj("preferences")) }
    var sure by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    fun save() {
        busy = true
        app.scope.launch {
            runCatching {
                    if (g == null) app.api.call("POST", "admin/groups", json("name" to name.trim()))
                    // Ohne „aiProviderSettings“ bleiben die KI-Anbieter, wie sie sind.
                    else
                        app.api.call(
                            "PUT",
                            "admin/groups/${g.id}",
                            json("id" to g.id, "name" to name.trim(), "preferences" to prefs),
                        )
                }
                .onSuccess {
                    app.store.refreshProfile()
                    tray.close()
                    done()
                }
                .onFailure(app.store::fail)
            busy = false
        }
    }
    TrayPages(sure, { if (it) 1 else 0 }) { s ->
        if (s && g != null)
            Confirm(
                stringResource(R.string.households_delete_title, g.name),
                stringResource(R.string.groups_delete_text),
                stringResource(R.string.action_delete),
                back = { sure = false },
            ) {
                app.api.call("DELETE", "admin/groups/${g.id}")
                tray.close()
                done()
            }
        else
            Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
                Text(
                    if (g == null) stringResource(R.string.groups_new) else g.name,
                    style = MaterialTheme.typography.headlineMedium,
                )
                Group {
                    TextRow(
                        stringResource(R.string.households_name),
                        name,
                        { name = it },
                        divider = prefs != null,
                        keyboard = KeyboardOptions(KeyboardCapitalization.Words),
                    )
                    prefs?.let { p ->
                        SwitchRow(
                            stringResource(R.string.group_private),
                            p.flag("privateGroup"),
                            sub = stringResource(R.string.groups_private_sub),
                            divider = true,
                        ) {
                            prefs = p.with("privateGroup" to it)
                        }
                        if ("showAnnouncements" in p)
                            SwitchRow(
                                stringResource(R.string.mealie_news),
                                p.flag("showAnnouncements"),
                                sub = stringResource(R.string.mealie_news_sub),
                            ) {
                                prefs = p.with("showAnnouncements" to it)
                            }
                    }
                }
                PillButton(
                    if (g == null) stringResource(R.string.action_create)
                    else stringResource(R.string.action_save),
                    Modifier.fillMaxWidth(),
                    enabled = name.isNotBlank(),
                    loading = busy,
                ) {
                    save()
                }
                if (g != null)
                    if (g.list("users").isEmpty())
                        MenuRow(Ic.Trash, stringResource(R.string.groups_delete), c.error) {
                            sure = true
                        }
                    else Hint(stringResource(R.string.groups_not_empty))
            }
    }
}
