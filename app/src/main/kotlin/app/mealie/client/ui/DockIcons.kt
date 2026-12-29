package app.mealie.client.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.util.lerp

private const val LINE = 1.7f
private val Pen = Stroke(LINE, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

private val Book =
    path(
        "M20.001 19A2 2 0 0 0 22 17V5a2 2 0 0 0-1.999-2L16 3.002A5 5 0 0 0 12 5a5 5 0 0 0-4-2H4a2 2 0 0 0-2 2v12a2 2 0 0 0 1.999 2H8a5 5 0 0 1 4 2 5 5 0 0 1 4-2z"
    )
private val Page =
    path("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
private val Basket =
    path(
        "M4.1 9.5h15.8a1.6 1.6 0 0 1 1.57 1.91l-1.42 7.1A3.1 3.1 0 0 1 17 21H7a3.1 3.1 0 0 1-3.04-2.49l-1.42-7.1A1.6 1.6 0 0 1 4.1 9.5z"
    )
private val Shoulders = path("M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2")

/**
 * The icons of the dock. Outline and filled shape are the same drawing: [lit] fills it, and inner
 * lines turn into cut-outs in the colour [paper]. [kick] is a brief swing around 0 that gently
 * moves the parts.
 */
@Composable
fun TabIcon(
    tab: Tab,
    lit: () -> Float,
    kick: () -> Float,
    tint: () -> Color,
    paper: Color,
    modifier: Modifier = Modifier,
) =
    Canvas(modifier) {
        val l = lit().coerceIn(0f, 1f)
        val k = kick()
        val ink = tint()
        val cut = lerp(ink, paper, l)
        scale(size.width / 24f, size.height / 24f, Offset.Zero) {
            when (tab) {
                // The book closes a little and opens again.
                Tab.Recipes ->
                    translate(top = -0.5f * k) {
                        scale(1f - 0.15f * k, 1f, Offset(12f, 12f)) { shape(Book, ink, l) }
                        line(12f, lerp(5f, 6.6f, l), 12f, lerp(21f, 19.2f, l), cut)
                    }
                // The rings hop, the days follow.
                Tab.Plan -> {
                    shape(Page, ink, l)
                    line(lerp(3f, 6f, l), 9f, lerp(21f, 18f, l), 9f, cut)
                    for (y in 0..1) for (x in -1..1) drawCircle(
                        cut,
                        LINE / 2 * (1.1f + 0.35f * k),
                        Offset(12f + x * 4f * (1f + 0.14f * k), 13f + y * 4f + 0.5f * k),
                    )
                    translate(top = -1.5f * k) {
                        line(8f, 2f, 8f, 5f, ink)
                        line(16f, 2f, 16f, 5f, ink)
                    }
                }
                // The basket bends its knees, the handles swing apart.
                Tab.Shopping -> {
                    scale(1f + 0.03f * k, 1f - 0.09f * k, Offset(12f, 21f)) {
                        shape(Basket, ink, l)
                        line(9.3f, 13.5f, 9.3f, 17f, cut)
                        line(14.7f, 13.5f, 14.7f, 17f, cut)
                    }
                    translate(top = 1f * k) {
                        rotate(-15f * k, Offset(7f, 9.5f)) { line(7f, 9.5f, 10f, 3.5f, ink) }
                        rotate(15f * k, Offset(17f, 9.5f)) { line(17f, 9.5f, 14f, 3.5f, ink) }
                    }
                }
                // A short nod.
                Tab.More -> {
                    scale(1f + 0.05f * k, 1f - 0.10f * k, Offset(12f, 21f)) {
                        shape(Shoulders, ink, l, close = true)
                    }
                    translate(top = 1.3f * k) {
                        if (l > 0f) drawCircle(ink, 4f, Offset(12f, 7f), alpha = l)
                        drawCircle(ink, 4f, Offset(12f, 7f), style = Pen)
                    }
                }
            }
        }
    }

/** Outline of [p], filled by [lit]. [close] adds the bottom edge that an open path lacks. */
private fun DrawScope.shape(p: Path, ink: Color, lit: Float, close: Boolean = false) {
    if (lit > 0f) {
        drawPath(p, ink, alpha = lit)
        if (close)
            drawLine(ink, Offset(5f, 21f), Offset(19f, 21f), LINE, StrokeCap.Round, alpha = lit)
    }
    drawPath(p, ink, style = Pen)
}

private fun DrawScope.line(x: Float, y: Float, x2: Float, y2: Float, c: Color) =
    drawLine(c, Offset(x, y), Offset(x2, y2), LINE, StrokeCap.Round)
