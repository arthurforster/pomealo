package app.mealie.client.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.Recipe
import app.mealie.client.data.attempt
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.str
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.Load
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import java.time.Instant
import kotlinx.serialization.json.JsonObject

@Composable
fun ActionsScreen() {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val load = rememberLoad("actions") { all("households/recipe-actions") }
    val plus = remember { Anchor() }
    LoadPage(
        stringResource(R.string.actions_title),
        load,
        actions = {
            RoundButton(Ic.Plus, stringResource(R.string.actions_new), Modifier.anchor(plus)) {
                tray.open(plus.rect) { ActionTray(null, load) }
            }
        },
    ) { actions ->
        if (actions.isEmpty())
            item("e") {
                Empty(
                    Ic.Zap,
                    stringResource(R.string.actions_empty),
                    stringResource(R.string.actions_empty_text),
                )
            }
        itemsIndexed(actions, key = { _, action -> action.id }) { i, action ->
            val anchor = remember { Anchor() }
            GroupLine(
                i == 0,
                i == actions.lastIndex,
                Modifier.anchor(anchor),
                { tray.open(anchor.rect) { ActionTray(action, load) } },
            ) {
                Icon(
                    if (action.str("actionType") == "post") Ic.Send else Ic.ExternalLink,
                    null,
                    Modifier.size(20.dp),
                    c.onSurfaceVariant,
                )
                Lines(action.str("title"), action.str("url"), maxSub = 1)
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

/** Creates an action or edits [action]. */
@Composable
private fun ActionTray(action: JsonObject?, load: Load<List<JsonObject>>) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var title by remember { mutableStateOf(action?.str("title").orEmpty()) }
    var url by remember { mutableStateOf(action?.str("url").orEmpty()) }
    var type by remember { mutableStateOf(action?.str("actionType") ?: "link") }
    var deleting by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    fun changed() {
        load.reload()
        app.store.refreshActions()
    }
    fun save() {
        val body = json("actionType" to type, "title" to title.trim(), "url" to url.trim())
        app.scope.launchBusy({ busy = it }) {
            attempt {
                    if (action == null) app.api.call("POST", "households/recipe-actions", body)
                    else
                        app.api.call(
                            "PUT",
                            "households/recipe-actions/${action.id}",
                            JsonObject(action + body),
                        )
                }
                .onSuccess {
                    changed()
                    tray.close()
                }
                .onFailure(app.store::fail)
        }
    }
    TrayPages(deleting, { if (it) 1 else 0 }) { atConfirm ->
        if (atConfirm && action != null)
            Confirm(
                stringResource(R.string.actions_delete_title, action.str("title")),
                stringResource(R.string.actions_delete_text),
                stringResource(R.string.action_delete),
                back = { deleting = false },
            ) {
                app.api.call("DELETE", "households/recipe-actions/${action.id}")
                tray.close()
                changed()
            }
        else
            Column(
                Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
                Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    action?.str("title") ?: stringResource(R.string.actions_new),
                    style = MaterialTheme.typography.headlineMedium,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(stringResource(R.string.actions_type_link), type == "link") {
                        type = "link"
                    }
                    Chip(stringResource(R.string.actions_type_post), type == "post") {
                        type = "post"
                    }
                }
                ActionFields(title, { title = it }, url, { url = it })
                if (type == "link") Placeholders { url += it }
                else Hint(stringResource(R.string.actions_post_text))
                PillButton(
                    if (action == null) stringResource(R.string.action_create)
                    else stringResource(R.string.action_save),
                    Modifier.fillMaxWidth(),
                    enabled = title.isNotBlank() && url.isNotBlank(),
                    loading = busy,
                    onClick = ::save,
                )
                if (action != null)
                    MenuRow(
                        Ic.Trash,
                        stringResource(R.string.action_delete),
                        MaterialTheme.colorScheme.error,
                    ) {
                        deleting = true
                    }
            }
    }
}

@Composable
private fun ActionFields(
    title: String,
    onTitle: (String) -> Unit,
    url: String,
    onUrl: (String) -> Unit,
) = Group {
    TextRow(
        stringResource(R.string.actions_name),
        title,
        onTitle,
        hint = stringResource(R.string.actions_name_hint),
        divider = true,
        keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
    )
    TextRow(
        stringResource(R.string.hook_address),
        url,
        onUrl,
        hint = "https://",
        singleLine = false,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
    )
}

/** What a link may hold in place of a fact about the recipe, see [filled]. */
private val Fields =
    listOf(
        "url" to R.string.field_url,
        "id" to R.string.field_id,
        "slug" to R.string.field_slug,
        "servings" to R.string.field_servings,
        "yieldQuantity" to R.string.field_yield,
        "yieldText" to R.string.field_yield_text,
    )

@Composable
private fun Placeholders(insert: (String) -> Unit) {
    Hint(stringResource(R.string.actions_fields))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Fields.forEach { (key, name) ->
            Chip(stringResource(name), false, icon = Ic.Plus) { insert("\${$key}") }
        }
    }
}

private val ShareField = Regex("""\$\{share-link-expires-seconds-(\d+)\}""")

/** Runs an action for a recipe, the way Mealie does it in the browser. */
internal suspend fun MealieApp.runAction(
    context: Context,
    action: JsonObject,
    recipe: Recipe,
    scale: Double,
) {
    if (action.str("actionType") == "post") {
        api.call(
            "POST",
            "households/recipe-actions/${action.id}/trigger/${recipe.slug}",
            json("recipe_scale" to scale),
        )
        store.say(R.string.actions_sent, action.str("title"))
        return
    }
    val home = session.baseUrl.orEmpty().trimEnd('/') + "/g/${store.user.value?.groupSlug}"
    val shared = withShareLinks(action.str("url"), recipe, home)
    val url = filled(shared, recipe, "$home/r/${recipe.slug}", scale)
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
        .onFailure { store.say(R.string.actions_no_app) }
}

/** Creates a share link for every lifetime that [url] asks for and puts it in. */
private suspend fun MealieApp.withShareLinks(url: String, recipe: Recipe, home: String): String {
    val lifetimes = ShareField.findAll(url).associate { it.value to it.groupValues[1].toLong() }
    return lifetimes.entries.fold(url) { text, (field, seconds) ->
        val body =
            json(
                "recipeId" to recipe.id,
                "expiresAt" to Instant.now().plusSeconds(seconds).toString(),
            )
        val share = api.call("POST", "shared/recipes", body) as JsonObject
        text.replace(field, "$home/shared/r/${share.id}")
    }
}

/** Puts the facts about a recipe into an action's link, the way Mealie does it in the browser. */
internal fun filled(url: String, recipe: Recipe, link: String, scale: Double): String {
    fun scaled(amount: Double): String {
        val result = (if (amount > 0) amount else 1.0) * scale
        return if (result % 1.0 == 0.0) result.toLong().toString() else result.toString()
    }
    return url.replace("\${url}", link)
        .replace("\${id}", recipe.id)
        .replace("\${slug}", recipe.slug)
        .replace("\${servings}", scaled(recipe.recipeServings))
        .replace("\${yieldQuantity}", scaled(recipe.recipeYieldQuantity))
        .replace("\${yieldText}", recipe.recipeYield.orEmpty())
}
