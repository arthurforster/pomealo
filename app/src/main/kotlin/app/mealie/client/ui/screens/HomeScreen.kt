package app.mealie.client.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.data.Cookbook
import app.mealie.client.data.Organizer
import app.mealie.client.data.PlanEntry
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.Store
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.Tab
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.DishBanner
import app.mealie.client.ui.components.DishCard
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.SectionTitle
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.motion.Entrance
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.enter
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.shimmer
import app.mealie.client.ui.sharedContainer
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.absoluteValue

@Composable
fun HomeScreen(tab: Tab) {
    val holder = rememberSaveableStateHolder()
    AnimatedContent(
        tab, Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), label = "tab",
        transitionSpec = {
            // Richtung folgt der Position in der Leiste
            val d = if (targetState.ordinal > initialState.ordinal) 1 else -1
            (slideInHorizontally(Springs.offset) { d * it / 5 } + fadeIn(Springs.fade())) togetherWith
                (slideOutHorizontally(Springs.offset) { -d * it / 5 } + fadeOut(Springs.fade()))
        },
    ) { t ->
        holder.SaveableStateProvider(t) {
            when (t) {
                Tab.Recipes -> RecipesTab()
                Tab.Plan -> PlanTab()
                Tab.Shopping -> ShoppingTab()
                Tab.More -> MoreTab()
            }
        }
    }
}

class RecipesVm(private val store: Store) : ViewModel() {
    val pager = RecipePager(store, viewModelScope, "recipes")
    var query by mutableStateOf(RecipeQuery()); private set
    var today by mutableStateOf<List<PlanEntry>>(emptyList()); private set
    var books by mutableStateOf<List<Cookbook>>(emptyList()); private set
    var categories by mutableStateOf<List<Organizer>>(emptyList()); private set
    val entrance = Entrance()
    private var job: Job? = null

    init {
        pager.load(query); side()
        viewModelScope.launch { store.recipesChanged.drop(1).collect { pager.refresh(); side() } }
        viewModelScope.launch { store.planChanged.drop(1).collect { side() } }
        viewModelScope.launch { store.favorites.drop(1).collect { f -> if (query.favoritesOf != null) set(query.copy(favoritesOf = f)) } }
    }

    private fun side() {
        job?.cancel()
        job = viewModelScope.launch {
            val d = LocalDate.now().toString()
            launch { runCatching { store.api.plan(d, d) }.onSuccess { l -> today = l.filter { it.recipe != null }.sortedBy { it.entryType.ordinal } } }
            launch { runCatching { store.api.cookbooks() }.onSuccess { books = it } }
            launch { runCatching { store.api.categories() }.onSuccess { l -> categories = l.filter { it.recipeCount > 0 }.sortedByDescending { it.recipeCount } } }
        }
    }

    fun set(q: RecipeQuery) { query = q; pager.load(q) }
    fun refresh() { pager.refresh(); side() }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..10 -> "Guten Morgen"; in 11..13 -> "Mahlzeit"; in 14..17 -> "Hallo"; in 18..22 -> "Guten Abend"; else -> "Noch wach"
}

@Composable
private fun RecipesTab() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val vm = viewModel { RecipesVm(app.store) }
    val user by app.store.user.collectAsStateWithLifecycle()
    val favorites by app.store.favorites.collectAsStateWithLifecycle()
    val ratings by app.store.ratings.collectAsStateWithLifecycle()
    val grid = rememberLazyStaggeredGridState()
    val c = MaterialTheme.colorScheme
    val pull = rememberPullToRefreshState()
    val filterAnchor = remember { Anchor() }
    val pager = vm.pager
    val q = vm.query

    LaunchedEffect(grid) {
        snapshotFlow { (grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) to grid.layoutInfo.totalItemsCount }
            .collect { (l, n) -> if (n > 8 && l > n - 8) pager.more() }
    }

    PullToRefreshBox(
        pager.refreshing, { vm.refresh() }, Modifier.fillMaxSize(), pull,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(pull, pager.refreshing, Modifier.align(Alignment.TopCenter).statusBarsPadding(), containerColor = c.primary, color = c.onPrimary)
        },
    ) {
        LazyVerticalStaggeredGrid(
            StaggeredGridCells.Adaptive(160.dp), Modifier.fillMaxSize().graphicsLayer {
                // Der Inhalt gibt beim Ziehen elastisch nach.
                translationY = pull.distanceFraction.coerceIn(0f, 1.6f) * 46.dp.toPx()
            }, grid,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 150.dp),
            verticalItemSpacing = 16.dp, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item("head", "head", StaggeredGridItemSpan.FullLine) {
                Column(Modifier.statusBarsPadding().padding(top = 18.dp).graphicsLayer {
                    // Kopfzeile bleibt leicht zurück und verblasst beim Scrollen
                    if (grid.firstVisibleItemIndex == 0) { val o = grid.firstVisibleItemScrollOffset; translationY = o * 0.35f; alpha = 1f - (o / 420f).coerceIn(0f, 1f) }
                }) {
                    Text(greeting() + (user?.let { "," } ?: ""), style = MaterialTheme.typography.displayMedium, color = c.onSurfaceVariant.copy(alpha = 0.55f))
                    MorphText(user?.firstName ?: " ", style = MaterialTheme.typography.displayMedium)
                }
            }
            item("search", "search", StaggeredGridItemSpan.FullLine) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.weight(1f).pressable(scale = 0.98f, label = "Suchen") { nav.go(Route.Search) }.sharedContainer("search", 28.dp)
                            .clip(CircleShape).background(c.surfaceContainerLowest).height(56.dp).padding(horizontal = 20.dp),
                        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                    ) {
                        Icon(Ic.Search, null, Modifier.size(20.dp), c.onSurfaceVariant)
                        Text(if (pager.total > 0) "In ${pager.total} Rezepten suchen" else "Rezepte suchen", color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(Modifier.anchor(filterAnchor).pressable(scale = 0.88f, label = "Filter") {
                        tray.open(filterAnchor.rect) { FilterTray(vm.query, app.store) { vm.set(it) } }
                    }.size(56.dp).clip(CircleShape).background(if (q.activeFilters > 0) c.primary else c.surfaceContainerLowest), Alignment.Center) {
                        Icon(Ic.SlidersHorizontal, "Filter", Modifier.size(20.dp), if (q.activeFilters > 0) c.onPrimary else c.onSurface)
                    }
                }
            }
            if (vm.today.isNotEmpty() && q.activeFilters == 0) item("today", "today", StaggeredGridItemSpan.FullLine) { Today(vm.today) }
            if (vm.categories.isNotEmpty()) item("cats", "cats", StaggeredGridItemSpan.FullLine) {
                LazyRow(Modifier.bleed(16), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
                    item { Chip("Favoriten", q.favoritesOf != null, icon = Ic.Heart) { vm.set(q.copy(favoritesOf = if (q.favoritesOf == null) favorites else null)) } }
                    items(vm.categories, key = { it.id }) { o ->
                        Chip(o.name, o.slug in q.categories) { vm.set(q.copy(categories = if (o.slug in q.categories) emptySet() else setOf(o.slug))) }
                    }
                }
            }
            if (vm.books.isNotEmpty() && q.activeFilters == 0) item("books", "books", StaggeredGridItemSpan.FullLine) { Books(vm.books) }
            item("title", "title", StaggeredGridItemSpan.FullLine) {
                Box(Modifier.padding(top = 8.dp)) {
                    MorphText(
                        when { q.favoritesOf != null -> "Deine Favoriten"; q.categories.size == 1 -> vm.categories.firstOrNull { it.slug in q.categories }?.name ?: "Auswahl"; else -> q.sort.label },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
            }
            if (pager.items.isEmpty() && pager.loading) {
                items(6, { "sk$it" }, { "sk" }) { i ->
                    Box(Modifier.fillMaxWidth().aspectRatio(ratio(i)).clip(RoundedCornerShape(26.dp)).shimmer(c.surfaceContainer, c.surfaceContainerLowest.copy(alpha = 0.8f)))
                }
            } else if (pager.items.isEmpty()) {
                item("empty", "empty", StaggeredGridItemSpan.FullLine) {
                    val e = pager.error
                    if (e != null) Empty(Ic.CloudOff, "Keine Verbindung", e.readable(), action = "Erneut versuchen") { vm.refresh() }
                    else if (q.activeFilters > 0) Empty(Ic.Search, "Nichts gefunden", "Mit diesen Filtern gibt es kein Rezept.", action = "Filter entfernen") { vm.set(RecipeQuery(sort = q.sort)) }
                    else Empty(Ic.CookingPot, "Noch keine Rezepte", "Tippe auf das Plus und hol dir dein erstes Gericht, zum Beispiel aus einem Foto oder Link.")
                }
            }
            itemsIndexed(pager.items, { _, r -> r.id }, { _, _ -> "dish" }) { i, r ->
                DishCard(r, "grid", Modifier.animateItem(placementSpec = Springs.offset).enter(vm.entrance, r.id, i), ratio(i), ratings[r.id] ?: r.rating)
            }
        }
    }
}

/** Ruhiger Rhythmus statt Zufall: hohe und kompakte Karten wechseln sich ab. */
fun ratio(i: Int) = when (i % 6) { 0 -> 0.80f; 1 -> 1.0f; 2 -> 0.92f; 3 -> 0.76f; 4 -> 1.05f; else -> 0.86f }

/** Lässt Zeilen bis an den Bildschirmrand laufen, obwohl das Raster einen Rand hat. */
fun Modifier.bleed(dp: Int) = layout { m, c ->
    val extra = dp.dp.roundToPx()
    val p = m.measure(c.copy(minWidth = c.maxWidth + 2 * extra, maxWidth = c.maxWidth + 2 * extra))
    layout(c.maxWidth, p.height) { p.place(-extra, 0) }
}

@Composable
private fun Today(entries: List<PlanEntry>) {
    val state = rememberPagerState { entries.size }
    Column {
        SectionTitle("Heute", Modifier.padding(top = 8.dp, bottom = 12.dp))
        HorizontalPager(state, Modifier.bleed(16), contentPadding = PaddingValues(horizontal = 16.dp), pageSpacing = 10.dp, key = { entries[it].id }) { i ->
            val e = entries[i]
            DishBanner(
                e.recipe!!, "today${e.id}", e.entryType.label,
                Modifier.fillMaxWidth().aspectRatio(1.08f).graphicsLayer {
                    val o = state.offset(i).absoluteValue.coerceIn(0f, 1f); val s = 1f - o * 0.07f; scaleX = s; scaleY = s
                },
                imageModifier = Modifier.graphicsLayer { scaleX = 1.18f; scaleY = 1.18f; translationX = state.offset(i) * size.width * 0.09f },
            )
        }
    }
}

fun PagerState.offset(page: Int) = (currentPage - page) + currentPageOffsetFraction

@Composable
private fun Books(books: List<Cookbook>) {
    val nav = LocalNav.current
    val c = MaterialTheme.colorScheme
    Column {
        SectionTitle("Kochbücher", Modifier.padding(top = 8.dp, bottom = 12.dp))
        LazyRow(Modifier.bleed(16), horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
            itemsIndexed(books, key = { _, b -> b.id }) { i, b ->
                val (bg, fg) = when (i % 3) { 0 -> c.secondaryContainer to c.onSecondaryContainer; 1 -> c.tertiaryContainer to c.onTertiaryContainer; else -> c.primaryContainer to c.onPrimaryContainer }
                // Buchrücken links, damit die Karte als Buch lesbar ist
                Row(Modifier.pressable { nav.go(Route.Book(b.slug ?: b.id, b.name, b.description)) }.width(190.dp).height(112.dp).clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 24.dp, bottomEnd = 24.dp)).background(bg)) {
                    Box(Modifier.width(10.dp).height(112.dp).background(fg.copy(alpha = 0.16f)))
                    Column(Modifier.padding(16.dp).fillMaxSize(), Arrangement.SpaceBetween) {
                        Text(b.name, style = MaterialTheme.typography.titleLarge, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (b.description.isNotBlank()) Text(b.description, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
