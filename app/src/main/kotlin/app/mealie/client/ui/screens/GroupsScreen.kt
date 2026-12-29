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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.attempt
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.serialization.json.JsonObject

@Composable
fun GroupsScreen() {
    val tray = LocalTray.current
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
    ) { groups ->
        item("h") { Hint(stringResource(R.string.groups_hint), Modifier.padding(bottom = 14.dp)) }
        itemsIndexed(groups, key = { _, group -> group.id }) { i, group ->
            val anchor = remember { Anchor() }
            GroupLine(
                i == 0,
                i == groups.lastIndex,
                Modifier.anchor(anchor),
                { tray.open(anchor.rect) { GroupTray(group) { load.reload() } } },
            ) {
                val households = group.list("households").size
                val people = group.list("users").size
                Lines(
                    group.name,
                    stringResource(
                        R.string.two_facts,
                        pluralStringResource(R.plurals.households_count, households, households),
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

/** Creates a group or edits [group]. */
@Composable
private fun GroupTray(group: JsonObject?, done: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var name by remember { mutableStateOf(group?.name.orEmpty()) }
    var preferences by remember { mutableStateOf(group?.obj("preferences")) }
    var deleting by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    fun save() =
        app.scope.launchBusy({ busy = it }) {
            attempt {
                    if (group == null)
                        app.api.call("POST", "admin/groups", json("name" to name.trim()))
                    else
                    // Without "aiProviderSettings" the AI providers stay as they are.
                    app.api.call(
                            "PUT",
                            "admin/groups/${group.id}",
                            json(
                                "id" to group.id,
                                "name" to name.trim(),
                                "preferences" to preferences,
                            ),
                        )
                }
                .onSuccess {
                    app.store.refreshProfile()
                    tray.close()
                    done()
                }
                .onFailure(app.store::fail)
        }
    TrayPages(deleting, { if (it) 1 else 0 }) { atConfirm ->
        if (atConfirm && group != null)
            Confirm(
                stringResource(R.string.households_delete_title, group.name),
                stringResource(R.string.groups_delete_text),
                stringResource(R.string.action_delete),
                back = { deleting = false },
            ) {
                app.api.call("DELETE", "admin/groups/${group.id}")
                tray.close()
                done()
            }
        else
            Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
                Text(
                    group?.name ?: stringResource(R.string.groups_new),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Group {
                    TextRow(
                        stringResource(R.string.households_name),
                        name,
                        { name = it },
                        divider = preferences != null,
                        keyboard = KeyboardOptions(KeyboardCapitalization.Words),
                    )
                    preferences?.let { now -> GroupSwitches(now) { preferences = it } }
                }
                PillButton(
                    if (group == null) stringResource(R.string.action_create)
                    else stringResource(R.string.action_save),
                    Modifier.fillMaxWidth(),
                    enabled = name.isNotBlank(),
                    loading = busy,
                    onClick = ::save,
                )
                if (group != null && group.list("users").isEmpty())
                    MenuRow(
                        Ic.Trash,
                        stringResource(R.string.groups_delete),
                        MaterialTheme.colorScheme.error,
                    ) {
                        deleting = true
                    }
                else if (group != null) Hint(stringResource(R.string.groups_not_empty))
            }
    }
}

@Composable
private fun GroupSwitches(preferences: JsonObject, onChange: (JsonObject) -> Unit) {
    SwitchRow(
        stringResource(R.string.group_private),
        preferences.flag("privateGroup"),
        sub = stringResource(R.string.groups_private_sub),
        divider = true,
    ) {
        onChange(preferences.with("privateGroup" to it))
    }
    if ("showAnnouncements" in preferences)
        SwitchRow(
            stringResource(R.string.mealie_news),
            preferences.flag("showAnnouncements"),
            sub = stringResource(R.string.mealie_news_sub),
        ) {
            onChange(preferences.with("showAnnouncements" to it))
        }
}
