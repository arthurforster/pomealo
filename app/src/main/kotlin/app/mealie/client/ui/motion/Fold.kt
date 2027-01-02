package app.mealie.client.ui.motion

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntOffset
import kotlin.math.acos
import kotlin.math.roundToInt

/** How dark the crease gets. */
private const val SHADE = 0.16f

/** From this far away the tilt hardly narrows the halves, so that they stay joined at the crease. */
private const val DISTANCE = 30f

/** Share of the height below which the folded rest fades out. */
private const val REST = 0.15f

/**
 * Folds the content shut like a sheet of paper with a crease across the middle: both halves tilt
 * until they lie on top of each other, the width stays. [open] is the share of the height that is
 * left and is only read while laying out and drawing.
 */
@Composable
fun Modifier.fold(open: () -> Float): Modifier {
    val sheet = rememberGraphicsLayer()
    val upper = rememberGraphicsLayer()
    val lower = rememberGraphicsLayer()
    return layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val height = (placeable.height * open().coerceIn(0f, 1f)).roundToInt()
            layout(placeable.width, height) { placeable.place(0, 0) }
        }
        .drawWithContent {
            val left = open().coerceIn(0f, 1f)
            if (left == 1f) {
                drawContent()
                return@drawWithContent
            }
            sheet.record { this@drawWithContent.drawContent() }
            val middle = size.height / 2
            val dark = Color.Black.copy(alpha = SHADE * (1f - left))
            val tilt = Math.toDegrees(acos(left.toDouble())).toFloat()

            fun half(layer: GraphicsLayer, top: Float, bottom: Float, hinge: Float, angle: Float) {
                layer.record {
                    clipRect(top = top, bottom = bottom) {
                        drawLayer(sheet)
                        drawRect(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, dark),
                                startY = hinge,
                                endY = middle,
                            )
                        )
                    }
                }
                layer.pivotOffset = Offset(size.width / 2, hinge)
                layer.cameraDistance = DISTANCE
                layer.rotationX = angle
                layer.alpha = (left / REST).coerceAtMost(1f)
                // The lower edge moves up with everything below it.
                val up = if (hinge == 0f) 0f else size.height * (1f - left)
                layer.topLeft = IntOffset(0, -up.roundToInt())
                drawLayer(layer)
            }
            half(upper, 0f, middle, 0f, -tilt)
            half(lower, middle, size.height, size.height, tilt)
        }
}
