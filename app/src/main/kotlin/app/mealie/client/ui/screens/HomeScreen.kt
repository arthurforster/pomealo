package app.mealie.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.Cookbook
import app.mealie.client.data.Organizer
import app.mealie.client.data.PlanEntry
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.RecipeSummary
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
import app.mealie.client.ui.components.DishImage
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SectionTitle
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Entrance
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Pull
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.enter
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.rememberPull
import app.mealie.client.ui.motion.shimmer
import app.mealie.client.ui.sharedContainer
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.floating
import app.mealie.client.ui.theme.glass
import app.mealie.client.ui.theme.luminous
import java.time.LocalDate
import kotlin.math.absoluteValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(tab: Tab) {
    val holder = rememberSaveableStateHolder()
    AnimatedContent(
        tab,
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        label = "tab",
        transitionSpec = {
            // Richtung folgt der Position in der Leiste
            val d = if (targetState.ordinal > initialState.ordinal) ahead else -ahead
            (slideInHorizontally(Springs.offset) { d * it / 5 } +
                fadeIn(Springs.fade())) togetherWith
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
    var query by mutableStateOf(RecipeQuery())
        private set

    var today by mutableStateOf<List<PlanEntry>>(emptyList())
        private set

    var books by mutableStateOf<List<Cookbook>>(emptyList())
        private set

    /** Titelbild und Anzahl je Kochbuch. */
    val covers = mutableStateMapOf<String, Pair<RecipeSummary?, Int>>()
    var categories by mutableStateOf<List<Organizer>>(emptyList())
        private set

    /** Anzahl aller Rezepte, unabhängig vom gerade gesetzten Filter. */
    var all by mutableIntStateOf(0)
        private set

    val entrance = Entrance()
    private var job: Job? = null
    /**
     * Alles über den Rezepten ist geladen. Vorher gleiten Karten nicht an neue Plätze, sonst lägen
     * sie kurz übereinander.
     */
    var arranged by mutableStateOf(false)
        private set

    /**
     * Rezepte warten kurz auf das, was über ihnen steht, damit die Seite in einem Zug erscheint.
     */
    var ready by mutableStateOf(false)
        private set

    init {
        pager.load(query)
        side()
        viewModelScope.launch {
            delay(1200)
            ready = true
        }
        viewModelScope.launch {
            snapshotFlow { if (pager.loading || query.activeFilters > 0) 0 else pager.total }
                .collect { if (it > 0) all = it }
        }
        viewModelScope.launch {
            store.recipesChanged.drop(1).collect {
                pager.refresh()
                side()
            }
        }
        viewModelScope.launch { store.planChanged.drop(1).collect { side() } }
        viewModelScope.launch {
            store.favorites.drop(1).collect { f ->
                if (query.favoritesOf != null) set(query.copy(favoritesOf = f))
            }
        }
    }

    fun side() {
        job?.cancel()
        job = viewModelScope.launch {
            val d = LocalDate.now().toString()
            val a = launch {
                runCatching { store.api.plan(d, d) }
                    .onSuccess { l ->
                        today = l.filter { it.recipe != null }.sortedBy { it.entryType.ordinal }
                    }
            }
            val b = launch {
                runCatching { store.api.cookbooks() }
                    .onSuccess { l ->
                        books = l
                        l.forEach { b ->
                            this@RecipesVm.viewModelScope.launch {
                                runCatching {
                                        store.api.recipes(
                                            RecipeQuery(cookbook = b.slug ?: b.id),
                                            1,
                                            1,
                                        )
                                    }
                                    .onSuccess { covers[b.id] = it.items.firstOrNull() to it.total }
                            }
                        }
                    }
            }
            val c = launch {
                runCatching { store.api.categories() }
                    .onSuccess { l ->
                        categories =
                            l.filter { it.recipeCount > 0 }.sortedByDescending { it.recipeCount }
                    }
            }
            a.join()
            b.join()
            c.join()
            ready = true
            delay(300)
            arranged = true
        }
    }

    fun set(q: RecipeQuery) {
        query = q
        pager.load(q)
    }

    fun refresh() {
        pager.refresh()
        side()
    }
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
    val filterAnchor = remember { Anchor() }
    val pager = vm.pager
    val q = vm.query
    val pull = rememberPull(pager.refreshing) { vm.refresh() }

    BackHandler(q.activeFilters > 0) { vm.set(RecipeQuery(sort = q.sort)) }

    // Antwortet der Server gerade nicht, versucht es die Liste leise weiter.
    LaunchedEffect(pager.error != null) {
        while (pager.error != null) {
            delay(12_000)
            pager.refresh(quiet = true)
            vm.side()
        }
    }

    LaunchedEffect(grid) {
        snapshotFlow {
                (grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) to
                    grid.layoutInfo.totalItemsCount
            }
            .collect { (l, n) -> if (n > 8 && l > n - 8) pager.more() }
    }

    Pinned(
        "Pomealo",
        grid,
        actions = {
            RoundButton(
                Ic.Search,
                stringResource(R.string.action_search),
                Modifier.sharedContainer("search", 24.dp),
                size = 46.dp,
            ) {
                nav.go(Route.Search)
            }
            Box(
                Modifier.anchor(filterAnchor)
                    .pressable(scale = 0.86f, label = stringResource(R.string.home_filter)) {
                        tray.open(filterAnchor.rect) {
                            FilterTray(vm.query, app.store) { vm.set(it) }
                        }
                    }
                    .size(46.dp)
                    .then(
                        if (q.activeFilters > 0) Modifier.luminous(c.primary, CircleShape)
                        else Modifier.glass(CircleShape)
                    ),
                Alignment.Center,
            ) {
                Icon(
                    Ic.SlidersHorizontal,
                    stringResource(R.string.home_filter),
                    Modifier.size(20.dp),
                    if (q.activeFilters > 0) c.onPrimary else c.onSurface,
                )
            }
        },
    ) { top ->
        Box(Modifier.fillMaxSize().nestedScroll(pull)) {
            LazyVerticalStaggeredGrid(
                StaggeredGridCells.Adaptive(160.dp),
                Modifier.fillMaxSize().graphicsLayer {
                    // Der Inhalt gibt beim Ziehen elastisch nach.
                    translationY = pull.fraction * 46.dp.toPx()
                },
                grid,
                contentPadding =
                    PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 150.dp),
                verticalItemSpacing = 16.dp,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item("head", "head", StaggeredGridItemSpan.FullLine) {
                    // In langen Sprachen steht der zweite Satz in einer eigenen Zeile.
                    FlowRow(
                        Modifier.padding(start = 4.dp).animateContentSize(Springs.size),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MorphText(
                            user?.firstName?.let {
                                stringResource(R.string.home_greeting_named, it)
                            } ?: stringResource(R.string.home_greeting),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurfaceVariant,
                        )
                        if (vm.all > 1)
                            MorphText(
                                pluralStringResource(
                                    R.plurals.home_recipes_waiting,
                                    vm.all,
                                    vm.all,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.onSurfaceVariant,
                            )
                    }
                }
                if (vm.today.isNotEmpty() && q.activeFilters == 0)
                    item("today", "today", StaggeredGridItemSpan.FullLine) { Today(vm.today) }
                if (vm.categories.isNotEmpty())
                    item("cats", "cats", StaggeredGridItemSpan.FullLine) {
                        LazyRow(
                            Modifier.bleed(16),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                        ) {
                            item {
                                Chip(
                                    stringResource(R.string.home_favorites),
                                    q.favoritesOf != null,
                                    icon = Ic.Heart,
                                ) {
                                    vm.set(
                                        q.copy(
                                            favoritesOf =
                                                if (q.favoritesOf == null) favorites else null
                                        )
                                    )
                                }
                            }
                            items(vm.categories, key = { it.id }) { o ->
                                Chip(o.name, o.slug in q.categories) {
                                    vm.set(
                                        q.copy(
                                            categories =
                                                if (o.slug in q.categories) emptySet()
                                                else setOf(o.slug)
                                        )
                                    )
                                }
                            }
                        }
                    }
                if (vm.books.isNotEmpty() && q.activeFilters == 0)
                    item("books", "books", StaggeredGridItemSpan.FullLine) {
                        Books(vm.books, vm.covers)
                    }
                item("title", "title", StaggeredGridItemSpan.FullLine) {
                    Box(Modifier.padding(top = 8.dp)) {
                        MorphText(
                            when {
                                q.favoritesOf != null ->
                                    stringResource(R.string.home_your_favorites)
                                q.categories.size == 1 ->
                                    vm.categories.firstOrNull { it.slug in q.categories }?.name
                                        ?: stringResource(R.string.home_selection)
                                else -> stringResource(q.sort.label)
                            },
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                }
                if (!vm.ready || pager.items.isEmpty() && pager.loading) {
                    items(6, { "sk$it" }, { "sk" }) { i ->
                        Box(
                            Modifier.fillMaxWidth()
                                .aspectRatio(ratio(i))
                                .clip(CardShape)
                                .shimmer(
                                    c.surfaceContainer,
                                    c.surfaceContainerLowest.copy(alpha = 0.8f),
                                )
                        )
                    }
                } else if (pager.items.isEmpty()) {
                    item("empty", "empty", StaggeredGridItemSpan.FullLine) {
                        val e = pager.error
                        if (e != null)
                            Empty(
                                Ic.CloudOff,
                                stringResource(R.string.state_offline),
                                e.readable().text(),
                                action = stringResource(R.string.action_retry),
                            ) {
                                vm.refresh()
                            }
                        else if (q.activeFilters > 0)
                            Empty(
                                Ic.Search,
                                stringResource(R.string.state_nothing_found),
                                stringResource(R.string.home_filter_empty),
                                action = stringResource(R.string.home_filter_clear),
                            ) {
                                vm.set(RecipeQuery(sort = q.sort))
                            }
                        else
                            Empty(
                                Ic.CookingPot,
                                stringResource(R.string.home_empty),
                                stringResource(R.string.home_empty_text),
                            )
                    }
                }
                if (vm.ready)
                    itemsIndexed(pager.items, { _, r -> r.id }, { _, _ -> "dish" }) { i, r ->
                        DishCard(
                            r,
                            "grid",
                            Modifier.animateItem(
                                    placementSpec = if (vm.arranged) Springs.offset else null
                                )
                                .enter(vm.entrance, r.id, i),
                            ratio(i),
                            ratings[r.id] ?: r.rating,
                        )
                    }
            }
            PullLight(pull, pager.refreshing)
        }
    }
}

/** Das Foto der großen Karte ist etwas vergrößert, damit es sich beim Blättern verschieben kann. */
const val BANNER_ZOOM = 1.18f

/** Ruhiger Rhythmus statt Zufall: hohe und kompakte Karten wechseln sich ab. */
fun ratio(i: Int) =
    when (i % 6) {
        0 -> 0.80f
        1 -> 1.0f
        2 -> 0.92f
        3 -> 0.76f
        4 -> 1.05f
        else -> 0.86f
    }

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
        SectionTitle(
            stringResource(R.string.home_today),
            Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        HorizontalPager(
            state,
            Modifier.bleed(16),
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 10.dp,
            key = { entries[it].id },
        ) { i ->
            val e = entries[i]
            Box(
                Modifier.padding(bottom = 14.dp)
                    .fillMaxWidth()
                    .aspectRatio(1.08f)
                    .graphicsLayer {
                        val o = state.offset(i).absoluteValue.coerceIn(0f, 1f)
                        val s = 1f - o * 0.07f
                        scaleX = s
                        scaleY = s
                    }
                    .floating(RoundedCornerShape(24.dp))
            ) {
                DishBanner(
                    e.recipe!!,
                    "today${e.id}",
                    stringResource(e.entryType.label),
                    Modifier.fillMaxSize(),
                    imageModifier =
                        Modifier.graphicsLayer {
                            scaleX = BANNER_ZOOM
                            scaleY = BANNER_ZOOM
                            translationX = ahead * state.offset(i) * size.width * 0.09f
                        },
                )
            }
        }
    }
}

fun PagerState.offset(page: Int) = (currentPage - page) + currentPageOffsetFraction

/** Kochbücher wie Alben: Titelbild aus dem Buch, Name und Anzahl darunter. */
@Composable
private fun Books(books: List<Cookbook>, covers: Map<String, Pair<RecipeSummary?, Int>>) {
    val nav = LocalNav.current
    val c = MaterialTheme.colorScheme
    Column {
        SectionTitle(
            stringResource(R.string.home_cookbooks),
            Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        LazyRow(
            Modifier.bleed(16),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            itemsIndexed(books, key = { _, b -> b.id }) { _, b ->
                val cover = covers[b.id]
                Column(
                    Modifier.width(136.dp).pressable(corner = 20.dp) {
                        nav.go(Route.Book(b.slug ?: b.id, b.name, b.description))
                    }
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(CardShape)
                            .background(c.surfaceContainerLowest),
                        Alignment.Center,
                    ) {
                        val r = cover?.first
                        if (r != null)
                            DishImage(r.id, r.image, Modifier.fillMaxSize(), description = null)
                        else Icon(Ic.BookOpen, null, Modifier.size(34.dp), c.outline)
                    }
                    Text(
                        b.name,
                        Modifier.padding(start = 4.dp, top = 9.dp),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (cover != null)
                        Text(
                            pluralStringResource(
                                R.plurals.recipes_count,
                                cover.second,
                                cover.second,
                            ),
                            Modifier.padding(start = 4.dp),
                            c.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                }
            }
        }
    }
}

/** Beim Ziehen füllt sich ein Ring auf einem Glasknopf, beim Laden kreist darin ein Lichtpunkt. */
@Composable
fun BoxScope.PullLight(pull: Pull, busy: Boolean) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(top = 72.dp)
            .graphicsLayer {
                val f = pull.fraction
                val s = (f * 1.15f).coerceAtMost(1f)
                alpha = s
                scaleX = 0.5f + 0.5f * s
                scaleY = scaleX
                translationY = (f - 1f) * 26.dp.toPx()
            }
            .size(44.dp)
            .glass(CircleShape),
        Alignment.Center,
    ) {
        if (busy) Spinner(Modifier.size(21.dp), c.primary)
        else Spinner(Modifier.size(21.dp), c.primary, progress = { pull.fraction })
    }
}
