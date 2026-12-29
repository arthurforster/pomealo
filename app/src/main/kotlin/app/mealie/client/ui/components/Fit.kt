package app.mealie.client.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

/**
 * Verkleinert eine Zeile, die sonst nicht hineinpasst, höchstens bis auf [least]. Erst danach kürzt
 * sie der Text selbst.
 */
fun Modifier.shrink(least: Float = 0.72f) = layout { m, c ->
    val room = c.maxWidth
    val p =
        m.measure(
            if (c.hasBoundedWidth) Constraints(c.minWidth, (room / least).toInt(), 0, c.maxHeight)
            else c
        )
    val k = if (p.width > room) room / p.width.toFloat() else 1f
    val h = p.height.coerceIn(c.minHeight, c.maxHeight)
    layout((p.width * k).roundToInt().coerceAtMost(room), h) {
        p.placeWithLayer(0, (h - p.height) / 2) {
            scaleX = k
            scaleY = k
            transformOrigin = TransformOrigin(0f, 0.5f)
        }
    }
}

/** Seitlicher Abstand [rest], der bei langem Inhalt bis auf [least] nachgibt. */
fun Modifier.sides(rest: Dp, least: Dp) = layout { m, c ->
    val need = m.maxIntrinsicWidth(c.maxHeight)
    val pad =
        if (c.hasBoundedWidth)
            ((c.maxWidth - need) / 2).coerceIn(least.roundToPx(), rest.roundToPx())
        else rest.roundToPx()
    val p =
        m.measure(
            c.copy(
                minWidth = (c.minWidth - 2 * pad).coerceAtLeast(0),
                maxWidth =
                    if (c.hasBoundedWidth) (c.maxWidth - 2 * pad).coerceAtLeast(0) else c.maxWidth,
            )
        )
    layout(p.width + 2 * pad, p.height) { p.place(pad, 0) }
}
