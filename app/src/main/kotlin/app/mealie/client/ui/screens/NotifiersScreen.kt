package app.mealie.client.ui.screens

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

private val Events =
    listOf(
        R.string.event_recipes to
            listOf(
                "recipeCreated" to R.string.event_recipe_created,
                "recipeUpdated" to R.string.event_recipe_updated,
                "recipeDeleted" to R.string.event_recipe_deleted,
            ),
        R.string.event_plan to
            listOf(
                "mealplanEntryCreated" to R.string.event_plan_created,
                "mealplanEntryUpdated" to R.string.event_plan_updated,
                "mealplanEntryDeleted" to R.string.event_plan_deleted,
            ),
        R.string.event_shopping to
            listOf(
                "shoppingListCreated" to R.string.event_list_created,
                "shoppingListUpdated" to R.string.event_list_updated,
                "shoppingListDeleted" to R.string.event_list_deleted,
            ),
        R.string.event_people to listOf("userSignup" to R.string.event_user_signup),
        R.string.event_cookbooks to
            listOf(
                "cookbookCreated" to R.string.event_cookbook_created,
                "cookbookUpdated" to R.string.event_cookbook_updated,
                "cookbookDeleted" to R.string.event_cookbook_deleted,
            ),
        R.string.event_tags to
            listOf(
                "tagCreated" to R.string.event_tag_created,
                "tagUpdated" to R.string.event_tag_updated,
                "tagDeleted" to R.string.event_tag_deleted,
            ),
        R.string.event_categories to
            listOf(
                "categoryCreated" to R.string.event_category_created,
                "categoryUpdated" to R.string.event_category_updated,
                "categoryDeleted" to R.string.event_category_deleted,
            ),
        R.string.event_labels to
            listOf(
                "labelCreated" to R.string.event_label_created,
                "labelUpdated" to R.string.event_label_updated,
                "labelDeleted" to R.string.event_label_deleted,
            ),
    )

@Composable
fun NotifiersScreen() {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("notifiers") { all("households/events/notifications") }
    val plus = remember { Anchor() }
    LoadPage(
        stringResource(R.string.notify_title),
        load,
        actions = {
            RoundButton(Ic.Plus, stringResource(R.string.notify_new), Modifier.anchor(plus)) {
                tray.open(plus.rect) { NotifierTray(null, load) }
            }
        },
    ) { l ->
        if (l.isEmpty())
            item("e") {
                Empty(
                    Ic.Bell,
                    stringResource(R.string.notify_empty),
                    stringResource(R.string.notify_empty_text),
                )
            }
        itemsIndexed(l, key = { _, x -> x.id }) { i, x ->
            val a = remember { Anchor() }
            GroupLine(
                i == 0,
                i == l.lastIndex,
                Modifier.anchor(a),
                { tray.open(a.rect) { NotifierTray(x, load) } },
            ) {
                Dot(if (x.flag("enabled")) c.secondary else c.outline)
                val n = Events.sumOf { (_, e) ->
                    e.count { x.obj("options")?.flag(it.first) == true }
                }
                Lines(
                    x.name,
                    if (!x.flag("enabled")) stringResource(R.string.hook_paused)
                    else if (n == 0) stringResource(R.string.notify_none)
                    else pluralStringResource(R.plurals.notify_events, n, n),
                )
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

@Composable
private fun NotifierTray(x: JsonObject?, load: Load<List<JsonObject>>) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(x?.name.orEmpty()) }
    var url by remember { mutableStateOf("") }
    var on by remember { mutableStateOf(x?.flag("enabled") ?: true) }
    var opts by remember { mutableStateOf(x?.obj("options") ?: json()) }
    var sure by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val path = "households/events/notifications"
    fun save() {
        busy = true
        app.scope.launch {
            runCatching {
                val o =
                    x
                        ?: app.api.call(
                            "POST",
                            path,
                            json("name" to name.trim(), "appriseUrl" to url.trim()),
                        ) as JsonObject
                // Die Adresse bleibt geheim: Ohne neue Eingabe behält Mealie die alte.
                app.api.call(
                    "PUT",
                    "$path/${o.id}",
                    o.with(
                        "name" to name.trim(),
                        "appriseUrl" to url.trim().ifEmpty { null },
                        "enabled" to on,
                        "options" to (o.obj("options") ?: json()).let { b -> JsonObject(b + opts) },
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
            busy = false
        }
    }
    TrayPages(sure, { if (it) 1 else 0 }) { s ->
        if (s && x != null)
            Confirm(
                stringResource(R.string.notify_delete_title, x.name),
                stringResource(R.string.notify_delete_text),
                stringResource(R.string.action_delete),
                back = { sure = false },
            ) {
                app.api.call("DELETE", "$path/${x.id}")
                tray.close()
                load.reload()
            }
        else
            Column(
                Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
                Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    if (x == null) stringResource(R.string.notify_new) else x.name,
                    style = MaterialTheme.typography.headlineMedium,
                )
                Group {
                    TextRow(
                        stringResource(R.string.word_name),
                        name,
                        { name = it },
                        hint = stringResource(R.string.notify_name_hint),
                        divider = true,
                        keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
                    )
                    TextRow(
                        stringResource(R.string.hook_address),
                        url,
                        { url = it },
                        hint =
                            if (x == null) stringResource(R.string.notify_url_hint)
                            else stringResource(R.string.notify_url_stored),
                        divider = x != null,
                        keyboard =
                            KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                autoCorrectEnabled = false,
                            ),
                    )
                    if (x != null) SwitchRow(stringResource(R.string.hook_enabled), on) { on = it }
                }
                Hint(stringResource(R.string.notify_url_text))
                Events.forEach { (title, l) ->
                    Label(stringResource(title))
                    Group {
                        l.forEachIndexed { i, (k, t) ->
                            SwitchRow(stringResource(t), opts.flag(k), divider = i < l.lastIndex) {
                                opts = opts.with(k to it)
                            }
                        }
                    }
                }
                PillButton(
                    if (x == null) stringResource(R.string.action_create)
                    else stringResource(R.string.action_save),
                    Modifier.fillMaxWidth(),
                    enabled = name.isNotBlank() && (x != null || "://" in url),
                    loading = busy,
                ) {
                    save()
                }
                if (x != null)
                    Column {
                        MenuRow(Ic.Send, stringResource(R.string.hook_try)) {
                            app.scope.launch {
                                runCatching { app.api.call("POST", "$path/${x.id}/test") }
                                    .onSuccess { app.store.say(R.string.hook_try_sent) }
                                    .onFailure(app.store::fail)
                            }
                        }
                        MenuRow(Ic.Trash, stringResource(R.string.action_delete), c.error) {
                            sure = true
                        }
                    }
            }
    }
}
