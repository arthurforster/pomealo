package app.mealie.client.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.attempt
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Dot
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.Load
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private const val PATH = "households/events/notifications"

private class EventGroup(@param:StringRes val title: Int, vararg val events: Pair<String, Int>)

/** Everything Mealie can tell about, by the names it uses for the options. */
private val Events =
    listOf(
        EventGroup(
            R.string.event_recipes,
            "recipeCreated" to R.string.event_recipe_created,
            "recipeUpdated" to R.string.event_recipe_updated,
            "recipeDeleted" to R.string.event_recipe_deleted,
        ),
        EventGroup(
            R.string.event_plan,
            "mealplanEntryCreated" to R.string.event_plan_created,
            "mealplanEntryUpdated" to R.string.event_plan_updated,
            "mealplanEntryDeleted" to R.string.event_plan_deleted,
        ),
        EventGroup(
            R.string.event_shopping,
            "shoppingListCreated" to R.string.event_list_created,
            "shoppingListUpdated" to R.string.event_list_updated,
            "shoppingListDeleted" to R.string.event_list_deleted,
        ),
        EventGroup(R.string.event_people, "userSignup" to R.string.event_user_signup),
        EventGroup(
            R.string.event_cookbooks,
            "cookbookCreated" to R.string.event_cookbook_created,
            "cookbookUpdated" to R.string.event_cookbook_updated,
            "cookbookDeleted" to R.string.event_cookbook_deleted,
        ),
        EventGroup(
            R.string.event_tags,
            "tagCreated" to R.string.event_tag_created,
            "tagUpdated" to R.string.event_tag_updated,
            "tagDeleted" to R.string.event_tag_deleted,
        ),
        EventGroup(
            R.string.event_categories,
            "categoryCreated" to R.string.event_category_created,
            "categoryUpdated" to R.string.event_category_updated,
            "categoryDeleted" to R.string.event_category_deleted,
        ),
        EventGroup(
            R.string.event_labels,
            "labelCreated" to R.string.event_label_created,
            "labelUpdated" to R.string.event_label_updated,
            "labelDeleted" to R.string.event_label_deleted,
        ),
    )

@Composable
fun NotifiersScreen() {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("notifiers") { all(PATH) }
    val plus = remember { Anchor() }
    LoadPage(
        stringResource(R.string.notify_title),
        load,
        actions = {
            RoundButton(Ic.Plus, stringResource(R.string.notify_new), Modifier.anchor(plus)) {
                tray.open(plus.rect) { NotifierTray(null, load) }
            }
        },
    ) { notifiers ->
        if (notifiers.isEmpty())
            item("e") {
                Empty(
                    Ic.Bell,
                    stringResource(R.string.notify_empty),
                    stringResource(R.string.notify_empty_text),
                )
            }
        itemsIndexed(notifiers, key = { _, notifier -> notifier.id }) { i, notifier ->
            val anchor = remember { Anchor() }
            GroupLine(
                i == 0,
                i == notifiers.lastIndex,
                Modifier.anchor(anchor),
                { tray.open(anchor.rect) { NotifierTray(notifier, load) } },
            ) {
                val enabled = notifier.flag("enabled")
                val options = notifier.obj("options")
                val count = Events.sumOf { group ->
                    group.events.count { (key, _) -> options?.flag(key) == true }
                }
                Dot(if (enabled) c.secondary else c.outline)
                Lines(
                    notifier.name,
                    when {
                        !enabled -> stringResource(R.string.hook_paused)
                        count == 0 -> stringResource(R.string.notify_none)
                        else -> pluralStringResource(R.plurals.notify_events, count, count)
                    },
                )
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

/** Creates a notifier or edits [notifier]. */
@Composable
private fun NotifierTray(notifier: JsonObject?, load: Load<List<JsonObject>>) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var name by remember { mutableStateOf(notifier?.name.orEmpty()) }
    var url by remember { mutableStateOf("") }
    var enabled by remember { mutableStateOf(notifier?.flag("enabled") ?: true) }
    var options by remember { mutableStateOf(notifier?.obj("options") ?: json()) }
    var deleting by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    // Mealie creates a notifier with nothing switched on, so a new one is saved right after.
    suspend fun create() =
        app.api.call("POST", PATH, json("name" to name.trim(), "appriseUrl" to url.trim()))
            as JsonObject
    fun save() =
        app.scope.launchBusy({ busy = it }) {
            attempt {
                val target = notifier ?: create()
                val allOptions = JsonObject(target.obj("options").orEmpty() + options)
                // The address stays secret: Mealie keeps the old one unless a new one is sent.
                app.api.call(
                    "PUT",
                    "$PATH/${target.id}",
                    target.with(
                        "name" to name.trim(),
                        "appriseUrl" to url.trim().ifEmpty { null },
                        "enabled" to enabled,
                        "options" to allOptions,
                    ),
                )
            }
                .onSuccess {
                    load.reload()
                    tray.close()
                }
                .onFailure {
                    app.store.fail(it)
                    load.reload()
                }
        }
    TrayPages(deleting, { if (it) 1 else 0 }) { atConfirm ->
        if (atConfirm && notifier != null)
            Confirm(
                stringResource(R.string.notify_delete_title, notifier.name),
                stringResource(R.string.notify_delete_text),
                stringResource(R.string.action_delete),
                back = { deleting = false },
            ) {
                app.api.call("DELETE", "$PATH/${notifier.id}")
                tray.close()
                load.reload()
            }
        else
            Column(
                Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
                Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    notifier?.name ?: stringResource(R.string.notify_new),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Group {
                    NotifierFields(notifier == null, name, { name = it }, url, { url = it })
                    if (notifier != null)
                        SwitchRow(stringResource(R.string.hook_enabled), enabled) { enabled = it }
                }
                Hint(stringResource(R.string.notify_url_text))
                Events.forEach { group ->
                    EventSwitches(group, options) { key, on -> options = options.with(key to on) }
                }
                PillButton(
                    if (notifier == null) stringResource(R.string.action_create)
                    else stringResource(R.string.action_save),
                    Modifier.fillMaxWidth(),
                    enabled = name.isNotBlank() && (notifier != null || "://" in url),
                    loading = busy,
                    onClick = ::save,
                )
                if (notifier != null) NotifierActions(notifier.id) { deleting = true }
            }
    }
}

/** Name and address. Mealie never shows a stored address again. */
@Composable
private fun NotifierFields(
    isNew: Boolean,
    name: String,
    onName: (String) -> Unit,
    url: String,
    onUrl: (String) -> Unit,
) {
    TextRow(
        stringResource(R.string.word_name),
        name,
        onName,
        hint = stringResource(R.string.notify_name_hint),
        divider = true,
        keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
    )
    TextRow(
        stringResource(R.string.hook_address),
        url,
        onUrl,
        hint =
            if (isNew) stringResource(R.string.notify_url_hint)
            else stringResource(R.string.notify_url_stored),
        divider = !isNew,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
    )
}

@Composable
private fun EventSwitches(
    group: EventGroup,
    options: JsonObject,
    onChange: (String, Boolean) -> Unit,
) {
    Label(stringResource(group.title))
    Group {
        group.events.forEachIndexed { i, (key, text) ->
            SwitchRow(
                stringResource(text),
                options.flag(key),
                divider = i < group.events.lastIndex,
            ) {
                onChange(key, it)
            }
        }
    }
}

@Composable
private fun NotifierActions(id: String, delete: () -> Unit) {
    val app = LocalApp.current
    Column {
        MenuRow(Ic.Send, stringResource(R.string.hook_try)) {
            app.scope.launch {
                attempt { app.api.call("POST", "$PATH/$id/test") }
                    .onSuccess { app.store.say(R.string.hook_try_sent) }
                    .onFailure(app.store::fail)
            }
        }
        MenuRow(
            Ic.Trash,
            stringResource(R.string.action_delete),
            MaterialTheme.colorScheme.error,
            onClick = delete,
        )
    }
}
