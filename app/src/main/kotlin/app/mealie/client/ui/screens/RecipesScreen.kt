package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.Files
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.RecipeSummary
import app.mealie.client.data.Sort
import app.mealie.client.data.Store
import app.mealie.client.data.Txt
import app.mealie.client.data.day
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.listed
import app.mealie.client.data.moment
import app.mealie.client.data.plural
import app.mealie.client.data.readable
import app.mealie.client.data.rememberSaveAs
import app.mealie.client.data.str
import app.mealie.client.data.supports
import app.mealie.client.data.txt
import app.mealie.client.data.written
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.CheckMark
import app.mealie.client.ui.components.DishRow
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.Waiting
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.components.text
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.groupShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private class ManageVm(store: Store, val where: String) : ViewModel() {
    val pager = RecipePager(store, viewModelScope)
    /** Slug und Name; so bleibt die Auswahl beim Suchen und Blättern erhalten. */
    val picked = mutableStateMapOf<String, String>()
    var selecting by mutableStateOf(where.isEmpty())
    var search by mutableStateOf("")

    fun query() = RecipeQuery(search = search, sort = Sort.Name, where = where.ifEmpty { null })

    init {
        viewModelScope.launch { store.recipesChanged.drop(1).collect { pager.refresh(true) } }
    }
}

/** Rezepte als schlichte Liste: ansehen oder mehrere auf einmal ändern. */
@Composable
fun RecipesScreen(route: Route.Panel) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val user by app.store.user.collectAsStateWithLifecycle()
    val vm = viewModel(key = "recipes-${route.id}") { ManageVm(app.store, route.id) }
    val list = rememberLazyListState()
    val pager = vm.pager
    LaunchedEffect(vm.search) {
        if (vm.search.isNotBlank()) delay(250)
        if (pager.shown != vm.query()) pager.load(vm.query())
    }
    val picked = vm.picked
    fun toggle(r: RecipeSummary) {
        if (picked.remove(r.slug) == null) picked[r.slug] = r.name
    }
    fun stop() {
        picked.clear()
        if (route.id.isNotEmpty()) vm.selecting = false
    }
    androidx.activity.compose.BackHandler(picked.isNotEmpty() && !tray.isOpen) { stop() }
    val a = remember { Anchor() }
    Pinned(
        route.title.ifEmpty { stringResource(R.string.manage_title) },
        list,
        onBack = { nav.back() },
        actions = {
            if (!vm.selecting)
                RoundButton(Ic.ListChecks, stringResource(R.string.manage_select)) {
                    vm.selecting = true
                }
            else if (picked.isNotEmpty())
                RoundButton(Ic.X, stringResource(R.string.manage_select_none)) { stop() }
            else
                RoundButton(Ic.SquareCheck, stringResource(R.string.manage_select_all)) {
                    app.scope.launch {
                        runCatching { app.api.recipes(vm.query(), 1, -1).items }
                            .onSuccess { l -> l.forEach { picked[it.slug] = it.name } }
                            .onFailure(app.store::fail)
                    }
                }
        },
        overlay = {
            SelectBar(
                picked.isNotEmpty(),
                pluralStringResource(R.plurals.manage_selected, picked.size, picked.size),
            ) {
                PillButton(
                    stringResource(R.string.manage_change),
                    Modifier.anchor(a),
                    height = 50.dp,
                ) {
                    tray.open(a.rect) {
                        BulkTray(picked.toMap(), user?.canOrganize == true) { stop() }
                    }
                }
            }
        },
    ) { top ->
        LazyColumn(
            Modifier.fillMaxSize().imePadding(),
            list,
            PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 120.dp),
        ) {
            item("search") {
                Field(
                    vm.search,
                    { vm.search = it },
                    stringResource(R.string.action_search),
                    Modifier.padding(bottom = 14.dp),
                    Ic.Search,
                    trailing =
                        if (vm.search.isEmpty()) null
                        else {
                            {
                                Icon(
                                    Ic.X,
                                    stringResource(R.string.action_clear_input),
                                    pressIcon { vm.search = "" }.size(18.dp),
                                    c.onSurfaceVariant,
                                )
                            }
                        },
                )
            }
            if (pager.items.isEmpty())
                item("empty") {
                    if (pager.error != null)
                        Empty(
                            Ic.CloudOff,
                            stringResource(R.string.state_not_loaded),
                            pager.error!!.readable().text(),
                            action = stringResource(R.string.action_retry),
                        ) {
                            pager.load(vm.query())
                        }
                    else if (pager.loading) Waiting(Modifier.padding(top = 60.dp))
                    else
                        Empty(
                            Ic.Search,
                            stringResource(R.string.state_nothing_found),
                            stringResource(R.string.manage_empty_text),
                        )
                }
            itemsIndexed(pager.items, key = { _, r -> r.id }) { i, r ->
                if (i == pager.items.lastIndex)
                    LaunchedEffect(r.id, pager.items.size) { pager.more() }
                DishRow(
                    r,
                    source = "manage",
                    shape = groupShape(i == 0, i == pager.items.lastIndex),
                    divider = i < pager.items.lastIndex,
                    trailing = {
                        if (vm.selecting)
                            CheckMark(
                                r.slug in picked,
                                color = c.primary,
                                tick = c.onPrimary,
                                size = 24.dp,
                            )
                    },
                    onClick =
                        if (vm.selecting) {
                            { toggle(r) }
                        } else null,
                )
            }
        }
    }
}

private enum class Bulk {
    Main,
    Sort,
    Settings,
}

@Composable
private fun BulkTray(recipes: Map<String, String>, organize: Boolean, done: () -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val slugs = recipes.keys.toList()
    val n = slugs.size
    var page by remember { mutableStateOf(Bulk.Main) }
    var busy by remember { mutableStateOf(false) }
    fun run(ok: Txt, work: suspend () -> Unit) {
        busy = true
        app.scope.launch {
            runCatching { work() }
                .onSuccess {
                    tray.close()
                    done()
                    slugs.forEach(app.store::forget)
                    app.store.touchRecipes()
                    app.store.say(ok)
                }
                .onFailure(app.store::fail)
            busy = false
        }
    }
    TrayPages(page, { if (it == Bulk.Main) 0 else 1 }) { p ->
        Column(
            Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(if (p == Bulk.Main) 0.dp else 12.dp),
        ) {
            when (p) {
                Bulk.Main -> {
                    TrayTitle(pluralStringResource(R.plurals.recipes_count, n, n))
                    MenuRow(Ic.Tags, stringResource(R.string.bulk_sort), chevron = true) {
                        page = Bulk.Sort
                    }
                    MenuRow(
                        Ic.SlidersHorizontal,
                        stringResource(R.string.bulk_settings),
                        chevron = true,
                    ) {
                        page = Bulk.Settings
                    }
                    if (app.session.server supports Feature.BulkExport)
                        MenuRow(
                            Ic.FileArchive,
                            stringResource(R.string.bulk_export),
                            sub = stringResource(R.string.bulk_export_sub),
                        ) {
                            if (!busy) {
                                busy = true
                                app.scope.launch {
                                    runCatching {
                                            app.api.callLong(
                                                "POST",
                                                "recipes/bulk-actions/export",
                                                json("recipes" to slugs, "exportType" to "json"),
                                            )
                                        }
                                        .onSuccess {
                                            tray.close()
                                            done()
                                            nav.go(Route.Panel(Route.Sub.Exports))
                                        }
                                        .onFailure(app.store::fail)
                                    busy = false
                                }
                            }
                        }
                    MenuRow(Ic.Trash, stringResource(R.string.action_delete), c.error) {
                        val names = recipes.values.listed(6, R.plurals.recipe_list_and_more)
                        tray.confirm(
                            null,
                            plural(R.plurals.bulk_delete_title, n),
                            txt(R.string.bulk_delete_text, names),
                            txt(R.string.action_delete),
                        ) {
                            app.api.callLong(
                                "POST",
                                "recipes/bulk-actions/delete",
                                json("recipes" to slugs),
                            )
                            done()
                            slugs.forEach(app.store::forget)
                            app.store.touchRecipes()
                        }
                    }
                }
                Bulk.Sort -> {
                    val s = remember { Sorting() }
                    BackTitle(stringResource(R.string.bulk_sort_title)) { page = Bulk.Main }
                    SortingChips(s)
                    Hint(stringResource(R.string.bulk_sort_text))
                    PillButton(
                        pluralStringResource(R.plurals.bulk_apply, n, n),
                        Modifier.fillMaxWidth(),
                        enabled = s.categories.isNotEmpty() || s.tags.isNotEmpty(),
                        loading = busy,
                    ) {
                        run(plural(R.plurals.bulk_sorted, n)) {
                            if (s.categories.isNotEmpty())
                                app.api.callLong(
                                    "POST",
                                    "recipes/bulk-actions/categorize",
                                    json("recipes" to slugs, "categories" to s.categories.toList()),
                                )
                            if (s.tags.isNotEmpty())
                                app.api.callLong(
                                    "POST",
                                    "recipes/bulk-actions/tag",
                                    json("recipes" to slugs, "tags" to s.tags.toList()),
                                )
                        }
                    }
                }
                Bulk.Settings -> {
                    val s = remember { mutableStateMapOf<String, Boolean>() }
                    BackTitle(stringResource(R.string.bulk_settings)) { page = Bulk.Main }
                    Hint(stringResource(R.string.bulk_settings_text))
                    Group { RecipeSwitches(s, false) { k, on -> s[k] = on } }
                    PillButton(
                        pluralStringResource(R.plurals.bulk_apply, n, n),
                        Modifier.fillMaxWidth(),
                        loading = busy,
                    ) {
                        run(txt(R.string.bulk_settings_done)) {
                            app.api.callLong(
                                "POST",
                                "recipes/bulk-actions/settings",
                                json(
                                    "recipes" to slugs,
                                    "settings" to
                                        listOf(
                                                "public",
                                                "showNutrition",
                                                "showAssets",
                                                "landscapeView",
                                                "disableComments",
                                            )
                                            .associateWith { s[it] == true },
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Fertige Zip-Dateien aus „Rezepte verwalten". */
@Composable
fun ExportsScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val load =
        rememberLoad("exports") {
            all("recipes/bulk-actions/export").sortedByDescending { it.str("expires") }
        }
    val a = remember { Anchor() }
    val save = rememberSaveAs("application/zip")
    suspend fun path(id: String) =
        "utils/download?token=" +
            (app.api.one("recipes/bulk-actions/export/$id/download").str("fileToken"))
    LoadPage(
        stringResource(R.string.exports_title),
        load,
        actions = {
            if (!load.value.isNullOrEmpty())
                RoundButton(
                    Ic.Trash,
                    stringResource(R.string.exports_delete_all),
                    Modifier.anchor(a),
                ) {
                    tray.confirm(
                        a.rect,
                        txt(R.string.exports_delete_title),
                        txt(R.string.exports_delete_text),
                        txt(R.string.action_delete),
                    ) {
                        app.api.call("DELETE", "recipes/bulk-actions/export/purge")
                        load.reload()
                    }
                }
        },
    ) { l ->
        if (l.isEmpty())
            item {
                Empty(
                    Ic.FileArchive,
                    stringResource(R.string.exports_empty),
                    stringResource(R.string.exports_empty_text),
                )
            }
        else
            item("h") {
                Hint(stringResource(R.string.exports_text), Modifier.padding(bottom = 14.dp))
            }
        itemsIndexed(l, key = { _, x -> x.id }) { i, x ->
            val name = stringResource(R.string.exports_file, x.str("filename").take(8))
            GroupLine(
                i == 0,
                i == l.lastIndex,
                onClick = { save(name) { app.api.download(path(x.id), it) } },
            ) {
                Icon(
                    Ic.FileArchive,
                    null,
                    Modifier.size(22.dp),
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Lines(
                    stringResource(R.string.exports_row, x.str("size")),
                    moment(x.str("expires"))?.day()?.written()?.let {
                        stringResource(R.string.exports_until, it)
                    },
                )
                Icon(
                    Ic.Share,
                    stringResource(R.string.action_share),
                    pressIcon {
                            app.scope.launch {
                                runCatching { app.api.download(path(x.id), Files.temp(ctx, name)) }
                                    .onSuccess { Files.share(ctx, it) }
                                    .onFailure(app.store::fail)
                            }
                        }
                        .size(20.dp),
                    MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
