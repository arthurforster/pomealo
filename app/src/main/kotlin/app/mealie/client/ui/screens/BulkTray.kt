package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.Sort
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.json
import app.mealie.client.data.listed
import app.mealie.client.data.plural
import app.mealie.client.data.supports
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.theme.Ic

private enum class BulkPage {
    Main,
    Sort,
    Settings,
}

/** What can be done with many [recipes], given as slug and name, at once. */
@Composable
internal fun BulkTray(recipes: Map<String, String>, done: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val slugs = recipes.keys.toList()
    var page by remember { mutableStateOf(BulkPage.Main) }
    var busy by remember { mutableStateOf(false) }
    val toMain = { page = BulkPage.Main }
    fun run(message: Txt, work: suspend () -> Unit) =
        app.scope.launchBusy({ busy = it }) {
            attempt { work() }
                .onSuccess {
                    tray.close()
                    done()
                    slugs.forEach(app.store::forget)
                    app.store.touchRecipes()
                    app.store.say(message)
                }
                .onFailure(app.store::fail)
        }
    TrayPages(page, { if (it == BulkPage.Main) 0 else 1 }) { current ->
        Column(
            Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(if (current == BulkPage.Main) 0.dp else 12.dp),
        ) {
            when (current) {
                BulkPage.Main -> BulkMenu(recipes, busy, { busy = it }, { page = it }, done)
                BulkPage.Sort -> BulkSort(slugs, busy, toMain, ::run)
                BulkPage.Settings -> BulkSettings(slugs, busy, toMain, ::run)
            }
        }
    }
}

@Composable
private fun BulkMenu(
    recipes: Map<String, String>,
    busy: Boolean,
    onBusy: (Boolean) -> Unit,
    open: (BulkPage) -> Unit,
    done: () -> Unit,
) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val slugs = recipes.keys.toList()
    fun export() {
        if (busy) return
        val body = json("recipes" to slugs, "exportType" to "json")
        app.scope.launchBusy(onBusy) {
            attempt { app.api.callLong("POST", "recipes/bulk-actions/export", body) }
                .onSuccess {
                    tray.close()
                    done()
                    nav.go(Route.Panel(Route.Sub.Exports))
                }
                .onFailure(app.store::fail)
        }
    }
    TrayTitle(pluralStringResource(R.plurals.recipes_count, slugs.size, slugs.size))
    MenuRow(Ic.Tags, stringResource(R.string.bulk_sort), chevron = true) { open(BulkPage.Sort) }
    MenuRow(Ic.SlidersHorizontal, stringResource(R.string.bulk_settings), chevron = true) {
        open(BulkPage.Settings)
    }
    if (app.session.server supports Feature.BulkExport)
        MenuRow(
            Ic.FileArchive,
            stringResource(R.string.bulk_export),
            sub = stringResource(R.string.bulk_export_sub),
            onClick = ::export,
        )
    MenuRow(Ic.Trash, stringResource(R.string.action_delete), MaterialTheme.colorScheme.error) {
        val names = recipes.values.listed(6, R.plurals.recipe_list_and_more)
        tray.confirm(
            null,
            plural(R.plurals.bulk_delete_title, slugs.size),
            txt(R.string.bulk_delete_text, names),
            txt(R.string.action_delete),
        ) {
            app.api.callLong("POST", "recipes/bulk-actions/delete", json("recipes" to slugs))
            done()
            slugs.forEach(app.store::forget)
            app.store.touchRecipes()
        }
    }
}

/** Adds categories and tags. */
@Composable
private fun BulkSort(
    slugs: List<String>,
    busy: Boolean,
    back: () -> Unit,
    run: (Txt, suspend () -> Unit) -> Unit,
) {
    val app = LocalApp.current
    val sorting = remember { Sorting() }
    BackTitle(stringResource(R.string.bulk_sort_title), back)
    SortingChips(sorting)
    Hint(stringResource(R.string.bulk_sort_text))
    PillButton(
        pluralStringResource(R.plurals.bulk_apply, slugs.size, slugs.size),
        Modifier.fillMaxWidth(),
        enabled = sorting.categories.isNotEmpty() || sorting.tags.isNotEmpty(),
        loading = busy,
    ) {
        run(plural(R.plurals.bulk_sorted, slugs.size)) {
            if (sorting.categories.isNotEmpty())
                app.api.callLong(
                    "POST",
                    "recipes/bulk-actions/categorize",
                    json("recipes" to slugs, "categories" to sorting.categories.toList()),
                )
            if (sorting.tags.isNotEmpty())
                app.api.callLong(
                    "POST",
                    "recipes/bulk-actions/tag",
                    json("recipes" to slugs, "tags" to sorting.tags.toList()),
                )
        }
    }
}

private val RecipeSettings =
    listOf("public", "showNutrition", "showAssets", "landscapeView", "disableComments")

/** Gives all recipes the same settings. */
@Composable
private fun BulkSettings(
    slugs: List<String>,
    busy: Boolean,
    back: () -> Unit,
    run: (Txt, suspend () -> Unit) -> Unit,
) {
    val app = LocalApp.current
    val settings = remember { mutableStateMapOf<String, Boolean>() }
    BackTitle(stringResource(R.string.bulk_settings), back)
    Hint(stringResource(R.string.bulk_settings_text))
    Group { RecipeSwitches(settings, false) { key, on -> settings[key] = on } }
    PillButton(
        pluralStringResource(R.plurals.bulk_apply, slugs.size, slugs.size),
        Modifier.fillMaxWidth(),
        loading = busy,
    ) {
        // Mealie overwrites all of them, so those left alone have to be sent as off.
        val all = RecipeSettings.associateWith { settings[it] == true }
        run(txt(R.string.bulk_settings_done)) {
            app.api.callLong(
                "POST",
                "recipes/bulk-actions/settings",
                json("recipes" to slugs, "settings" to all),
            )
        }
    }
}
