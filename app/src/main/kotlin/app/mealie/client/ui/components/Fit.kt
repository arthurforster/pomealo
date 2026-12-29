package app.mealie.client.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

/**
 * Scales down a line that would not fit otherwise, but no further than to [least]. Only beyond that
 * does the text cut itself off.
 */
fun Modifier.shrink(least: Float = 0.72f) = layout { measurable, c ->
    val room = c.maxWidth
    val line =
        measurable.measure(
            if (c.hasBoundedWidth) Constraints(c.minWidth, (room / least).toInt(), 0, c.maxHeight)
            else c
        )
    val fit = if (line.width > room) room / line.width.toFloat() else 1f
    val height = line.height.coerceIn(c.minHeight, c.maxHeight)
    layout((line.width * fit).roundToInt().coerceAtMost(room), height) {
        line.placeWithLayer(0, (height - line.height) / 2) {
            scaleX = fit
            scaleY = fit
            transformOrigin = TransformOrigin(0f, 0.5f)
        }
    }
}

/** Side padding of [rest] that gives way down to [least] when the content is long. */
fun Modifier.sides(rest: Dp, least: Dp) = layout { measurable, c ->
    val need = measurable.maxIntrinsicWidth(c.maxHeight)
    val pad =
        if (c.hasBoundedWidth)
            ((c.maxWidth - need) / 2).coerceIn(least.roundToPx(), rest.roundToPx())
        else rest.roundToPx()
    val content =
        measurable.measure(
            c.copy(
                minWidth = (c.minWidth - 2 * pad).coerceAtLeast(0),
                maxWidth =
                    if (c.hasBoundedWidth) (c.maxWidth - 2 * pad).coerceAtLeast(0) else c.maxWidth,
            )
        )
    layout(content.width + 2 * pad, content.height) { content.place(pad, 0) }
}
