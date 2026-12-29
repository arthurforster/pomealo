package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Recipe
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.day
import app.mealie.client.data.id
import app.mealie.client.data.moment
import app.mealie.client.data.readable
import app.mealie.client.data.shareText
import app.mealie.client.data.str
import app.mealie.client.data.written
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.text
import app.mealie.client.ui.theme.Ic
import java.time.Instant
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private enum class DishPage {
    Main,
    Share,
    Export,
    Copy,
    Delete,
}

/** Everything that can be done with a recipe. */
@Composable
internal fun DishMenu(recipe: Recipe, scale: Double = 1.0) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    var page by remember { mutableStateOf(DishPage.Main) }
    fun main() {
        page = DishPage.Main
    }
    TrayPages(page, { if (it == DishPage.Main) 0 else 1 }) { current ->
        when (current) {
            DishPage.Main -> MainPage(recipe, scale) { page = it }
            DishPage.Share -> SharePage(recipe, ::main)
            DishPage.Export -> ExportPage(recipe, ::main)
            DishPage.Copy -> CopyPage(recipe, ::main)
            DishPage.Delete ->
                Confirm(
                    stringResource(R.string.dish_delete_title),
                    stringResource(R.string.dish_delete_text, recipe.name),
                    stringResource(R.string.action_delete),
                    back = ::main,
                ) {
                    app.api.deleteRecipe(recipe.slug)
                    tray.close()
                    nav.home()
                    app.store.forget(recipe.slug)
                    app.store.touchRecipes()
                    app.store.say(R.string.dish_deleted)
                }
        }
    }
}

@Composable
private fun MainPage(recipe: Recipe, scale: Double, onPage: (DishPage) -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val actions by app.store.actions.collectAsStateWithLifecycle()
    Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState())) {
        if (app.store.canEdit(recipe))
            MenuRow(Ic.Pencil, stringResource(R.string.action_edit)) {
                tray.close()
                nav.go(Route.Edit(recipe.slug))
            }
        MenuRow(
            Ic.CircleCheck,
            stringResource(R.string.menu_made),
            sub = stringResource(R.string.menu_made_sub),
        ) {
            tray.open { CookedTray(recipe) }
        }
        MenuRow(Ic.History, stringResource(R.string.menu_timeline)) {
            tray.close()
            nav.go(Route.Panel(Route.Sub.Timeline, recipe.id, recipe.name))
        }
        MenuRow(Ic.Share, stringResource(R.string.menu_share_link), chevron = true) {
            onPage(DishPage.Share)
        }
        MenuRow(Ic.Printer, stringResource(R.string.menu_export), chevron = true) {
            onPage(DishPage.Export)
        }
        MenuRow(Ic.Copy, stringResource(R.string.menu_duplicate), chevron = true) {
            onPage(DishPage.Copy)
        }
        // Actions the household has set up in Mealie: a link to open or a request to send.
        actions.forEach { action ->
            MenuRow(
                if (action.str("actionType") == "post") Ic.Send else Ic.ExternalLink,
                action.str("title"),
            ) {
                tray.close()
                app.scope.launch {
                    attempt { app.runAction(ctx, action, recipe, scale) }.onFailure(app.store::fail)
                }
            }
        }
        if (app.store.canDelete(recipe))
            MenuRow(
                Ic.Trash,
                stringResource(R.string.action_delete),
                MaterialTheme.colorScheme.error,
            ) {
                onPage(DishPage.Delete)
            }
    }
}

@Composable
private fun CopyPage(recipe: Recipe, back: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val suggestion = stringResource(R.string.copy_name, recipe.name)
    var name by remember { mutableStateOf(suggestion) }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        BackTitle(stringResource(R.string.menu_duplicate), back)
        Field(
            name,
            { name = it },
            stringResource(R.string.copy_hint),
            keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
        PillButton(
            stringResource(R.string.copy_create),
            Modifier.fillMaxWidth(),
            enabled = name.isNotBlank(),
            loading = busy,
        ) {
            app.scope.launchBusy({ busy = it }) {
                attempt { app.api.duplicateRecipe(recipe.slug, name.trim()) }
                    .onSuccess {
                        app.store.touchRecipes()
                        app.store.say(R.string.copy_done)
                        tray.close()
                    }
                    .onFailure(app.store::fail)
            }
        }
    }
}

/** Links that show the recipe to people without an account. */
@Composable
private fun SharePage(recipe: Recipe, back: () -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val user by app.store.user.collectAsStateWithLifecycle()
    var links by remember { mutableStateOf<List<JsonObject>?>(null) }
    var error by remember { mutableStateOf<Txt?>(null) }
    var days by remember { mutableStateOf(30L) }
    var busy by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<JsonObject?>(null) }
    // Counts up to load the links again.
    var round by remember { mutableStateOf(0) }
    LaunchedEffect(round) {
        attempt { app.api.all("shared/recipes", "recipe_id" to recipe.id) }
            .onSuccess { all ->
                links = all.sortedBy { it.str("expiresAt") }
                error = null
            }
            .onFailure { error = it.readable() }
    }
    fun send(id: String) {
        val group = user?.groupSlug ?: "home"
        shareText(ctx, "${recipe.name}\n${app.session.baseUrl}/g/$group/shared/r/$id")
    }
    fun create() {
        app.scope.launchBusy({ busy = it }) {
            attempt { app.api.share(recipe.id, days) }
                .onSuccess {
                    send(it)
                    round++
                }
                .onFailure(app.store::fail)
        }
    }

    val doomed = deleting
    if (doomed != null)
        Confirm(
            stringResource(R.string.share_delete_title),
            stringResource(R.string.share_delete_text, recipe.name),
            stringResource(R.string.action_delete),
            back = { deleting = null },
        ) {
            app.api.call("DELETE", "shared/recipes/${doomed.id}")
            links = links?.minus(doomed)
        }
    else
        Column(
            Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(14.dp),
        ) {
            BackTitle(stringResource(R.string.menu_share_link), back)
            Hint(stringResource(R.string.share_text))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Lifetimes.forEach { (length, label) ->
                    Chip(stringResource(label), length == days) { days = length }
                }
            }
            PillButton(
                stringResource(R.string.share_create),
                Modifier.fillMaxWidth(),
                Ic.Share,
                loading = busy,
            ) {
                create()
            }
            error?.let { Hint(it.text(), color = MaterialTheme.colorScheme.error) }
            val active = links.orEmpty()
            if (active.isNotEmpty())
                Column {
                    Label(stringResource(R.string.share_active))
                    active.forEach { link ->
                        key(link.id) {
                            LinkRow(link, { deleting = link }) { send(link.id) }
                        }
                    }
                }
        }
}

/** How many days a new link stays valid. */
private val Lifetimes =
    listOf(
        1L to R.string.share_day,
        7L to R.string.share_week,
        30L to R.string.share_month,
        365L to R.string.share_year,
    )

/** An existing link. Expired ones can only be deleted. */
@Composable
private fun LinkRow(link: JsonObject, onDelete: () -> Unit, onSend: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val end = moment(link.str("expiresAt"))
    val expired = end != null && end < Instant.now()
    MenuRow(
        Ic.Link,
        if (expired) stringResource(R.string.share_expired)
        else stringResource(R.string.share_until, end?.day()?.written().orEmpty()),
        if (expired) c.onSurfaceVariant else c.onSurface,
        stringResource(
            R.string.share_created,
            moment(link.str("createdAt"))?.day()?.written().orEmpty(),
        ),
        trailing = {
            Icon(
                Ic.Trash,
                stringResource(R.string.share_delete),
                pressIcon(onDelete).size(20.dp),
                c.onSurfaceVariant,
            )
        },
    ) {
        if (!expired) onSend()
    }
}
