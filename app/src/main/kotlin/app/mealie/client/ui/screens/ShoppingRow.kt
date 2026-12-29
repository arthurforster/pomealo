package app.mealie.client.ui.screens

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import app.mealie.client.data.ShoppingItem
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.CheckMark
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Slide
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.NumberStyle
import app.mealie.client.ui.theme.divider
import app.mealie.client.ui.theme.groupShape
import kotlin.math.absoluteValue
import kotlinx.coroutines.CoroutineScope

/** How far (share of the width) or how fast (px/s) a row must be swiped to be removed. */
private const val SWIPE_SHARE = 0.24f
private const val SWIPE_SPEED = 2200f

/** A row that follows the finger towards the start and, past a threshold, leaves for good. */
@Stable
private class SwipeToRemove {
    val slide = Slide()
    var width by mutableIntStateOf(0)

    /** Letting go now would remove the row. */
    var armed by mutableStateOf(false)
        private set

    var gone by mutableStateOf(false)
        private set

    private var releasedAt by mutableFloatStateOf(0f)

    /** Once let go, the red fades away together with the row. */
    val backdropAlpha: Float
        get() {
            val out = width * 1.1f
            val shown =
                if (gone) (out + slide.value) / (out + releasedAt).coerceAtLeast(1f)
                else slide.value.absoluteValue / 60f
            return shown.coerceIn(0f, 1f)
        }

    fun drag(by: Float, onArmedChange: () -> Unit) {
        slide.to((slide.value + by).coerceAtMost(0f))
        val now = slide.value < -width * SWIPE_SHARE
        if (now != armed) {
            armed = now
            onArmedChange()
        }
    }

    fun release(scope: CoroutineScope, velocity: Float, onRemove: () -> Unit) {
        if (gone) return
        if (armed || velocity < -SWIPE_SPEED) {
            releasedAt = slide.value
            gone = true
            slide.settle(
                scope,
                -width * 1.1f,
                tween(200, easing = LinearOutSlowInEasing),
                done = onRemove,
            )
        } else slide.settle(scope, 0f, Springs.bouncy(), velocity)
    }
}

/** Ticking strikes the text through line by line; swiping towards the start removes the item. */
@Composable
internal fun ShoppingRow(
    item: ShoppingItem,
    vm: ShoppingVm,
    first: Boolean,
    last: Boolean,
    modifier: Modifier,
) {
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val tray = LocalTray.current
    val swipe = remember { SwipeToRemove() }
    val shape = groupShape(first, last)
    val anchor = remember { Anchor() }
    Box(modifier) {
        SwipeBackdrop(swipe, shape)
        Row(
            Modifier.fillMaxWidth()
                .anchor(anchor)
                .onSizeChanged { swipe.width = it.width }
                .graphicsLayer { translationX = swipe.slide.value * ahead }
                .draggable(
                    rememberDraggableState { by ->
                        swipe.drag(by) {
                            haptics.performHapticFeedback(
                                HapticFeedbackType.GestureThresholdActivate
                            )
                        }
                    },
                    Orientation.Horizontal,
                    enabled = !swipe.gone,
                    reverseDirection = ahead < 0,
                    onDragStopped = { velocity ->
                        swipe.release(scope, velocity) { vm.remove(listOf(item)) }
                    },
                )
                .background(c.surfaceContainerLowest, shape)
                .divider(!last, 53.dp)
                .pressable(
                    scale = 0.985f,
                    haptic = HapticFeedbackType.Confirm,
                    onLongClick = {
                        if (!item.isDraft) tray.open(anchor.rect) { ItemTray(item, vm) }
                    },
                ) {
                    vm.toggle(item)
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            Arrangement.spacedBy(14.dp),
            Alignment.CenterVertically,
        ) {
            CheckMark(item.checked)
            ItemTitle(item, Modifier.weight(1f))
            if (item.detail.isNotBlank())
                MorphText(
                    item.detail,
                    style =
                        NumberStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                    color = c.onSurfaceVariant,
                    mode = MorphMode.Digits,
                )
        }
    }
}

/** The red ground with the bin that a swiped row uncovers. */
@Composable
private fun BoxScope.SwipeBackdrop(swipe: SwipeToRemove, shape: Shape) {
    val c = MaterialTheme.colorScheme
    val pop by animateFloatAsState(if (swipe.armed) 1.25f else 1f, Springs.bouncy(), label = "arm")
    Box(
        Modifier.matchParentSize()
            .graphicsLayer { alpha = swipe.backdropAlpha }
            .clip(shape)
            .background(c.error)
            .padding(end = 22.dp),
        Alignment.CenterEnd,
    ) {
        Icon(
            Ic.Trash,
            null,
            Modifier.size(22.dp).graphicsLayer {
                scaleX = pop
                scaleY = pop
            },
            c.onError,
        )
    }
}

@Composable
private fun ItemTitle(item: ShoppingItem, modifier: Modifier) {
    val strike by
        animateFloatAsState(if (item.checked) 1f else 0f, Springs.calm(), label = "strike")
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val color = MaterialTheme.colorScheme.onSurface
    Text(
        item.title.replaceFirstChar { it.uppercase() },
        modifier
            .graphicsLayer { alpha = 1f - 0.55f * strike }
            .drawWithContent {
                drawContent()
                layout?.let { drawStrike(it, strike, color) }
            },
        style = MaterialTheme.typography.bodyLarge.written,
        onTextLayout = { layout = it },
    )
}

/** Draws [progress] of a strike-through that runs across all lines in reading order. */
private fun DrawScope.drawStrike(layout: TextLayoutResult, progress: Float, color: Color) {
    val lines = 0 until layout.lineCount
    fun width(line: Int) = layout.getLineRight(line) - layout.getLineLeft(line)
    var left = lines.sumOf { width(it).toDouble() }.toFloat() * progress
    for (line in lines) {
        val y = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2 + 1.dp.toPx()
        val from = if (ahead > 0) layout.getLineLeft(line) else layout.getLineRight(line)
        if (left > 2f)
            drawLine(
                color,
                Offset(from, y),
                Offset(from + ahead * minOf(width(line), left), y),
                1.8f.dp.toPx(),
                StrokeCap.Round,
            )
        left -= width(line)
    }
}
