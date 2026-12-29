package app.mealie.client.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.LocalGlass
import app.mealie.client.ui.theme.StatusBar
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.pow

// Both curves, here and in EdgeVeil, are measured from the Photos app of ColorOS 17: position in
// the gradient to opacity.
private val TopShade =
    shade(
        Color.Black,
        0f to 0.53f,
        0.07f to 0.50f,
        0.17f to 0.455f,
        0.27f to 0.41f,
        0.37f to 0.345f,
        0.47f to 0.278f,
        0.565f to 0.221f,
        0.66f to 0.155f,
        0.76f to 0.092f,
        0.86f to 0.044f,
        0.96f to 0.008f,
        1f to 0f,
    )

private fun shade(tone: Color, vararg stops: Pair<Float, Float>) =
    Brush.verticalGradient(*stops.map { (y, a) -> y to tone.copy(alpha = a) }.toTypedArray())

/**
 * Upper edge: under clock and title the content becomes very slightly blurred and darker, without a
 * visible border. The blur already ends just below the title, the darkness fades out softly
 * beneath.
 */
@Composable
fun EdgeBlur(state: HazeState, modifier: Modifier = Modifier) {
    val ground = MaterialTheme.colorScheme.background
    val bar = statusBarHeight
    val (start, end) = with(LocalDensity.current) { (bar + 2.dp).toPx() to (bar + 75.dp).toPx() }
    val style =
        remember(ground, start, end) {
            HazeBlurStyle {
                backgroundColor(ground)
                blurRadius(5.6.dp)
                noiseFactor(0f)
                colorEffects(listOf(HazeColorEffect.tint(ground.copy(alpha = 0f))))
                fallbackColorEffect(HazeColorEffect.tint(ground.copy(alpha = 0f)))
                progressive(
                    HazeProgressive.verticalGradient(
                        easing = { it.pow(1.85f) },
                        startY = start,
                        startIntensity = 1f,
                        endY = end,
                        endIntensity = 0f,
                    )
                )
            }
        }
    Box(modifier.fillMaxWidth().height(bar + 126.dp)) {
        Box(Modifier.fillMaxWidth().height(bar + 75.dp).hazeBlur(HazeInput.Backdrop(state), style))
        Box(Modifier.fillMaxSize().background(TopShade))
    }
}

/** Lower edge: just a light veil in the background colour, the content behind it stays sharp. */
@Composable
fun EdgeVeil(modifier: Modifier = Modifier) {
    val ground = MaterialTheme.colorScheme.background
    val veil =
        remember(ground) {
            shade(
                ground,
                0f to 0f,
                0.085f to 0.07f,
                0.17f to 0.13f,
                0.25f to 0.18f,
                0.34f to 0.25f,
                0.42f to 0.30f,
                0.60f to 0.335f,
                0.76f to 0.42f,
                0.90f to 0.48f,
                1f to 0.52f,
            )
        }
    Box(modifier.fillMaxWidth().height(95.dp).background(veil))
}

/** Distance scrolled in pixels while the first item is visible, after that simply "far enough". */
fun ScrollableState.travelled(): Float =
    when (this) {
        is ScrollState -> value.toFloat()
        is LazyStaggeredGridState ->
            if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat()
            else Float.MAX_VALUE
        is LazyListState ->
            if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat()
            else Float.MAX_VALUE
        else -> if (canScrollBackward) Float.MAX_VALUE else 0f
    }

val statusBarHeight: Dp
    @Composable get() = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

/**
 * Page with a fixed header: title and glass buttons stay, the content passes underneath and blurs
 * towards the edge. [content] gets the distance at which it starts below the header. As soon as
 * [scroll] leaves its resting position the edge darkens, and title and clock turn white. [bar]
 * replaces the title.
 */
@Composable
fun Pinned(
    title: String,
    scroll: ScrollableState,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    bar: (@Composable RowScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable (Dp) -> Unit,
) {
    val haze = rememberHazeState()
    val c = MaterialTheme.colorScheme
    val row = if (onBack == null) 62.dp else 56.dp
    val top = statusBarHeight + row + 10.dp
    val rest = with(LocalDensity.current) { 14.dp.toPx() }
    val scrolled by remember(scroll, rest) { derivedStateOf { scroll.travelled() > rest } }
    val night = animateFloatAsState(if (scrolled) 1f else 0f, Springs.calm(), label = "night")
    StatusBar(LocalDark.current || scrolled)
    Box(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().hazeSource(haze).background(c.background)) {
            CompositionLocalProvider(LocalGlass provides null) { content(top) }
        }
        EdgeBlur(haze, Modifier.graphicsLayer { alpha = night.value })
        CompositionLocalProvider(LocalGlass provides haze) {
            Row(
                Modifier.fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = if (onBack == null) 20.dp else 16.dp, end = 16.dp, top = 4.dp)
                    .height(row),
                Arrangement.spacedBy(10.dp),
                Alignment.CenterVertically,
            ) {
                if (onBack != null)
                    RoundButton(
                        Ic.ArrowLeft,
                        stringResource(R.string.action_back),
                        onClick = onBack,
                    )
                if (bar != null) bar()
                else
                    MorphText(
                        title,
                        Modifier.weight(1f),
                        color = lerp(c.onSurface, Color.White, night.value),
                        style =
                            if (onBack == null) MaterialTheme.typography.displayMedium
                            else MaterialTheme.typography.headlineSmall,
                    )
                actions()
            }
        }
        overlay()
    }
}
