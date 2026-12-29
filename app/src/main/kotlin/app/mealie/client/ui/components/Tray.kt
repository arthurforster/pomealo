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
import kotlinx.coroutines.launch

/**
 * Eine Schublade, die aus dem Element herauswächst, das sie geöffnet hat, und beim Schließen
 * dorthin zurückkehrt. Vorbild sind die „Trays" von Family: Der Zusammenhang zwischen Auslöser und
 * Inhalt bleibt sichtbar.
 */
@Stable
class TrayState {
    class Spec(val origin: Rect?, val tint: Color?, val content: @Composable BoxScope.() -> Unit)

    var spec by mutableStateOf<Spec?>(null)
        private set

    var isOpen by mutableStateOf(false)
        private set

    var generation by mutableIntStateOf(0)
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

    internal var falls = false
        private set

    /**
     * Schließt nach unten hinaus. Für alles, was den Auslöser selbst entfernt: Dann gibt es nichts
     * mehr, wohin sie zurückkehren könnte.
     */
    fun drop() {
        falls = true
        isOpen = false
    }

    internal fun cleared() {
        if (!isOpen) spec = null
    }
}

private class MorphShape(
    private val origin: Rect,
    private val p: Float,
    private val from: Float,
    private val to: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val r = lerp(from, to, p)
        return Outline.Rounded(
            RoundRect(
                lerp(origin.left, 0f, p),
                lerp(origin.top, 0f, p),
                lerp(origin.right, size.width, p),
                lerp(origin.bottom, size.height, p),
                CornerRadius(r),
            )
        )
    }
}

@Composable
fun TrayHost(state: TrayState, haze: HazeState) {
    val spec = state.spec ?: return
    key(state.generation) {
        val scope = rememberCoroutineScope()
        val p = remember { Animatable(0f) }
        val drag = remember { Slide() }
        var bounds by remember { mutableStateOf(Rect.Zero) }
        val surface = MaterialTheme.colorScheme.surfaceContainerLowest
        val tint = spec.tint ?: surface
        val dark = LocalDark.current
        val style =
            remember(surface) {
                HazeBlurStyle {
                    backgroundColor(surface)
                    blurRadius(36.dp)
                    noiseFactor(0f)
                    colorEffects(
                        listOf(
                            HazeColorEffect.tint(surface.copy(alpha = if (dark) 0.80f else 0.84f))
                        )
                    )
                    fallbackColorEffect(HazeColorEffect.tint(surface))
                }
            }

        var screen by remember { mutableIntStateOf(0) }
        var thrown by remember { mutableStateOf<Float?>(null) }
        fun away() = (screen - bounds.top).coerceAtLeast(1f)
        LaunchedEffect(state.isOpen) {
            if (state.isOpen) {
                thrown = null
                drag.settle(scope, 0f, Springs.smooth())
                p.animateTo(1f, Springs.smooth())
            } else if (thrown != null || state.falls) {
                // Nach unten gewischt: Sie gleitet mit dem Schwung des Fingers weiter hinaus, statt
                // zum Knopf zurückzukehren.
                drag
                    .settle(
                        scope,
                        away() * 1.1f,
                        spring(1f, 300f, 1f),
                        (thrown ?: 0f).coerceAtLeast(0f),
                    )
                    .join()
                p.snapTo(0f)
                drag.to(0f)
                state.cleared()
            } else {
                drag.settle(scope, 0f, Springs.snappy())
                p.animateTo(0f, Springs.snappy())
                state.cleared()
            }
        }
        PredictiveBackHandler(state.isOpen) { events ->
            try {
                events.collect { p.snapTo(1f - it.progress * 0.22f) }
                state.close()
            } catch (_: CancellationException) {
                scope.launch { p.animateTo(1f, Springs.smooth()) }
            }
        }
        fun settle(v: Float) {
            if (drag.value > bounds.height * 0.28f || v > 1400f) {
                thrown = v
                state.close()
            }
            // Nach oben gedehnt geht es direkt zurück: Der Schwung des Fingers würde sie sonst noch
            // ein Stück weiter hochwerfen.
            else
                drag.settle(
                    scope,
                    0f,
                    Springs.smooth(),
                    if (drag.value <= 0f) 0f else v.coerceAtLeast(-900f),
                )
        }
        val give = with(LocalDensity.current) { 64.dp.toPx() }
        /** Nach unten folgt sie dem Finger, nach oben gibt sie wie Gummi immer weniger nach. */
        fun pull(dy: Float) {
            val x = drag.value
            if (x > 0f && x + dy >= 0f || x == 0f && dy > 0f) {
                drag.to(x + dy)
                return
            }
            val up = minOf(x, 0f)
            val slack = 1f + up / give
            val rest = if (x > 0f) dy + x else dy
            drag.to((up + rest * 0.5f * slack * slack).coerceIn(-give, 0f))
        }
        val nested = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source != NestedScrollSource.UserInput) return Offset.Zero
                    if (drag.value > 0f && available.y < 0f) {
                        val use = maxOf(available.y, -drag.value)
                        drag.to(drag.value + use)
                        return Offset(0f, use)
                    }
                    if (drag.value < 0f && available.y > 0f) {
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
                    if (available.y != 0f && source == NestedScrollSource.UserInput) {
                        pull(available.y)
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity =
                    if (drag.value != 0f) {
                        settle(available.y)
                        available
                    } else Velocity.Zero
            }
        }

        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .onSizeChanged { screen = it.height }
                    .drawBehind {
                        drawRect(
                            Color.Black,
                            alpha =
                                0.34f *
                                    p.value.coerceIn(0f, 1f) *
                                    (1f - (drag.value / away()).coerceIn(0f, 1f)),
                        )
                    }
                    .then(
                        if (state.isOpen)
                            Modifier.pointerInput(Unit) { detectTapGestures { state.close() } }
                        else Modifier
                    )
            )
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .statusBarsPadding()
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp, top = 24.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .onGloballyPositioned { bounds = it.boundsInRoot() }
                    .graphicsLayer {
                        val v = p.value
                        val o =
                            spec.origin?.translate(-bounds.left, -bounds.top)
                                ?: Rect(
                                    size.width * 0.35f,
                                    size.height + 40f,
                                    size.width * 0.65f,
                                    size.height + 140f,
                                )
                        translationY = drag.value * v
                        clip = true
                        shape = MorphShape(o, v.coerceIn(0f, 1f), o.minDimension / 2f, 30.dp.toPx())
                        if (v > 1f) {
                            val s = 1f + (v - 1f) * 0.35f
                            scaleX = s
                            scaleY = s
                        }
                    }
                    .hazeBlur(HazeInput.Backdrop(haze), style)
                    .drawBehind {
                        // Der Knopf, aus dem die Schublade wächst, gibt ihr anfangs seine Farbe;
                        // danach wird sie zu Glas.
                        val k = (p.value * 2.2f).coerceIn(0f, 1f)
                        if (k < 1f) drawRect(tint, alpha = 1f - k)
                    }
                    .nestedScroll(nested)
                    .draggable(
                        rememberDraggableState { pull(it) },
                        Orientation.Vertical,
                        onDragStopped = { settle(it) },
                    )
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.onSurface,
                    LocalOnCard provides true,
                ) {
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 80.dp).graphicsLayer {
                            alpha = ((p.value - 0.35f) / 0.5f).coerceIn(0f, 1f)
                            val s = 0.94f + 0.06f * p.value.coerceIn(0f, 1f)
                            scaleX = s
                            scaleY = s
                        },
                        content = spec.content,
                    )
                }
            }
        }
    }
}
