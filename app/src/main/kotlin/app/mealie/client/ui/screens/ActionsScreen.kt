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
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

@Composable
fun ActionsScreen() {
    val app = LocalApp.current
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
    ) { l ->
        if (l.isEmpty())
            item("e") {
                Empty(
                    Ic.Zap,
                    stringResource(R.string.actions_empty),
                    stringResource(R.string.actions_empty_text),
                )
            }
        itemsIndexed(l, key = { _, x -> x.id }) { i, x ->
            val a = remember { Anchor() }
            GroupLine(
                i == 0,
                i == l.lastIndex,
                Modifier.anchor(a),
                { tray.open(a.rect) { ActionTray(x, load) } },
            ) {
                Icon(
                    if (x.str("actionType") == "post") Ic.Send else Ic.ExternalLink,
                    null,
                    Modifier.size(20.dp),
                    c.onSurfaceVariant,
                )
                Lines(x.str("title"), x.str("url"), maxSub = 1)
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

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
private fun ActionTray(x: JsonObject?, load: Load<List<JsonObject>>) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var title by remember { mutableStateOf(x?.str("title").orEmpty()) }
    var url by remember { mutableStateOf(x?.str("url").orEmpty()) }
    var type by remember { mutableStateOf(x?.str("actionType") ?: "link") }
    var sure by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    fun changed() {
        load.reload()
        app.store.refreshActions()
    }
    fun save() {
        busy = true
        val body = json("actionType" to type, "title" to title.trim(), "url" to url.trim())
        app.scope.launch {
            runCatching {
                    if (x == null) app.api.call("POST", "households/recipe-actions", body)
                    else
                        app.api.call(
                            "PUT",
                            "households/recipe-actions/${x.id}",
                            JsonObject(x + body),
                        )
                }
                .onSuccess {
                    changed()
                    tray.close()
                }
                .onFailure(app.store::fail)
            busy = false
        }
    }
    TrayPages(sure, { if (it) 1 else 0 }) { s ->
        if (s && x != null)
            Confirm(
                stringResource(R.string.actions_delete_title, x.str("title")),
                stringResource(R.string.actions_delete_text),
                stringResource(R.string.action_delete),
                back = { sure = false },
            ) {
                app.api.call("DELETE", "households/recipe-actions/${x.id}")
                tray.close()
                changed()
            }
        else
            Column(
                Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
                Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    if (x == null) stringResource(R.string.actions_new) else x.str("title"),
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
                Group {
                    TextRow(
                        stringResource(R.string.actions_name),
                        title,
                        { title = it },
                        hint = stringResource(R.string.actions_name_hint),
                        divider = true,
                        keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
                    )
                    TextRow(
                        stringResource(R.string.hook_address),
                        url,
                        { url = it },
                        hint = "https://",
                        singleLine = false,
                        keyboard =
                            KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                autoCorrectEnabled = false,
                            ),
                    )
                }
                if (type == "link") {
                    Hint(stringResource(R.string.actions_fields))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Fields.forEach { (k, t) ->
                            Chip(stringResource(t), false, icon = Ic.Plus) { url += "\${$k}" }
                        }
                    }
                } else Hint(stringResource(R.string.actions_post_text))
                PillButton(
                    if (x == null) stringResource(R.string.action_create)
                    else stringResource(R.string.action_save),
                    Modifier.fillMaxWidth(),
                    enabled = title.isNotBlank() && url.isNotBlank(),
                    loading = busy,
                ) {
                    save()
                }
                if (x != null)
                    MenuRow(Ic.Trash, stringResource(R.string.action_delete), c.error) {
                        sure = true
                    }
            }
    }
}

private val ShareField = Regex("""\$\{share-link-expires-seconds-(\d+)\}""")

/** Führt eine Aktion für ein Rezept aus, so wie es die Weboberfläche täte. */
internal suspend fun MealieApp.runAction(ctx: Context, a: JsonObject, r: Recipe, scale: Double) {
    if (a.str("actionType") == "post") {
        api.call(
            "POST",
            "households/recipe-actions/${a.id}/trigger/${r.slug}",
            json("recipe_scale" to scale),
        )
        store.say(R.string.actions_sent, a.str("title"))
        return
    }
    val home = session.baseUrl.orEmpty().trimEnd('/') + "/g/${store.user.value?.groupSlug}"
    var url = a.str("url")
    ShareField.findAll(url)
        .map { it.value to it.groupValues[1].toLong() }
        .distinct()
        .toList()
        .forEach { (field, sec) ->
            val s =
                api.call(
                    "POST",
                    "shared/recipes",
                    json(
                        "recipeId" to r.id,
                        "expiresAt" to Instant.now().plusSeconds(sec).toString(),
                    ),
                ) as JsonObject
            url = url.replace(field, "$home/shared/r/${s.id}")
        }
    url = filled(url, r, "$home/r/${r.slug}", scale)
    runCatching {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        .onFailure { store.say(R.string.actions_no_app) }
}

/**
 * Setzt die Angaben des Rezepts in den Link einer Aktion ein, so wie es Mealie im Browser macht.
 */
internal fun filled(url: String, r: Recipe, link: String, scale: Double): String {
    fun n(d: Double) =
        ((if (d > 0) d else 1.0) * scale).let {
            if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
        }
    return url.replace("\${url}", link)
        .replace("\${id}", r.id)
        .replace("\${slug}", r.slug)
        .replace("\${servings}", n(r.recipeServings))
        .replace("\${yieldQuantity}", n(r.recipeYieldQuantity))
        .replace("\${yieldText}", r.recipeYield.orEmpty())
}
