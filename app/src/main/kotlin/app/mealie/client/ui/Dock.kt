package app.mealie.client.ui

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.shrink
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.fromStart
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.glass
import app.mealie.client.ui.theme.luminous
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

enum class Tab(@param:StringRes val label: Int) {
    Recipes(R.string.tab_recipes),
    Plan(R.string.tab_plan),
    Shopping(R.string.tab_shopping),
    More(R.string.tab_more),
}

/** Space between the edge of the bar and the marker. */
private val Inset = 5.dp

/**
 * The marker behind the current tab. Position 0 to 4 counts in tabs. Both edges move on their own,
 * so the marker stretches on its way.
 */
@Stable
private class Marker(start: Tab) {
    val left = Animatable(start.ordinal.toFloat())
    val right = Animatable(start.ordinal + 1f)

    /** Position under the finger, 0 to 3, while it slides across the bar. */
    var finger by mutableStateOf<Float?>(null)
}

/**
 * Floating glass bar, with the plus next to it as a glowing button of its own. A quiet grey area
 * marks the current tab. On a change its front edge hurries ahead and the back edge follows. It can
 * also be dragged across the bar with a finger; letting go opens the tab underneath. [onAgain]
 * reports a tap on the tab that is already open.
 */
@Composable
fun Dock(
    tab: Tab,
    onTab: (Tab) -> Unit,
    onAgain: (Tab) -> Unit,
    onCreate: (Anchor) -> Unit,
    haze: HazeState,
    modifier: Modifier = Modifier,
) {
    val current by rememberUpdatedState(tab)
    val marker = remember { Marker(tab) }
    val hover = marker.finger?.let { Tab.entries[it.roundToInt()] } ?: tab
    val grab =
        animateFloatAsState(
            if (marker.finger != null) 1f else 0f,
            Springs.bouncy(),
            label = "grab",
        )
    var barWidth by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        // Every new motion takes over the speed of the running one, so nothing is cancelled here.
        snapshotFlow { marker.finger to current.ordinal }
            .collect { (finger, open) ->
                val target = finger ?: open.toFloat()
                val forward = target > marker.left.value
                val lead = if (finger != null) spring<Float>(0.9f, 2400f) else Springs.snappy()
                val trail = if (finger != null) spring<Float>(0.9f, 1000f) else Springs.smooth()
                launch { marker.left.animateTo(target, if (forward) trail else lead) }
                launch { marker.right.animateTo(target + 1f, if (forward) lead else trail) }
            }
    }
    Row(
        modifier.widthIn(max = 460.dp).fillMaxWidth(),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            TabBar(tab, hover, marker, { grab.value }, onTab, onAgain, haze) { barWidth = it }
            NameTag(hover, marker, { grab.value }, { barWidth })
        }
        CreateButton(onCreate)
    }
}

@Composable
private fun TabBar(
    tab: Tab,
    hover: Tab,
    marker: Marker,
    grab: () -> Float,
    onTab: (Tab) -> Unit,
    onAgain: (Tab) -> Unit,
    haze: HazeState,
    onWidth: (Int) -> Unit,
) {
    val dark = LocalDark.current
    val tone = if (dark) Color.White.copy(alpha = 0.13f) else Color(0xFF14171C).copy(alpha = 0.075f)
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(tab)
    val open by rememberUpdatedState(onTab)
    Row(
        Modifier.fillMaxWidth()
            .height(62.dp)
            .onSizeChanged { onWidth(it.width) }
            .glass(CircleShape, density = if (dark) 0.80f else 0.86f, backdrop = haze)
            .drawBehind { drawMarker(marker, current, grab(), tone) }
            .pointerInput(Unit) {
                val inset = Inset.toPx()
                fun slot(x: Float): Float {
                    val fromStart = if (ahead > 0) x else size.width - x
                    val tabWidth = (size.width - 2 * inset) / 4f
                    return ((fromStart - inset) / tabWidth - 0.5f).coerceIn(0f, 3f)
                }
                detectHorizontalDragGestures(
                    onDragStart = { marker.finger = slot(it.x) },
                    onDragEnd = {
                        marker.finger?.let { open(Tab.entries[it.roundToInt()]) }
                        marker.finger = null
                    },
                    onDragCancel = { marker.finger = null },
                ) { change, _ ->
                    val to = slot(change.position.x)
                    if (marker.finger?.roundToInt() != to.roundToInt())
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    marker.finger = to
                }
            }
            .padding(horizontal = Inset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tab.entries.forEach {
            DockItem(
                it,
                hover,
                { t -> if (t == tab) onAgain(t) else onTab(t) },
                Modifier.weight(1f),
            )
        }
    }
}

private fun DrawScope.drawMarker(marker: Marker, open: Tab, grab: Float, tone: Color) {
    val inset = Inset.toPx()
    val tabWidth = (size.width - 2 * inset) / 4f

    // While the finger slides, the tab that is still open stays faintly marked.
    val held = grab.coerceIn(0f, 1f)
    if (held > 0f)
        drawRoundRect(
            tone,
            Offset(fromStart(inset + open.ordinal * tabWidth, tabWidth), inset),
            Size(tabWidth, size.height - 2 * inset),
            CornerRadius(size.height / 2 - inset),
            alpha = 0.55f * held,
        )

    val swell = 2.5.dp.toPx() * grab
    val width = (marker.right.value - marker.left.value) * tabWidth + 2 * swell
    val left = fromStart(inset + marker.left.value * tabWidth - swell, width)
    val top = inset - swell
    val height = size.height - 2 * top
    drawRoundRect(tone, Offset(left, top), Size(width, height), CornerRadius(height / 2))
}

/** Label with the name of the tab, floating along above the marker while the finger slides. */
@Composable
private fun NameTag(tab: Tab, marker: Marker, grab: () -> Float, barWidth: () -> Int) {
    val dark = LocalDark.current
    Box(
        Modifier.clearAndSetSemantics {}
            .layout { measurable, _ ->
                val tag = measurable.measure(Constraints())
                layout(0, 0) {
                    val bar = barWidth()
                    val inset = Inset.toPx()
                    val tabWidth = (bar - 2 * inset) / 4f
                    val middle = inset + (marker.left.value + marker.right.value) / 2f * tabWidth
                    tag.placeWithLayer(
                        ((if (ahead > 0) middle else bar - middle) - tag.width / 2f)
                            .roundToInt()
                            .coerceIn(0, (bar - tag.width).coerceAtLeast(0)),
                        -tag.height - 10.dp.roundToPx(),
                    ) {
                        val g = grab()
                        alpha = (g * 1.3f).coerceIn(0f, 1f)
                        val s = 0.7f + 0.3f * g
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0.5f, 1.4f)
                    }
                }
            }
            .background(if (dark) Color(0xFFEDEDEF) else Color(0xFF1B1D21), CircleShape)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        MorphText(
            stringResource(tab.label),
            style = MaterialTheme.typography.labelLarge,
            color = if (dark) Color(0xFF111214) else Color.White,
        )
    }
}

@Composable
private fun CreateButton(onCreate: (Anchor) -> Unit) {
    val anchor = remember { Anchor() }
    val label = stringResource(R.string.dock_create)
    Box(
        Modifier.anchor(anchor)
            .pressable(scale = 0.88f, label = label, light = Color.White.copy(alpha = 0.5f)) {
                onCreate(anchor)
            }
            .semantics { contentDescription = label }
            .size(62.dp)
            .luminous(MaterialTheme.colorScheme.primary, CircleShape),
        Alignment.Center,
    ) {
        Icon(Ic.Plus, null, Modifier.size(27.dp), Color.White)
    }
}

@Composable
private fun DockItem(t: Tab, current: Tab, onTab: (Tab) -> Unit, modifier: Modifier) {
    val on = t == current
    val c = MaterialTheme.colorScheme
    val lit = animateFloatAsState(if (on) 1f else 0f, spring(1f, 320f), label = "lit")
    // A gentle nudge when the marker arrives, and again when the marked tab is tapped.
    val kick = remember { Animatable(0f) }
    var kicks by remember { mutableIntStateOf(0) }
    var push by remember { mutableFloatStateOf(24f) }
    var seen by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !seen) {
            push = 24f
            kicks++
        }
        seen = on
    }
    // Keyed by the count, not by [on]: when the marker moves on, the icon still has to swing back.
    LaunchedEffect(kicks) {
        if (kicks == 0) return@LaunchedEffect
        // The further out it already is, the weaker the nudge, so fast sliding does not add up.
        val room = (1f - abs(kick.value)).coerceIn(0f, 1f)
        kick.animateTo(0f, spring(0.38f, 260f), initialVelocity = push * room)
    }
    val tint =
        animateColorAsState(
            if (on) c.onSurface else c.onSurface.copy(alpha = 0.80f),
            Springs.fade(),
            label = "tint",
        )
    val paper = c.surfaceContainerLowest
    Column(
        modifier
            .fillMaxHeight()
            .pressable(
                scale = 0.9f,
                haptic = HapticFeedbackType.SegmentTick,
                light = Color.Transparent,
            ) {
                if (on) {
                    // Nothing else changes here, so the icon may answer a little louder.
                    push = 34f
                    kicks++
                }
                onTab(t)
            }
            .semantics { selected = on },
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        TabIcon(t, { lit.value }, { kick.value }, { tint.value }, paper, Modifier.size(24.dp))
        Text(
            stringResource(t.label),
            Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp).shrink(),
            style = MaterialTheme.typography.labelSmall,
            color = tint.value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
