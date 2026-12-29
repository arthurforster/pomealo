package app.mealie.client.ui.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import app.mealie.client.ui.motion.Slide
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.lerp
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.LocalOnCard
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * A drawer that grows out of the element that opened it and returns there when it closes. Modelled
 * on the "trays" of the Family app: the connection between trigger and content stays visible.
 */
@Stable
class TrayState {
    /** [origin] is where the tray grows from, [tint] the colour it has there. */
    class Spec(val origin: Rect?, val tint: Color?, val content: @Composable BoxScope.() -> Unit)

    var spec by mutableStateOf<Spec?>(null)
        private set

    var isOpen by mutableStateOf(false)
        private set

    /** Counts openings, so a tray that replaces another one starts from scratch. */
    var generation by mutableIntStateOf(0)
        private set

    internal var falls = false
        private set

    fun open(origin: Rect? = null, tint: Color? = null, content: @Composable BoxScope.() -> Unit) {
        spec = Spec(origin, tint, content)
        isOpen = true
        falls = false
        generation++
    }

    fun close() {
        isOpen = false
    }

    /**
     * Closes downwards. For everything that removes the trigger itself: then there is nothing left
     * to return to.
     */
    fun drop() {
        falls = true
        isOpen = false
    }

    internal fun cleared() {
        if (!isOpen) spec = null
    }
}

/** Rounded rectangle on its way from [origin] at [progress] 0 to the full area at 1. */
private class MorphShape(
    private val origin: Rect,
    private val progress: Float,
    private val fromRadius: Float,
    private val toRadius: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        Outline.Rounded(
            RoundRect(
                lerp(origin.left, 0f, progress),
                lerp(origin.top, 0f, progress),
                lerp(origin.right, size.width, progress),
                lerp(origin.bottom, size.height, progress),
                CornerRadius(lerp(fromRadius, toRadius, progress)),
            )
        )
}

/** Everything that moves an open tray: the way out of its origin and the finger. */
@Stable
private class TrayMotion(private val tray: TrayState, private val scope: CoroutineScope) :
    NestedScrollConnection {
    /** 0 is at the origin, 1 is open. */
    val grown = Animatable(0f)

    /** Offset by the finger in pixels, downwards positive. */
    val slide = Slide()

    var bounds by mutableStateOf(Rect.Zero)
    var screenHeight by mutableIntStateOf(0)

    /** How far the tray can be stretched upwards, in pixels. */
    var give = 0f

    /** Speed of the finger that threw the tray out at the bottom. */
    private var thrown: Float? = null

    /** Distance after which the tray has left the screen. */
    fun away() = (screenHeight - bounds.top).coerceAtLeast(1f)

    /** Brings the tray to where [TrayState.isOpen] wants it. */
    suspend fun follow() {
        if (tray.isOpen) {
            thrown = null
            slide.settle(scope, 0f, Springs.smooth())
            grown.animateTo(1f, Springs.smooth())
        } else if (thrown != null || tray.falls) {
            // Swiped down: it glides on with the momentum of the finger instead of returning to
            // the button.
            val speed = (thrown ?: 0f).coerceAtLeast(0f)
            slide.settle(scope, away() * 1.1f, spring(1f, 300f, 1f), speed).join()
            grown.snapTo(0f)
            slide.to(0f)
            tray.cleared()
        } else {
            slide.settle(scope, 0f, Springs.snappy())
            grown.animateTo(0f, Springs.snappy())
            tray.cleared()
        }
    }

    /** The finger has let go with [velocity]. */
    fun release(velocity: Float) {
        if (slide.value > bounds.height * 0.28f || velocity > 1400f) {
            thrown = velocity
            tray.close()
            return
        }
        // Stretched upwards it returns directly: the momentum of the finger would otherwise throw
        // it up a little further.
        val speed = if (slide.value <= 0f) 0f else velocity.coerceAtLeast(-900f)
        slide.settle(scope, 0f, Springs.smooth(), speed)
    }

    /** Downwards the tray follows the finger, upwards it gives less and less like rubber. */
    fun pull(dy: Float) {
        val now = slide.value
        if (now > 0f && now + dy >= 0f || now == 0f && dy > 0f) {
            slide.to(now + dy)
            return
        }
        val up = minOf(now, 0f)
        val slack = 1f + up / give
        val rest = if (now > 0f) dy + now else dy
        slide.to((up + rest * 0.5f * slack * slack).coerceIn(-give, 0f))
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (slide.value > 0f && available.y < 0f) {
            val use = maxOf(available.y, -slide.value)
            slide.to(slide.value + use)
            return Offset(0f, use)
        }
        if (slide.value < 0f && available.y > 0f) {
            pull(available.y)
            return Offset(0f, available.y)
        }
        return Offset.Zero
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (available.y == 0f || source != NestedScrollSource.UserInput) return Offset.Zero
        pull(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (slide.value == 0f) return Velocity.Zero
        release(available.y)
        return available
    }
}

@Composable
fun TrayHost(state: TrayState, haze: HazeState) {
    val spec = state.spec ?: return
    key(state.generation) {
        val scope = rememberCoroutineScope()
        val motion = remember { TrayMotion(state, scope) }
        motion.give = with(LocalDensity.current) { 64.dp.toPx() }
        LaunchedEffect(state.isOpen) { motion.follow() }
        PredictiveBackHandler(state.isOpen) { events ->
            try {
                events.collect { motion.grown.snapTo(1f - it.progress * 0.22f) }
                state.close()
            } catch (_: CancellationException) {
                scope.launch { motion.grown.animateTo(1f, Springs.smooth()) }
            }
        }
        Box(Modifier.fillMaxSize()) {
            Scrim(state, motion)
            Tray(spec, motion, haze, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** Darkens the page behind the tray and closes it on tap. */
@Composable
private fun Scrim(state: TrayState, motion: TrayMotion) {
    Box(
        Modifier.fillMaxSize()
            .onSizeChanged { motion.screenHeight = it.height }
            .drawBehind {
                val pulled = (motion.slide.value / motion.away()).coerceIn(0f, 1f)
                drawRect(
                    Color.Black,
                    alpha = 0.34f * motion.grown.value.coerceIn(0f, 1f) * (1f - pulled),
                )
            }
            .then(
                if (state.isOpen)
                    Modifier.pointerInput(Unit) { detectTapGestures { state.close() } }
                else Modifier
            )
    )
}

@Composable
private fun Tray(spec: TrayState.Spec, motion: TrayMotion, haze: HazeState, modifier: Modifier) {
    val surface = MaterialTheme.colorScheme.surfaceContainerLowest
    val tint = spec.tint ?: surface
    val grown = motion.grown
    Box(
        modifier
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding()
            .padding(start = 10.dp, end = 10.dp, bottom = 10.dp, top = 24.dp)
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .onGloballyPositioned { motion.bounds = it.boundsInRoot() }
            .graphicsLayer {
                val v = grown.value
                val origin =
                    spec.origin?.translate(-motion.bounds.left, -motion.bounds.top)
                        ?: belowScreen(size)
                translationY = motion.slide.value * v
                clip = true
                shape =
                    MorphShape(origin, v.coerceIn(0f, 1f), origin.minDimension / 2f, 30.dp.toPx())
                if (v > 1f) {
                    val s = 1f + (v - 1f) * 0.35f
                    scaleX = s
                    scaleY = s
                }
            }
            .hazeBlur(HazeInput.Backdrop(haze), trayGlass(surface))
            .drawBehind {
                // The button from which the tray grows gives it its colour at first; then it turns
                // into glass.
                val glass = (grown.value * 2.2f).coerceIn(0f, 1f)
                if (glass < 1f) drawRect(tint, alpha = 1f - glass)
            }
            .nestedScroll(motion)
            .draggable(
                rememberDraggableState { motion.pull(it) },
                Orientation.Vertical,
                onDragStopped = { motion.release(it) },
            )
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
            LocalOnCard provides true,
        ) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = 80.dp).graphicsLayer {
                    alpha = ((grown.value - 0.35f) / 0.5f).coerceIn(0f, 1f)
                    val s = 0.94f + 0.06f * grown.value.coerceIn(0f, 1f)
                    scaleX = s
                    scaleY = s
                },
                content = spec.content,
            )
        }
    }
}

/** Origin for trays without a trigger: they come from below the screen. */
private fun belowScreen(size: Size) =
    Rect(size.width * 0.35f, size.height + 40f, size.width * 0.65f, size.height + 140f)

@Composable
private fun trayGlass(surface: Color): HazeBlurStyle {
    val dark = LocalDark.current
    return remember(surface) {
        HazeBlurStyle {
            backgroundColor(surface)
            blurRadius(36.dp)
            noiseFactor(0f)
            colorEffects(
                listOf(HazeColorEffect.tint(surface.copy(alpha = if (dark) 0.80f else 0.84f)))
            )
            fallbackColorEffect(HazeColorEffect.tint(surface))
        }
    }
}
