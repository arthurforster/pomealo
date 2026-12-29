package app.mealie.client.ui.screens

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.mealie.client.ui.Frame
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.Route
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.Stretch
import app.mealie.client.ui.rememberHero
import kotlinx.coroutines.delay

/** Share of the finger's travel that the page itself follows; shrinking makes up the rest. */
private const val FOLLOW = 0.6f

/** How far the photo reaches down behind the rounded top edge of the text. */
internal val HeroOverlap = 36.dp

/**
 * Everything that moves while a recipe opens, closes or is pulled down.
 *
 * Photo and text form a single opaque card. On closing, its visible part shrinks exactly onto the
 * photo in the list and the text slides out from under the photo. Nothing is translucent on the
 * way, so nothing shines through.
 *
 * Read these values only while drawing: during composition they would recompose the whole page on
 * every frame.
 */
@Stable
internal class DishMotion(
    val stretch: Stretch,
    /** Runs from 0 to 1 while the text rises into place. */
    val rise: Animatable<Float, *>,
    private val appear: State<Float>,
    private val flight: State<Float>,
    /** The photo's counterpart in the list. */
    val shared: SharedTransitionScope.SharedContentState?,
    photo: MutableState<Rect>,
    private val list: LazyListState,
    val heroPx: Float,
    private val overlap: Float,
    private val cardCorner: Dp,
    /** Opened from the large card on the home screen, which carries its title inside the photo. */
    val banner: Boolean,
) {
    /** Where the photo currently is on the page. */
    var photo by photo

    private fun matched() = shared?.isMatchFound == true

    /** Fades in on entering and out on leaving; 1 while the page is open. */
    fun visible() = appear.value.coerceIn(0f, 1f)

    /** 0 on the card in the list, 1 as a full page. */
    fun open() = if (matched()) flight.value.coerceIn(0f, 1f) else 1f

    /** How dark the list behind the page gets. */
    fun dim() = 0.26f * (if (matched()) open() else visible())

    fun photoShade() = (rise.value * appear.value).coerceIn(0f, 1f)

    fun scrolled() =
        if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat()
        else heroPx * 2

    /** How far the finger has pulled the page down. Undone in step with the flight to the card. */
    fun lowered() = stretch.pull * FOLLOW * open()

    /** Pulling the page down turns it into a card: corners round off, buttons make way. */
    private fun loose() = (stretch.pull / (heroPx * 0.22f)).coerceIn(0f, 1f)

    /** Opacity of the buttons and bars on top of the page. */
    fun chrome() = visible() * (1f - loose())

    /** Cuts the page down to the card it came from. */
    fun GraphicsLayerScope.card() {
        val bounds = photo
        val opened = open()
        // The large card carries its title inside the image. In the end the photo lies exactly on
        // top of it, so only the title fades in.
        alpha =
            when {
                !matched() -> visible()
                banner -> (opened * 10f).coerceAtMost(1f)
                else -> 1f
            }
        if (bounds.width <= 0f || (opened == 1f && stretch.pull <= 0f)) return
        val zoom = bounds.width / size.width
        val down = lowered()
        val corner =
            (cardCorner + (28.dp - cardCorner) * opened) *
                maxOf((1f - opened) * 12f, loose() * 4f).coerceAtMost(1f)
        clip = true
        shape =
            Frame(
                Rect(
                    bounds.left,
                    bounds.top + down,
                    bounds.right,
                    bounds.bottom + down + (size.height - heroPx - overlap) * zoom * opened,
                ),
                corner.toPx(),
            )
    }

    /** Keeps the text attached to the photo and lets it slide out from under it. */
    fun GraphicsLayerScope.text() {
        val bounds = photo
        val opened = open()
        val zoom = if (bounds.width > 0f && size.width > 0f) bounds.width / size.width else 1f
        val sink = (1f - opened) * (heroPx + overlap - (heroPx - scrolled()).coerceAtLeast(0f))
        scaleX = zoom
        scaleY = zoom
        transformOrigin = TransformOrigin(0f, 0f)
        translationX = bounds.left
        translationY =
            (if (bounds.width > 0f) bounds.bottom - (heroPx + overlap - sink) * zoom else 0f) +
                lowered()
    }
}

/** Corner radius of the card this recipe was opened from. */
private fun cardCorner(source: String): Dp =
    when {
        source == "search" || source.startsWith("plan") -> 14.dp
        source.startsWith("today") -> 24.dp
        else -> 20.dp
    }

@Composable
internal fun rememberDishMotion(route: Route.Dish, hero: Dp, list: LazyListState): DishMotion {
    val nav = LocalNav.current
    val heroPx = with(LocalDensity.current) { hero.toPx() }

    // Pulling at the very top closes the recipe; momentum past the start zooms into the photo.
    val haptics = LocalHapticFeedback.current
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
    val back = remember { DirectNavigationEventInput() }
    DisposableEffect(dispatcher) {
        dispatcher?.addInput(back)
        onDispose { dispatcher?.removeInput(back) }
    }
    val stretch =
        remember(heroPx) {
            Stretch(heroPx, { !list.canScrollBackward }, back) {
                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
            }
        }

    // The text waits until the photo is on its way, then rises. Coming back from cook mode,
    // everything is already in place.
    var opened by rememberSaveable { mutableStateOf(false) }
    val again = remember { opened }
    val rise = remember { Animatable(if (again) 1f else 0f) }
    LaunchedEffect(Unit) {
        opened = true
        delay(90)
        rise.animateTo(1f, Springs.smooth())
    }

    val covered = nav.covers(route)
    fun shown(state: EnterExitState) =
        when (state) {
            EnterExitState.PreEnter -> if (again) 1f else 0f
            EnterExitState.Visible -> 1f
            EnterExitState.PostExit -> if (covered) 1f else 0f
        }
    val transition = LocalNavAnimatedContentScope.current.transition
    // Fades the buttons and, without a matching card, the whole page.
    val appear =
        transition.animateFloat(
            {
                if (targetState == EnterExitState.PostExit) tween(220, easing = FastOutSlowInEasing)
                else Springs.calm()
            },
            label = "appear",
        ) {
            shown(it)
        }
    val shared = rememberHero("img-${route.source}-${route.id}")
    val flight =
        transition.animateFloat({ spring(0.84f, 340f, 0.0005f) }, label = "flight") { shown(it) }
    LaunchedEffect(Unit) { snapshotFlow { flight.value }.collect { nav.flight = it } }

    val photo = remember { mutableStateOf(Rect.Zero) }
    val overlap = with(LocalDensity.current) { HeroOverlap.toPx() }
    return remember(stretch, rise, appear, flight, shared, photo, list, heroPx, overlap, route) {
        DishMotion(
            stretch,
            rise,
            appear,
            flight,
            shared,
            photo,
            list,
            heroPx,
            overlap,
            cardCorner(route.source),
            banner = route.source.startsWith("today"),
        )
    }
}
