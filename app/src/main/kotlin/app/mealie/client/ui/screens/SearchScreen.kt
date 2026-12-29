package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import app.mealie.client.data.Organizer
import app.mealie.client.data.Quantities
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.Sort
import app.mealie.client.data.Store
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.DishCard
import app.mealie.client.ui.components.DishRow
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Entrance
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.enter
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.written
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
    val c = MaterialTheme.colorScheme
    val vm = viewModel { SearchVm(app.store) }
    val focus = remember { FocusRequester() }
    val fm = LocalFocusManager.current
    val list = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        if (vm.text.isEmpty()) {
            focus.requestFocus()
            keyboard?.show()
        }
    }
    LaunchedEffect(list) {
        snapshotFlow { list.isScrollInProgress }.collect { if (it) fm.clearFocus() }
    }
    LaunchedEffect(list) {
        snapshotFlow {
                (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) to
                    list.layoutInfo.totalItemsCount
            }
            .collect { (l, n) -> if (n > 5 && l > n - 6) vm.pager.more() }
    }
    Pinned(
        stringResource(R.string.search_title),
        list,
        onBack = { nav.back() },
        bar = {
            Field(
                vm.text,
                { vm.text = it },
                stringResource(R.string.search_hint),
                Modifier.weight(1f)
                    .sharedContainer("search", 24.dp)
                    .glass(CircleShape)
                    .focusRequester(focus),
                icon = Ic.Search,
                container = androidx.compose.ui.graphics.Color.Transparent,
                shape = CircleShape,
                keyboard = KeyboardOptions(imeAction = ImeAction.Search),
                trailing =
                    if (vm.text.isEmpty()) null
                    else {
                        {
                            Icon(
                                Ic.X,
                                stringResource(R.string.action_clear_input),
                                Modifier.then(pressIcon { vm.text = "" }),
                                c.onSurfaceVariant,
                            )
                        }
                    },
            )
        },
    ) { top ->
        LazyColumn(
            Modifier.fillMaxSize(),
            list,
            PaddingValues(start = 16.dp, end = 16.dp, top = top + 4.dp, bottom = 60.dp),
        ) {
            item("count") {
                // Beschreibt immer die Liste darunter, nicht die laufende Suche. Sonst springt der
                // Text bei jedem Buchstaben.
                val p = vm.pager
                MorphText(
                    if (p.error != null && p.items.isNotEmpty())
                        stringResource(R.string.state_offline)
                    else if (p.shown?.search.isNullOrBlank()) stringResource(R.string.search_latest)
                    else pluralStringResource(R.plurals.search_hits, p.total, p.total),
                    Modifier.padding(start = 16.dp, bottom = 8.dp),
                    MaterialTheme.typography.bodyMedium,
                    c.onSurfaceVariant,
                )
            }
            if (vm.pager.items.isEmpty() && (vm.pager.shown != null || vm.pager.error != null))
                item("none") {
                    val e = vm.pager.error
                    if (e != null)
                        Empty(
                            Ic.CloudOff,
                            stringResource(R.string.state_offline),
                            e.readable().text(),
                        )
                    else
                        Empty(
                            Ic.Search,
                            stringResource(R.string.search_none),
                            stringResource(R.string.search_none_text),
                        )
                }
            itemsIndexed(vm.pager.items, key = { _, r -> r.id }) { i, r ->
                DishRow(
                    r,
                    Modifier.animateItem(
                            fadeInSpec = Springs.fade(),
                            placementSpec = Springs.offset,
                            fadeOutSpec = Springs.fade(),
                        )
                        .enter(vm.entrance, r.id, i, 24.dp),
                    "search",
                    groupShape(i == 0, i == vm.pager.items.lastIndex),
                    i < vm.pager.items.lastIndex,
                )
            }
        }
    }
}

@Composable
fun pressIcon(onClick: () -> Unit): Modifier = Modifier.pressable(scale = 0.85f, onClick = onClick)

class BookVm(store: Store, slug: String) : ViewModel() {
    val pager =
        RecipePager(store, viewModelScope).also {
            it.load(RecipeQuery(cookbook = slug, sort = Sort.Name))
        }
    val entrance = Entrance()
}

@Composable
fun BookScreen(book: Route.Book) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val c = MaterialTheme.colorScheme
    val vm = viewModel(key = book.slug) { BookVm(app.store, book.slug) }
    val grid = rememberLazyStaggeredGridState()
    Pinned(book.name, grid, onBack = { nav.back() }) { top ->
        LazyVerticalStaggeredGrid(
            StaggeredGridCells.Adaptive(160.dp),
            Modifier.fillMaxSize(),
            grid,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 60.dp),
            verticalItemSpacing = 16.dp,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (book.description.isNotBlank())
                item("h", span = StaggeredGridItemSpan.FullLine) {
                    Text(
                        book.description,
                        Modifier.padding(start = 4.dp),
                        c.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium.written,
                    )
                }
            if (vm.pager.items.isEmpty() && !vm.pager.loading)
                item("e", span = StaggeredGridItemSpan.FullLine) {
                    Empty(
                        Ic.BookOpen,
                        stringResource(R.string.book_empty),
                        vm.pager.error?.readable()?.text()
                            ?: stringResource(R.string.book_empty_text),
                    )
                }
            itemsIndexed(vm.pager.items, { _, r -> r.id }) { i, r ->
                if (i == vm.pager.items.lastIndex) LaunchedEffect(r.id) { vm.pager.more() }
                DishCard(r, "book", Modifier.enter(vm.entrance, r.id, i), ratio(i))
            }
        }
    }
}

@Composable
fun TrayTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(bottom = 14.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        // Kurze Titel verwandeln sich, lange (etwa ein Rezeptname) brechen lieber um.
        if (text.length <= 26)
            MorphText(
                text,
                Modifier.weight(1f, false),
                style = MaterialTheme.typography.headlineMedium,
            )
        else Text(text, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
        trailing()
    }
}

@Composable
fun FilterTray(start: RecipeQuery, store: Store, apply: (RecipeQuery) -> Unit) {
    val tray = LocalTray.current
    var q by remember { mutableStateOf(start) }
    var cats by remember { mutableStateOf<List<Organizer>>(emptyList()) }
    var tags by remember { mutableStateOf<List<Organizer>>(emptyList()) }
    val count by
        produceState<Int?>(null, q) {
            kotlinx.coroutines.delay(180)
            value = runCatching { store.api.recipes(q, 1, 1).total }.getOrNull()
        }
    LaunchedEffect(Unit) {
        launch { runCatching { store.api.categories() }.onSuccess { cats = it } }
        launch {
            runCatching { store.api.tags() }
                .onSuccess { l -> tags = l.sortedByDescending { it.recipeCount }.take(40) }
        }
    }
    Column(Modifier.padding(24.dp)) {
        TrayTitle(stringResource(R.string.filter_title)) {
            if (q.activeFilters > 0)
                Text(
                    stringResource(R.string.filter_reset),
                    pressIcon { q = RecipeQuery(sort = q.sort) },
                    MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
        }
        Column(
            Modifier.weight(1f, false).heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(10.dp),
        ) {
            Label(stringResource(R.string.filter_sort))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Sort.entries.forEach { s ->
                    Chip(stringResource(s.label), q.sort == s) {
                        q = q.copy(sort = s, seed = System.nanoTime().toString())
                    }
                }
            }
            Label(stringResource(R.string.filter_time))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(15, 30, 45, 60).forEach { m ->
                    Chip(stringResource(R.string.filter_up_to_minutes, m), q.maxMinutes == m) {
                        q = q.copy(maxMinutes = if (q.maxMinutes == m) null else m)
                    }
                }
            }
            Label(stringResource(R.string.filter_rating))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 4, 5).forEach { r ->
                    Chip(
                        if (r == 5) Quantities.number(5.0, 0)
                        else stringResource(R.string.filter_stars_from, r),
                        q.minRating == r,
                        icon = Ic.Star,
                    ) {
                        q = q.copy(minRating = if (q.minRating == r) null else r)
                    }
                }
            }
            if (cats.isNotEmpty()) {
                Label(stringResource(R.string.filter_category))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    cats.forEach { o ->
                        Chip(o.name, o.slug in q.categories) {
                            q =
                                q.copy(
                                    categories =
                                        if (o.slug in q.categories) q.categories - o.slug
                                        else q.categories + o.slug
                                )
                        }
                    }
                }
            }
            if (tags.isNotEmpty()) {
                Label(stringResource(R.string.filter_tags))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tags.forEach { o ->
                        Chip(o.name, o.slug in q.tags) {
                            q =
                                q.copy(
                                    tags =
                                        if (o.slug in q.tags) q.tags - o.slug else q.tags + o.slug
                                )
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp)) {
            PillButton(
                count?.let { pluralStringResource(R.plurals.filter_show, it, it) }
                    ?: stringResource(R.string.filter_show_plain),
                Modifier.weight(1f),
            ) {
                apply(q)
                tray.close()
            }
        }
    }
}

@Composable
fun Label(text: String) =
    Text(
        text,
        Modifier.padding(top = 8.dp),
        MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall,
    )
