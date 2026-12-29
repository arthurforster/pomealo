package app.mealie.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.RecipeSummary
import app.mealie.client.data.Sort
import app.mealie.client.data.Store
import app.mealie.client.data.attempt
import app.mealie.client.data.id
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.CheckMark
import app.mealie.client.ui.components.DishRow
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.Waiting
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.text
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.groupShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private class ManageVm(store: Store, val where: String) : ViewModel() {
    val pager = RecipePager(store, viewModelScope)

    /** Slug and name of what is selected. This way the selection survives searching and paging. */
    val picked = mutableStateMapOf<String, String>()
    var selecting by mutableStateOf(where.isEmpty())
    var search by mutableStateOf("")

    fun query() = RecipeQuery(search = search, sort = Sort.Name, where = where.ifEmpty { null })

    fun toggle(recipe: RecipeSummary) {
        if (picked.remove(recipe.slug) == null) picked[recipe.slug] = recipe.name
    }

    /** Clears the selection. A list that was opened to look at stops selecting altogether. */
    fun stop() {
        picked.clear()
        if (where.isNotEmpty()) selecting = false
    }

    init {
        viewModelScope.launch { store.recipesChanged.drop(1).collect { pager.refresh(true) } }
    }
}

/** Recipes as a plain list, to look at or to change many of them at once. */
@Composable
fun RecipesScreen(route: Route.Panel) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val vm = viewModel(key = "recipes-${route.id}") { ManageVm(app.store, route.id) }
    val list = rememberLazyListState()
    val pager = vm.pager
    LaunchedEffect(vm.search) {
        if (vm.search.isNotBlank()) delay(250)
        if (pager.shown != vm.query()) pager.load(vm.query())
    }
    val picked = vm.picked
    BackHandler(picked.isNotEmpty() && !tray.isOpen) { vm.stop() }
    val change = remember { Anchor() }
    Pinned(
        route.title.ifEmpty { stringResource(R.string.manage_title) },
        list,
        onBack = { nav.back() },
        actions = { SelectButton(vm) },
        overlay = {
            SelectBar(
                picked.isNotEmpty(),
                pluralStringResource(R.plurals.manage_selected, picked.size, picked.size),
            ) {
                PillButton(
                    stringResource(R.string.manage_change),
                    Modifier.anchor(change),
                    height = 50.dp,
                ) {
                    tray.open(change.rect) {
                        BulkTray(picked.toMap()) { vm.stop() }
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
            item("search") { ListSearch(vm.search) { vm.search = it } }
            if (pager.items.isEmpty())
                item("empty") {
                    val error = pager.error
                    if (error != null)
                        Empty(
                            Ic.CloudOff,
                            stringResource(R.string.state_not_loaded),
                            error.readable().text(),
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
            itemsIndexed(pager.items, key = { _, recipe -> recipe.id }) { i, recipe ->
                val last = i == pager.items.lastIndex
                if (last) LaunchedEffect(recipe.id, pager.items.size) { pager.more() }
                RecipeLine(vm, recipe, first = i == 0, last = last)
            }
        }
    }
}

/** Starts selecting, then selects everything or nothing. */
@Composable
private fun SelectButton(vm: ManageVm) {
    val app = LocalApp.current
    fun selectAll() {
        app.scope.launch {
            attempt { app.api.recipes(vm.query(), 1, -1).items }
                .onSuccess { all -> all.forEach { vm.picked[it.slug] = it.name } }
                .onFailure(app.store::fail)
        }
    }
    if (!vm.selecting)
        RoundButton(Ic.ListChecks, stringResource(R.string.manage_select)) { vm.selecting = true }
    else if (vm.picked.isNotEmpty())
        RoundButton(Ic.X, stringResource(R.string.manage_select_none)) { vm.stop() }
    else RoundButton(Ic.SquareCheck, stringResource(R.string.manage_select_all)) { selectAll() }
}

@Composable
private fun RecipeLine(vm: ManageVm, recipe: RecipeSummary, first: Boolean, last: Boolean) {
    val c = MaterialTheme.colorScheme
    val toggle = { vm.toggle(recipe) }
    DishRow(
        recipe,
        source = "manage",
        shape = groupShape(first, last),
        divider = !last,
        trailing = {
            if (vm.selecting)
                CheckMark(
                    recipe.slug in vm.picked,
                    color = c.primary,
                    tick = c.onPrimary,
                    size = 24.dp,
                )
        },
        onClick = toggle.takeIf { vm.selecting },
    )
}
