package app.mealie.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.pager.HorizontalPager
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import app.mealie.client.data.attempt
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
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
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/** What stands on a cookbook: a photo from it and how many recipes it holds. */
data class Cover(val recipe: RecipeSummary?, val count: Int)

class RecipesVm(private val store: Store) : ViewModel() {
    val pager = RecipePager(store, viewModelScope, "recipes")
    var query by mutableStateOf(RecipeQuery())
        private set

    var today by mutableStateOf<List<PlanEntry>>(emptyList())
        private set

    var books by mutableStateOf<List<Cookbook>>(emptyList())
        private set

    /** By cookbook id. */
    val covers = mutableStateMapOf<String, Cover>()
    var categories by mutableStateOf<List<Organizer>>(emptyList())
        private set

    /** Number of all recipes, whatever the filter is set to. */
    var all by mutableIntStateOf(0)
        private set

    val entrance = Entrance()
    private var job: Job? = null

    /**
     * Everything above the recipes has loaded. Before that cards do not glide to new places, or
     * they would overlap for a moment.
     */
    var arranged by mutableStateOf(false)
        private set

    /** Recipes briefly wait for what stands above them, so that the page appears in one go. */
    var ready by mutableStateOf(false)
        private set

    init {
        pager.load(query)
        loadExtras()
        viewModelScope.launch {
            delay(1200)
            ready = true
        }
        viewModelScope.launch {
            snapshotFlow { if (pager.loading || query.activeFilters > 0) 0 else pager.total }
                .collect { if (it > 0) all = it }
        }
        viewModelScope.launch { store.recipesChanged.drop(1).collect { refresh() } }
        viewModelScope.launch { store.planChanged.drop(1).collect { loadExtras() } }
        viewModelScope.launch {
            store.favorites.drop(1).collect { favorites ->
                if (query.favoritesOf != null) set(query.copy(favoritesOf = favorites))
            }
        }
    }

    /** Today's plan, cookbooks and categories. What fails simply stays as it was. */
    fun loadExtras() {
        job?.cancel()
        job = viewModelScope.launch {
            joinAll(
                launch { loadToday() },
                launch { loadBooks() },
                launch { loadCategories() },
            )
            ready = true
            delay(300)
            arranged = true
        }
    }

    private suspend fun loadToday() {
        val date = LocalDate.now().toString()
        attempt { store.api.plan(date, date) }
            .onSuccess { entries ->
                today = entries.filter { it.recipe != null }.sortedBy { it.entryType.ordinal }
            }
    }

    private suspend fun loadBooks() {
        attempt { store.api.cookbooks() }
            .onSuccess { loaded ->
                books = loaded
                // The covers may arrive later; nothing waits for them.
                loaded.forEach { viewModelScope.launch { loadCover(it) } }
            }
    }

    private suspend fun loadCover(book: Cookbook) {
        attempt { store.api.recipes(RecipeQuery(cookbook = book.slug ?: book.id), 1, 1) }
            .onSuccess { covers[book.id] = Cover(it.items.firstOrNull(), it.total) }
    }

    private suspend fun loadCategories() {
        attempt { store.api.categories() }
            .onSuccess { loaded ->
                categories =
                    loaded.filter { it.recipeCount > 0 }.sortedByDescending { it.recipeCount }
            }
    }

    fun set(new: RecipeQuery) {
        query = new
        pager.load(new)
    }

    fun refresh() {
        pager.refresh()
        loadExtras()
    }
}

@Composable
internal fun RecipesTab() {
    val app = LocalApp.current
    val vm = viewModel { RecipesVm(app.store) }
    val ratings by app.store.ratings.collectAsStateWithLifecycle()
    val grid = rememberLazyStaggeredGridState()
    val pager = vm.pager
    val query = vm.query
    val filtered = query.activeFilters > 0
    val pull = rememberPull(pager.refreshing) { vm.refresh() }

    BackHandler(filtered) { vm.set(RecipeQuery(sort = query.sort)) }

    // While the server does not answer, the list quietly keeps trying.
    LaunchedEffect(pager.error != null) {
        while (pager.error != null) {
            delay(12_000)
            pager.refresh(quiet = true)
            vm.loadExtras()
        }
    }
    LoadMore(grid, pager)

    Pinned("Pomealo", grid, actions = { SearchAndFilter(vm) }) { top ->
        Box(Modifier.fillMaxSize().nestedScroll(pull)) {
            LazyVerticalStaggeredGrid(
                StaggeredGridCells.Adaptive(160.dp),
                Modifier.fillMaxSize().graphicsLayer {
                    // The content gives way elastically while pulling.
                    translationY = pull.fraction * 46.dp.toPx()
                },
                grid,
                contentPadding =
                    PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 150.dp),
                verticalItemSpacing = 16.dp,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                line("head") { Greeting(vm.all) }
                if (vm.today.isNotEmpty() && !filtered) line("today") { Today(vm.today) }
                if (vm.categories.isNotEmpty()) line("cats") { CategoryChips(vm) }
                if (vm.books.isNotEmpty() && !filtered) line("books") { Books(vm.books, vm.covers) }
                line("title") {
                    Box(Modifier.padding(top = 8.dp)) {
                        MorphText(
                            headingFor(query, vm.categories),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                }
                if (!vm.ready || pager.items.isEmpty() && pager.loading)
                    items(6, { "sk$it" }, { "sk" }) { i -> Skeleton(ratio(i)) }
                else if (pager.items.isEmpty()) line("empty") { NoRecipes(vm) }
                if (vm.ready)
                    itemsIndexed(pager.items, { _, recipe -> recipe.id }, { _, _ -> "dish" }) {
                        i,
                        recipe ->
                        DishCard(
                            recipe,
                            "grid",
                            Modifier.animateItem(
                                    placementSpec = if (vm.arranged) Springs.offset else null
                                )
                                .enter(vm.entrance, recipe.id, i),
                            ratio(i),
                            ratings[recipe.id] ?: recipe.rating,
                        )
                    }
            }
            PullLight(pull, pager.refreshing)
        }
    }
}

/** An item across all columns. */
private fun LazyStaggeredGridScope.line(
    key: String,
    content: @Composable LazyStaggeredGridItemScope.() -> Unit,
) = item(key, key, StaggeredGridItemSpan.FullLine, content)

/** Fetches the next page shortly before the end of the list comes into view. */
@Composable
private fun LoadMore(grid: LazyStaggeredGridState, pager: RecipePager) =
    LaunchedEffect(grid) {
        snapshotFlow {
            (grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) to
                grid.layoutInfo.totalItemsCount
        }
            .collect { (last, count) -> if (count > 8 && last > count - 8) pager.more() }
    }

@Composable
private fun SearchAndFilter(vm: RecipesVm) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val filtered = vm.query.activeFilters > 0
    val anchor = remember { Anchor() }
    RoundButton(
        Ic.Search,
        stringResource(R.string.action_search),
        Modifier.sharedContainer("search", 24.dp),
        size = 46.dp,
    ) {
        nav.go(Route.Search)
    }
    Box(
        Modifier.anchor(anchor)
            .pressable(scale = 0.86f, label = stringResource(R.string.home_filter)) {
                tray.open(anchor.rect) { FilterTray(vm.query, app.store) { vm.set(it) } }
            }
            .size(46.dp)
            .then(
                if (filtered) Modifier.luminous(c.primary, CircleShape)
                else Modifier.glass(CircleShape)
            ),
        Alignment.Center,
    ) {
        Icon(
            Ic.SlidersHorizontal,
            stringResource(R.string.home_filter),
            Modifier.size(20.dp),
            if (filtered) c.onPrimary else c.onSurface,
        )
    }
}

@Composable
private fun Greeting(recipeCount: Int) {
    val user by LocalApp.current.store.user.collectAsStateWithLifecycle()
    val style = MaterialTheme.typography.bodyMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    // In wordy languages the second sentence gets a line of its own.
    FlowRow(
        Modifier.padding(start = 4.dp).animateContentSize(Springs.size),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MorphText(
            user?.firstName?.let { stringResource(R.string.home_greeting_named, it) }
                ?: stringResource(R.string.home_greeting),
            style = style,
            color = color,
        )
        if (recipeCount > 1)
            MorphText(
                pluralStringResource(R.plurals.home_recipes_waiting, recipeCount, recipeCount),
                style = style,
                color = color,
            )
    }
}

@Composable
private fun CategoryChips(vm: RecipesVm) {
    val favorites by LocalApp.current.store.favorites.collectAsStateWithLifecycle()
    val query = vm.query
    LazyRow(
        Modifier.bleed(16),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        item {
            val on = query.favoritesOf != null
            Chip(stringResource(R.string.home_favorites), on, icon = Ic.Heart) {
                vm.set(query.copy(favoritesOf = if (on) null else favorites))
            }
        }
        items(vm.categories, key = { it.id }) { category ->
            val on = category.slug in query.categories
            Chip(category.name, on) {
                vm.set(query.copy(categories = if (on) emptySet() else setOf(category.slug)))
            }
        }
    }
}

/** What the recipes below are: a selection, or simply all of them in the chosen order. */
@Composable
private fun headingFor(query: RecipeQuery, categories: List<Organizer>) =
    when {
        query.favoritesOf != null -> stringResource(R.string.home_your_favorites)
        query.categories.size == 1 ->
            categories.firstOrNull { it.slug in query.categories }?.name
                ?: stringResource(R.string.home_selection)
        else -> stringResource(query.sort.label)
    }

@Composable
private fun Skeleton(ratio: Float) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth()
            .aspectRatio(ratio)
            .clip(CardShape)
            .shimmer(c.surfaceContainer, c.surfaceContainerLowest.copy(alpha = 0.8f))
    )
}

@Composable
private fun NoRecipes(vm: RecipesVm) {
    val error = vm.pager.error
    val query = vm.query
    when {
        error != null ->
            Empty(
                Ic.CloudOff,
                stringResource(R.string.state_offline),
                error.readable().text(),
                action = stringResource(R.string.action_retry),
            ) {
                vm.refresh()
            }
        query.activeFilters > 0 ->
            Empty(
                Ic.Search,
                stringResource(R.string.state_nothing_found),
                stringResource(R.string.home_filter_empty),
                action = stringResource(R.string.home_filter_clear),
            ) {
                vm.set(RecipeQuery(sort = query.sort))
            }
        else ->
            Empty(
                Ic.CookingPot,
                stringResource(R.string.home_empty),
                stringResource(R.string.home_empty_text),
            )
    }
}

/** Today's dishes as large cards to page through. */
@Composable
private fun Today(entries: List<PlanEntry>) {
    val pager = rememberPagerState { entries.size }
    Column {
        SectionTitle(
            stringResource(R.string.home_today),
            Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        HorizontalPager(
            pager,
            Modifier.bleed(16),
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 10.dp,
            key = { entries[it].id },
        ) { page ->
            val entry = entries[page]
            Box(
                Modifier.padding(bottom = 14.dp)
                    .fillMaxWidth()
                    .aspectRatio(1.08f)
                    .graphicsLayer {
                        val distance = pager.offset(page).absoluteValue.coerceIn(0f, 1f)
                        val scale = 1f - distance * 0.07f
                        scaleX = scale
                        scaleY = scale
                    }
                    .floating(RoundedCornerShape(24.dp))
            ) {
                DishBanner(
                    entry.recipe!!,
                    "today${entry.id}",
                    stringResource(entry.entryType.label),
                    Modifier.fillMaxSize(),
                    imageModifier =
                        Modifier.graphicsLayer {
                            scaleX = BANNER_ZOOM
                            scaleY = BANNER_ZOOM
                            translationX = ahead * pager.offset(page) * size.width * 0.09f
                        },
                )
            }
        }
    }
}

@Composable
private fun Books(books: List<Cookbook>, covers: Map<String, Cover>) = Column {
    SectionTitle(
        stringResource(R.string.home_cookbooks),
        Modifier.padding(top = 8.dp, bottom = 12.dp),
    )
    LazyRow(
        Modifier.bleed(16),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        items(books, key = { it.id }) { BookCard(it, covers[it.id]) }
    }
}

/** A cookbook like an album: a photo from the book, name and number of recipes below. */
@Composable
private fun BookCard(book: Cookbook, cover: Cover?) {
    val nav = LocalNav.current
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.width(136.dp).pressable(corner = 20.dp) {
            nav.go(Route.Book(book.slug ?: book.id, book.name, book.description))
        }
    ) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(1f)
                .clip(CardShape)
                .background(c.surfaceContainerLowest),
            Alignment.Center,
        ) {
            val recipe = cover?.recipe
            if (recipe != null)
                DishImage(recipe.id, recipe.image, Modifier.fillMaxSize(), description = null)
            else Icon(Ic.BookOpen, null, Modifier.size(34.dp), c.outline)
        }
        Text(
            book.name,
            Modifier.padding(start = 4.dp, top = 9.dp),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (cover != null)
            Text(
                pluralStringResource(R.plurals.recipes_count, cover.count, cover.count),
                Modifier.padding(start = 4.dp),
                c.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
    }
}

/** Pulling fills a ring on a glass button; while loading a point of light circles in it. */
@Composable
private fun BoxScope.PullLight(pull: Pull, busy: Boolean) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(top = 72.dp)
            .graphicsLayer {
                val shown = (pull.fraction * 1.15f).coerceAtMost(1f)
                alpha = shown
                scaleX = 0.5f + 0.5f * shown
                scaleY = scaleX
                translationY = (pull.fraction - 1f) * 26.dp.toPx()
            }
            .size(44.dp)
            .glass(CircleShape),
        Alignment.Center,
    ) {
        if (busy) Spinner(Modifier.size(21.dp), c.primary)
        else Spinner(Modifier.size(21.dp), c.primary, progress = { pull.fraction })
    }
}
