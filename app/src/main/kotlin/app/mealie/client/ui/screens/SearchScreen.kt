package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.Store
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.components.DishRow
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Entrance
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.enter
import app.mealie.client.ui.sharedContainer
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.glass
import app.mealie.client.ui.theme.groupShape
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class SearchVm(store: Store) : ViewModel() {
    val pager = RecipePager(store, viewModelScope)
    var text by mutableStateOf("")
    val entrance = Entrance()

    init {
        pager.load(RecipeQuery())
        viewModelScope.launch {
            snapshotFlow { text.trim() }
                .drop(1)
                .debounce(220)
                .distinctUntilChanged()
                .collect { pager.load(RecipeQuery(search = it)) }
        }
    }
}

@Composable
fun SearchScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val vm = viewModel { SearchVm(app.store) }
    val pager = vm.pager
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val list = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        if (vm.text.isEmpty()) {
            focus.requestFocus()
            keyboard?.show()
        }
    }
    // Scrolling through the results puts the keyboard away.
    LaunchedEffect(list) {
        snapshotFlow { list.isScrollInProgress }.collect { if (it) focusManager.clearFocus() }
    }
    LaunchedEffect(list) {
        snapshotFlow {
            (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) to
                list.layoutInfo.totalItemsCount
        }
            .collect { (last, count) -> if (count > 5 && last > count - 6) pager.more() }
    }
    Pinned(
        stringResource(R.string.search_title),
        list,
        onBack = { nav.back() },
        bar = { SearchField(vm.text, { vm.text = it }, Modifier.weight(1f), focus) },
    ) { top ->
        LazyColumn(
            Modifier.fillMaxSize(),
            list,
            PaddingValues(start = 16.dp, end = 16.dp, top = top + 4.dp, bottom = 60.dp),
        ) {
            item("count") { HitCount(pager) }
            if (pager.items.isEmpty() && (pager.shown != null || pager.error != null))
                item("none") { NoHits(pager.error) }
            itemsIndexed(pager.items, key = { _, recipe -> recipe.id }) { i, recipe ->
                DishRow(
                    recipe,
                    Modifier.animateItem(
                            fadeInSpec = Springs.fade(),
                            placementSpec = Springs.offset,
                            fadeOutSpec = Springs.fade(),
                        )
                        .enter(vm.entrance, recipe.id, i, 24.dp),
                    "search",
                    groupShape(i == 0, i == pager.items.lastIndex),
                    i < pager.items.lastIndex,
                )
            }
        }
    }
}

@Composable
private fun SearchField(
    text: String,
    onText: (String) -> Unit,
    modifier: Modifier,
    focus: FocusRequester,
) =
    Field(
        text,
        onText,
        stringResource(R.string.search_hint),
        modifier.sharedContainer("search", 24.dp).glass(CircleShape).focusRequester(focus),
        icon = Ic.Search,
        container = Color.Transparent,
        shape = CircleShape,
        keyboard = KeyboardOptions(imeAction = ImeAction.Search),
        trailing =
            if (text.isEmpty()) null
            else {
                {
                    Icon(
                        Ic.X,
                        stringResource(R.string.action_clear_input),
                        pressIcon { onText("") },
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
    )

/**
 * Always describes the list below ([RecipePager.shown]), not the search under way. Otherwise the
 * text would jump with every letter.
 */
@Composable
private fun HitCount(pager: RecipePager) =
    MorphText(
        when {
            pager.error != null && pager.items.isNotEmpty() ->
                stringResource(R.string.state_offline)
            pager.shown?.search.isNullOrBlank() -> stringResource(R.string.search_latest)
            else -> pluralStringResource(R.plurals.search_hits, pager.total, pager.total)
        },
        Modifier.padding(start = 16.dp, bottom = 8.dp),
        MaterialTheme.typography.bodyMedium,
        MaterialTheme.colorScheme.onSurfaceVariant,
    )

@Composable
private fun NoHits(error: Throwable?) {
    if (error != null)
        Empty(Ic.CloudOff, stringResource(R.string.state_offline), error.readable().text())
    else
        Empty(
            Ic.Search,
            stringResource(R.string.search_none),
            stringResource(R.string.search_none_text),
        )
}
