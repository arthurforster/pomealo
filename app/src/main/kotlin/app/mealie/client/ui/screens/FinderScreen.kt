package app.mealie.client.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.Food
import app.mealie.client.data.Store
import app.mealie.client.data.SuggestionItem
import app.mealie.client.data.listed
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.DishRow
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Entrance
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.enter
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalOnCard
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class FinderVm(private val store: Store) : ViewModel() {
    var foods by mutableStateOf<List<Food>>(emptyList())
        private set

    var have by mutableStateOf<List<Food>>(emptyList())
    var search by mutableStateOf("")
    var missing by mutableIntStateOf(5)
    var results by mutableStateOf<List<SuggestionItem>?>(null)
        private set

    val entrance = Entrance()

    init {
        viewModelScope.launch {
            runCatching { store.api.foods() }
                .onSuccess { l ->
                    foods = l
                    // In Mealie als „vorrätig" markierte Zutaten sind schon ausgewählt.
                    val home = store.user.value?.householdSlug
                    have = l.filter { home != null && home in it.householdsWithIngredientFood }
                }
                .onFailure(store::fail)
        }
        viewModelScope.launch {
            snapshotFlow { have.mapNotNull { it.id } to missing }
                .collectLatest { (ids, m) ->
                    results =
                        if (ids.isEmpty()) null
                        else
                            runCatching { store.api.suggestions(ids, m) }
                                .getOrElse {
                                    if (it is kotlinx.coroutines.CancellationException) throw it
                                    store.fail(it)
                                    emptyList()
                                }
                }
        }
    }

    fun toggle(f: Food) {
        have = if (have.any { it.id == f.id }) have.filterNot { it.id == f.id } else have + f
        search = ""
    }
}

@Composable
fun FinderScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val c = MaterialTheme.colorScheme
    val vm = viewModel { FinderVm(app.store) }
    val list = rememberLazyListState()
    Pinned(stringResource(R.string.finder_title), list, onBack = { nav.back() }) { top ->
        LazyColumn(
            Modifier.fillMaxSize(),
            list,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item("head") {
                Column(Modifier.padding(top = 2.dp), Arrangement.spacedBy(14.dp)) {
                    Field(
                        vm.search,
                        { vm.search = it },
                        stringResource(R.string.finder_add),
                        icon = Ic.Salad,
                        container = c.surfaceContainerLowest,
                    )
                    FlowRow(
                        Modifier.fillMaxWidth().animateContentSize(Springs.size),
                        Arrangement.spacedBy(8.dp),
                        Arrangement.spacedBy(8.dp),
                    ) {
                        vm.have.forEach { f ->
                            androidx.compose.runtime.key(f.id) {
                                Chip(f.name, true, icon = Ic.X) { vm.toggle(f) }
                            }
                        }
                        val ids = vm.have.mapTo(HashSet()) { it.id }
                        vm.foods
                            .asSequence()
                            .filter {
                                it.id !in ids &&
                                    (vm.search.isBlank() ||
                                        it.name.contains(vm.search.trim(), true))
                            }
                            .take(if (vm.search.isBlank()) 12 else 16)
                            .forEach { f ->
                                androidx.compose.runtime.key(f.id) {
                                    Chip(f.name, false) { vm.toggle(f) }
                                }
                            }
                    }
                    AnimatedVisibility(vm.have.isNotEmpty()) {
                        FlowRow(
                            Modifier.fillMaxWidth().padding(top = 6.dp),
                            Arrangement.SpaceBetween,
                            Arrangement.spacedBy(8.dp),
                            Alignment.CenterVertically,
                        ) {
                            MorphText(
                                vm.results?.let {
                                    pluralStringResource(R.plurals.finder_results, it.size, it.size)
                                } ?: stringResource(R.string.finder_searching),
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RoundButton(
                                    Ic.Minus,
                                    stringResource(R.string.finder_less),
                                    size = 36.dp,
                                ) {
                                    if (vm.missing > 0) vm.missing--
                                }
                                MorphText(
                                    if (vm.missing == 0)
                                        stringResource(R.string.finder_missing_none)
                                    else
                                        pluralStringResource(
                                            R.plurals.finder_missing,
                                            vm.missing,
                                            vm.missing,
                                        ),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                RoundButton(
                                    Ic.Plus,
                                    stringResource(R.string.finder_more),
                                    size = 36.dp,
                                ) {
                                    if (vm.missing < 15) vm.missing++
                                }
                            }
                        }
                    }
                }
            }
            val res = vm.results
            if (vm.have.isEmpty())
                item("start") {
                    Empty(
                        Ic.Utensils,
                        stringResource(R.string.finder_start),
                        stringResource(R.string.finder_start_text),
                    )
                }
            else if (res != null && res.isEmpty())
                item("none") {
                    Empty(
                        Ic.Search,
                        stringResource(R.string.finder_none),
                        stringResource(R.string.finder_none_text),
                    )
                }
            itemsIndexed(res.orEmpty(), key = { _, s -> s.recipe.id }) { i, s ->
                Column(
                    Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade())
                        .enter(vm.entrance, s.recipe.id, i, 24.dp)
                        .background(c.surfaceContainerLowest, CardShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    CompositionLocalProvider(LocalOnCard provides true) {
                        DishRow(s.recipe, source = "finder")
                    }
                    Box(Modifier.padding(bottom = 8.dp)) {
                        if (s.missingFoods.isEmpty())
                            Text(
                                stringResource(R.string.finder_have_all),
                                color = c.secondary,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        else
                            Text(
                                stringResource(
                                    R.string.finder_lacks,
                                    s.missingFoods
                                        .map { it.name }
                                        .listed(5, R.plurals.finder_lacks_more)
                                        .text(),
                                ),
                                color = c.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                    }
                }
            }
        }
    }
}
