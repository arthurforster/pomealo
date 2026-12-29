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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import app.mealie.client.data.attempt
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

/** Finds recipes for what is in the kitchen. */
class FinderVm(private val store: Store) : ViewModel() {
    var foods by mutableStateOf<List<Food>>(emptyList())
        private set

    var have by mutableStateOf<List<Food>>(emptyList())
    var search by mutableStateOf("")

    /** How many ingredients a recipe may need beyond the ones at hand. */
    var missing by mutableIntStateOf(5)

    /** Null while there is nothing to search for or the first answer is still on its way. */
    var results by mutableStateOf<List<SuggestionItem>?>(null)
        private set

    val entrance = Entrance()

    init {
        viewModelScope.launch {
            attempt { store.api.foods() }
                .onSuccess { loaded ->
                    foods = loaded
                    // Foods marked as "on hand" in Mealie are picked from the start.
                    val home = store.user.value?.householdSlug
                    have = loaded.filter {
                        home != null && home in it.householdsWithIngredientFood
                    }
                }
                .onFailure(store::fail)
        }
        viewModelScope.launch {
            snapshotFlow { have.mapNotNull { it.id } to missing }
                .collectLatest { (ids, missing) ->
                    results = if (ids.isEmpty()) null else suggestions(ids, missing)
                }
        }
    }

    private suspend fun suggestions(ids: List<String>, missing: Int) = attempt {
        store.api.suggestions(ids, missing)
    }
        .getOrElse {
            store.fail(it)
            emptyList()
        }

    fun toggle(food: Food) {
        have =
            if (have.any { it.id == food.id }) have.filterNot { it.id == food.id } else have + food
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
                    FoodChips(vm)
                    AnimatedVisibility(vm.have.isNotEmpty()) { ResultHeading(vm) }
                }
            }
            val results = vm.results
            if (vm.have.isEmpty())
                item("start") {
                    Empty(
                        Ic.Utensils,
                        stringResource(R.string.finder_start),
                        stringResource(R.string.finder_start_text),
                    )
                }
            else if (results != null && results.isEmpty())
                item("none") {
                    Empty(
                        Ic.Search,
                        stringResource(R.string.finder_none),
                        stringResource(R.string.finder_none_text),
                    )
                }
            itemsIndexed(results.orEmpty(), key = { _, found -> found.recipe.id }) { i, found ->
                Suggestion(
                    found,
                    Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade())
                        .enter(vm.entrance, found.recipe.id, i, 24.dp),
                )
            }
        }
    }
}

/** What is at hand, followed by a few more foods to tap. */
@Composable
private fun FoodChips(vm: FinderVm) =
    FlowRow(
        Modifier.fillMaxWidth().animateContentSize(Springs.size),
        Arrangement.spacedBy(8.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        vm.have.forEach { food ->
            key(food.id) { Chip(food.name, true, icon = Ic.X) { vm.toggle(food) } }
        }
        val ids = vm.have.mapTo(HashSet()) { it.id }
        val term = vm.search.trim()
        vm.foods
            .asSequence()
            .filter { it.id !in ids && (term.isEmpty() || it.name.contains(term, true)) }
            .take(if (term.isEmpty()) 12 else 16)
            .forEach { food -> key(food.id) { Chip(food.name, false) { vm.toggle(food) } } }
    }

/** How many recipes there are, and how much may be missing for them. */
@Composable
private fun ResultHeading(vm: FinderVm) =
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        Arrangement.SpaceBetween,
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        MorphText(
            vm.results?.let { pluralStringResource(R.plurals.finder_results, it.size, it.size) }
                ?: stringResource(R.string.finder_searching),
            style = MaterialTheme.typography.headlineSmall,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(Ic.Minus, stringResource(R.string.finder_less), size = 36.dp) {
                if (vm.missing > 0) vm.missing--
            }
            MorphText(
                if (vm.missing == 0) stringResource(R.string.finder_missing_none)
                else pluralStringResource(R.plurals.finder_missing, vm.missing, vm.missing),
                style = MaterialTheme.typography.titleSmall,
            )
            RoundButton(Ic.Plus, stringResource(R.string.finder_more), size = 36.dp) {
                if (vm.missing < 15) vm.missing++
            }
        }
    }

@Composable
private fun Suggestion(found: SuggestionItem, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier
            .background(c.surfaceContainerLowest, CardShape)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        CompositionLocalProvider(LocalOnCard provides true) {
            DishRow(found.recipe, source = "finder")
        }
        Box(Modifier.padding(bottom = 8.dp)) {
            if (found.missingFoods.isEmpty())
                Text(
                    stringResource(R.string.finder_have_all),
                    color = c.secondary,
                    style = MaterialTheme.typography.titleSmall,
                )
            else {
                val names = found.missingFoods.map { it.name }
                Text(
                    stringResource(
                        R.string.finder_lacks,
                        names.listed(5, R.plurals.finder_lacks_more).text(),
                    ),
                    color = c.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
