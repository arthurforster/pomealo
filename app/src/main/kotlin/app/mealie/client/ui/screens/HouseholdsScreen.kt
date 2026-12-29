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
import app.mealie.client.data.attempt
import app.mealie.client.data.id
import app.mealie.client.data.int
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
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SaveButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.serialization.json.JsonObject

@Composable
fun HouseholdsScreen() {
    val nav = LocalNav.current
    val tray = LocalTray.current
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
    ) { households ->
        itemsIndexed(households, key = { _, household -> household.id }) { i, household ->
            GroupLine(
                i == 0,
                i == households.lastIndex,
                Modifier,
                { nav.go(Route.Panel(Sub.HouseholdEdit, household.id)) },
            ) {
                val people = household.list("users").size
                Lines(
                    household.name,
                    stringResource(
                        R.string.two_facts,
                        household.str("group"),
                        pluralStringResource(R.plurals.people_count, people, people),
                    ),
                )
                Icon(
                    Ic.ChevronRight,
                    null,
                    Modifier.size(17.dp),
                    MaterialTheme.colorScheme.outline,
                )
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
    var choosing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        attempt { app.api.all("admin/groups") }
            .onSuccess { all ->
                groups = all
                group = all.firstOrNull { it.name == me?.group } ?: all.firstOrNull()
            }
            .onFailure(app.store::fail)
    }
    fun create(groupId: String) {
        val body = json("name" to name.trim(), "groupId" to groupId)
        app.scope.launchBusy({ busy = it }) {
            attempt { app.api.call("POST", "admin/households", body) }
                .onSuccess {
                    tray.close()
                    done()
                }
                .onFailure(app.store::fail)
        }
    }
    TrayPages(choosing, { if (it) 1 else 0 }) { atGroups ->
        if (atGroups)
            Choose(
                stringResource(R.string.households_group),
                groups,
                { it.id == group?.id },
                { it.name },
                onBack = { choosing = false },
            ) {
                group = it ?: group
                choosing = false
            }
        else
            Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
                val severalGroups = (groups?.size ?: 0) > 1
                Text(
                    stringResource(R.string.households_new),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Group {
                    TextRow(
                        stringResource(R.string.households_name),
                        name,
                        { name = it },
                        divider = severalGroups,
                        keyboard = KeyboardOptions(KeyboardCapitalization.Words),
                    )
                    if (severalGroups)
                        MenuRow(
                            null,
                            stringResource(R.string.households_group),
                            value = group?.name,
                            chevron = true,
                        ) {
                            choosing = true
                        }
                }
                Hint(stringResource(R.string.households_hint))
                PillButton(
                    stringResource(R.string.action_create),
                    Modifier.fillMaxWidth(),
                    enabled = name.isNotBlank() && group != null,
                    loading = busy,
                ) {
                    group?.let { create(it.id) }
                }
            }
    }
}

/**
 * Households that were just created have no preferences yet. These are the ones Mealie goes by
 * then, except for the week: The planner starts on Monday until somebody decides.
 */
private val NewPreferences =
    json(
        "privateHousehold" to true,
        "showAnnouncements" to true,
        "lockRecipeEditsFromOtherHouseholds" to true,
        "recipePublic" to true,
        WEEK_START to 1,
    )

/** What Mealie accepts when a household is saved. */
private fun body(household: JsonObject) =
    json(
        "id" to household.id,
        "groupId" to household.str("groupId"),
        "name" to household.name,
        "preferences" to household.obj("preferences"),
    )

@Composable
fun HouseholdEditScreen(id: String) {
    val app = LocalApp.current
    val me by app.store.user.collectAsStateWithLifecycle()
    val load = rememberLoad("household-$id") { one("admin/households/$id") }
    val loaded = load.value
    var name by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val weekStart = rememberWeekStart()
    if (name == null && loaded != null) name = loaded.name
    LoadPage(
        loaded?.name ?: stringResource(R.string.households_one),
        load,
        actions = {
            val newName = name?.trim().orEmpty()
            SaveButton(loaded != null && newName.isNotEmpty() && name != loaded.name, busy) {
                val renamed = loaded!!.with("name" to newName)
                app.scope.launchBusy({ busy = it }) {
                    attempt { app.api.call("PUT", "admin/households/$id", body(renamed)) }
                        .onSuccess {
                            load.show(renamed)
                            app.store.refreshProfile()
                            app.store.say(R.string.message_saved)
                        }
                        .onFailure(app.store::fail)
                }
            }
        },
    ) { household ->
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
        item("p") {
            // The planner of this app only ever shows the user's own household.
            val isMine = id == me?.householdId
            val preferences = household.obj("preferences") ?: NewPreferences
            val firstDay =
                if (isMine) weekStart.shown(preferences)
                else preferences.int(WEEK_START).coerceIn(0, 6)
            Column(Modifier.padding(top = 14.dp)) {
                HouseholdSwitches(preferences, firstDay) { (key, value) ->
                    val changed = household.with("preferences" to preferences.with(key to value))
                    load.change(changed) {
                        val save = suspend {
                            app.api.call("PUT", "admin/households/$id", body(changed))
                            Unit
                        }
                        if (isMine && key == WEEK_START) weekStart.change(value as Int, save)
                        else save()
                    }
                }
            }
        }
        item("d") { DeleteHousehold(household) }
    }
}

@Composable
private fun DeleteHousehold(household: JsonObject) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val people = household.list("users").size
    Column(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp)) {
        if (people > 0) Hint(pluralStringResource(R.plurals.households_not_empty, people, people))
        else
            Group {
                val anchor = remember { Anchor() }
                MenuRow(
                    Ic.Trash,
                    stringResource(R.string.households_delete),
                    MaterialTheme.colorScheme.error,
                    modifier = Modifier.anchor(anchor),
                ) {
                    tray.confirm(
                        anchor.rect,
                        txt(R.string.households_delete_title, household.name),
                        txt(R.string.households_delete_text),
                        txt(R.string.action_delete),
                    ) {
                        app.api.call("DELETE", "admin/households/${household.id}")
                        tray.close()
                        nav.back()
                    }
                }
            }
    }
}
