package app.mealie.client.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.Comment
import app.mealie.client.data.Durations
import app.mealie.client.data.MealieApi
import app.mealie.client.data.Recipe
import app.mealie.client.data.Store
import app.mealie.client.data.attempt
import app.mealie.client.data.day
import app.mealie.client.data.moment
import app.mealie.client.data.readable
import app.mealie.client.data.str
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.DishImage
import app.mealie.client.ui.components.EdgeBlur
import app.mealie.client.ui.components.EdgeVeil
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.HeartButton
import app.mealie.client.ui.components.Meta
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.Seeds
import app.mealie.client.ui.components.Stars
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.shimmer
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.sharedHero
import app.mealie.client.ui.theme.DishTheme
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.LocalGlass
import app.mealie.client.ui.theme.StatusBar
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.time.LocalDate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class DishVm(private val store: Store, private val slug: String) : ViewModel() {
    var recipe by mutableStateOf(store.cachedRecipe(slug))
        private set

    var error by mutableStateOf<Throwable?>(null)
        private set

    var servings by mutableStateOf(recipe?.servings ?: 0.0)
    val scale
        get() = recipe?.let { servings / it.servings } ?: 1.0

    /** Positions of the ingredients that are ticked off. */
    val ticked = mutableStateSetOf<Int>()

    var lastMade by mutableStateOf<LocalDate?>(null)
        private set

    init {
        load()
        viewModelScope.launch { store.recipesChanged.drop(1).collect { load() } }
    }

    fun load() {
        viewModelScope.launch {
            attempt { store.recipe(slug) }
                .onSuccess {
                    // Keep the number of servings somebody has already chosen.
                    if (recipe == null || servings == recipe?.servings) servings = it.servings
                    recipe = it
                    error = null
                }
                .onFailure { if (recipe == null) error = it }
            attempt { store.api.one("households/self/recipes/$slug") }
                .onSuccess { lastMade = moment(it.str("lastMade"))?.day() }
        }
    }

    fun comment(text: String) {
        val target = recipe ?: return
        viewModelScope.launch {
            attempt { store.api.comment(target.id, text) }
                .onSuccess { recipe = target.copy(comments = target.comments + it) }
                .onFailure(store::fail)
        }
    }

    suspend fun editComment(id: String, text: String) {
        val edited = store.api.editComment(id, text)
        changeComments { comments -> comments.map { if (it.id == id) edited else it } }
    }

    suspend fun deleteComment(id: String) {
        store.api.deleteComment(id)
        changeComments { comments -> comments.filter { it.id != id } }
    }

    private fun changeComments(change: (List<Comment>) -> List<Comment>) {
        recipe = recipe?.let { it.copy(comments = change(it.comments)) }
    }
}

@Composable
fun DishScreen(route: Route.Dish) =
    DishTheme(Seeds[route.id]) {
        val app = LocalApp.current
        val vm = viewModel(key = route.slug) { DishVm(app.store, route.slug) }
        val list = rememberLazyListState()
        val hero = (LocalConfiguration.current.screenHeightDp * 0.50f).dp
        val motion = rememberDishMotion(route, hero, list)

        // Light status bar icons on top of the photo and the darkened top bar.
        val hasImage = !(vm.recipe?.image ?: route.image).isNullOrBlank()
        val shaded by
            remember(hasImage) {
                derivedStateOf { hasImage || motion.scrolled() > motion.heroPx * 0.8f }
            }
        StatusBar(dark = LocalDark.current || shaded)

        val glass = rememberHazeState()
        CompositionLocalProvider(LocalGlass provides glass) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().hazeSource(glass)) {
                    CompositionLocalProvider(LocalGlass provides null) {
                        // The list behind stays where it is and only gets a little darker.
                        Box(
                            Modifier.fillMaxSize().drawBehind {
                                drawRect(Color.Black, alpha = motion.dim())
                            }
                        )
                        Box(
                            Modifier.fillMaxSize()
                                .graphicsLayer { with(motion) { card() } }
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            HeroPhoto(route, vm.recipe?.image ?: route.image, hero, motion)
                            DishText(route, vm, hero, list, motion)
                        }
                    }
                }

                EdgeBlur(
                    glass,
                    Modifier.graphicsLayer {
                        val heroPx = motion.heroPx
                        alpha =
                            ((motion.scrolled() - heroPx * 0.70f) / (heroPx * 0.2f)).coerceIn(
                                0f,
                                1f,
                            ) * motion.chrome()
                    },
                )
                EdgeVeil(
                    Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = motion.chrome() }
                )
                TopBar(route, vm, motion)
                CookBar(
                    route,
                    vm,
                    Modifier.align(Alignment.BottomCenter).graphicsLayer {
                        alpha = motion.chrome()
                    },
                )
            }
        }
    }

/** The photo at the top. It is the part shared with the card in the list. */
@Composable
private fun HeroPhoto(route: Route.Dish, image: String?, hero: Dp, motion: DishMotion) {
    Box(
        Modifier.sharedHero(motion.shared) { motion.photo = it }
            .graphicsLayer { translationY = motion.lowered() }
            .fillMaxWidth()
            .height(hero + HeroOverlap)
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationY = -motion.scrolled() * 0.42f * motion.open()
                val zoom = 1f + motion.stretch.value / size.height * 1.15f
                scaleX = zoom
                scaleY = zoom
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
        ) {
            DishImage(
                route.id,
                image,
                Modifier.fillMaxSize().graphicsLayer {
                    if (motion.banner) {
                        val zoom = 1f + (BANNER_ZOOM - 1f) * (1f - motion.open())
                        scaleX = zoom
                        scaleY = zoom
                    }
                },
                MealieApi.ImageSize.Full,
                route.name,
            )
            // Keeps the status bar readable on bright photos.
            Box(
                Modifier.fillMaxWidth()
                    .height(130.dp)
                    .graphicsLayer { alpha = motion.photoShade() }
                    .background(
                        remember {
                            Brush.verticalGradient(listOf(Color(0x73000000), Color.Transparent))
                        }
                    )
            )
        }
    }
}

/** Everything below the photo, scrolling over it. */
@Composable
private fun DishText(
    route: Route.Dish,
    vm: DishVm,
    hero: Dp,
    list: LazyListState,
    motion: DishMotion,
) {
    val recipe = vm.recipe
    LazyColumn(
        Modifier.fillMaxSize()
            .graphicsLayer { with(motion) { text() } }
            .nestedScroll(motion.stretch),
        list,
        PaddingValues(bottom = 150.dp),
    ) {
        item("gap") { Spacer(Modifier.fillMaxWidth().height(hero)) }
        item("head") {
            Heading(motion) {
                Text(
                    recipe?.name ?: route.name,
                    style = MaterialTheme.typography.displaySmall.written,
                )
                val error = vm.error
                if (recipe != null) Head(recipe)
                else if (error == null) HeadPlaceholder()
                else
                    Empty(
                        Ic.CloudOff,
                        stringResource(R.string.dish_not_loaded),
                        error.readable().text(),
                        action = stringResource(R.string.action_retry),
                    ) {
                        vm.load()
                    }
            }
        }
        if (recipe != null) dishSections(recipe, vm, motion)
    }
}

/** The rounded sheet that carries the title and slides up over the photo. */
@Composable
private fun Heading(motion: DishMotion, content: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                translationY = motion.stretch.value * 0.9f
                clip = true
                val corner = 28.dp * motion.open()
                shape = RoundedCornerShape(topStart = corner, topEnd = corner)
            }
            .background(c.background)
            .background(
                remember(c) {
                    Brush.verticalGradient(listOf(c.primary.copy(alpha = 0.10f), Color.Transparent))
                }
            )
            .graphicsLayer {
                val rise = motion.rise.value
                translationY = (1f - rise) * 60.dp.toPx()
                val landing =
                    if (motion.banner) ((motion.open() - 0.12f) * 5f).coerceIn(0f, 1f) else 1f
                alpha = (rise * 1.4f).coerceIn(0f, 1f) * landing
            }
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 6.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        content()
    }
}

@Composable
private fun HeadPlaceholder() {
    val c = MaterialTheme.colorScheme
    repeat(3) {
        Box(
            Modifier.fillMaxWidth(if (it == 2) 0.6f else 1f)
                .height(18.dp)
                .clip(CircleShape)
                .shimmer(c.surfaceContainer, c.surfaceContainerLowest)
        )
    }
}

/** Description, times, rating and tags. */
@Composable
private fun Head(recipe: Recipe) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val ratings by app.store.ratings.collectAsStateWithLifecycle()
    if (!recipe.description.isNullOrBlank())
        Text(
            recipe.description,
            style = MaterialTheme.typography.bodyLarge.written,
            color = c.onSurfaceVariant,
        )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Durations.label(recipe.prepTimeSeconds, recipe.prepTime)?.let {
            Meta(Ic.Utensils, stringResource(R.string.dish_time_prep, it.text()))
        }
        Durations.label(recipe.performTimeSeconds, recipe.performTime)?.let {
            Meta(Ic.Flame, stringResource(R.string.dish_time_cook, it.text()))
        }
        Durations.label(recipe.totalTimeSeconds, recipe.totalTime)?.let {
            Meta(Ic.Clock, stringResource(R.string.dish_time_total, it.text()))
        }
    }
    Stars(
        ratings[recipe.id] ?: recipe.rating ?: 0.0,
        { app.store.rate(recipe.id, recipe.slug, it.toDouble()) },
        Modifier.padding(vertical = 2.dp),
    )
    if (recipe.tags.isNotEmpty())
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            recipe.tags.forEach {
                Text(
                    it.name,
                    Modifier.background(c.surfaceContainerHigh, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    c.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
}

/** Back, heart and menu. The name takes over once the large title has scrolled away. */
@Composable
private fun TopBar(route: Route.Dish, vm: DishVm, motion: DishMotion) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val favorites by app.store.favorites.collectAsStateWithLifecycle()
    val recipe = vm.recipe
    Row(
        Modifier.fillMaxWidth()
            .graphicsLayer { alpha = motion.chrome() }
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        RoundButton(Ic.ArrowLeft, stringResource(R.string.action_back)) { nav.back() }
        Text(
            recipe?.name ?: route.name,
            Modifier.weight(1f).graphicsLayer {
                val heroPx = motion.heroPx
                val shown =
                    ((motion.scrolled() - heroPx * 1.02f) / (heroPx * 0.12f)).coerceIn(0f, 1f)
                alpha = shown
                translationY = (1f - shown) * 16.dp.toPx()
            },
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        HeartButton(
            route.id in favorites,
            { app.store.toggleFavorite(route.id, route.slug) },
            tint = MaterialTheme.colorScheme.onSurface,
        )
        val anchor = remember { Anchor() }
        RoundButton(Ic.Ellipsis, stringResource(R.string.action_more), Modifier.anchor(anchor)) {
            if (recipe != null) tray.open(anchor.rect) { DishMenu(recipe, vm.scale) }
        }
    }
}

/** Plan and cook, at the bottom. */
@Composable
private fun CookBar(route: Route.Dish, vm: DishVm, modifier: Modifier) {
    val nav = LocalNav.current
    val tray = LocalTray.current
    val recipe = vm.recipe
    AnimatedVisibility(
        recipe != null && recipe.recipeInstructions.isNotEmpty(),
        modifier,
        enter = slideInVertically(Springs.offset) { it * 2 } + fadeIn(),
        exit = fadeOut(),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            Arrangement.spacedBy(10.dp),
        ) {
            val anchor = remember { Anchor() }
            RoundButton(
                Ic.CalendarDays,
                stringResource(R.string.dish_plan),
                Modifier.anchor(anchor),
                size = 56.dp,
            ) {
                tray.open(anchor.rect) { ToPlanTray(recipe!!.id, null) }
            }
            PillButton(
                stringResource(R.string.dish_cook),
                Modifier.weight(1f),
                Ic.Flame,
                height = 56.dp,
            ) {
                nav.go(Route.Cook(route.slug, vm.scale))
            }
        }
    }
}
