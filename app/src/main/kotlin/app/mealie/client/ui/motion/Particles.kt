package app.mealie.client.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Small ring of sparks, for example around the heart. [t] runs from 0 to 1. */
fun DrawScope.drawBurst(t: Float, colors: List<Color>, radius: Float) {
    if (t <= 0f || t >= 1f) return
    val c = center
    val out = 1f - exp(-4.5f * t)
    repeat(12) { i ->
        val a = i / 12f * 2f * PI.toFloat() + if (i % 2 == 0) 0f else 0.16f
        val r = radius * (0.35f + out * if (i % 2 == 0) 0.9f else 0.62f)
        val dot = radius * (if (i % 2 == 0) 0.105f else 0.07f) * (1f - t)
        drawCircle(
            colors[i % colors.size],
            dot.coerceAtLeast(0f),
            c + Offset(cos(a) * r, sin(a) * r),
        )
    }
}

private class Bit(
    val x: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val spin: Float,
    val flip: Float,
    val color: Int,
    val kind: Int,
    val delay: Float,
)

/**
 * Confetti from two cannons, one on each side. Every position is a pure function of time, so there
 * is no particle state to update per frame. Each increase of [trigger] fires once.
 */
@Composable
fun Confetti(trigger: Int, colors: List<Color>, modifier: Modifier = Modifier, count: Int = 130) {
    val time = remember { Animatable(1f) }
    val bits =
        remember(trigger) {
            val r = Random(trigger * 31 + 7)
            List(count) { i ->
                val left = i % 2 == 0
                Bit(
                    x = if (left) -0.02f else 1.02f,
                    vx = (if (left) 1 else -1) * (0.25f + r.nextFloat() * 0.95f),
                    vy = -(0.95f + r.nextFloat() * 1.05f),
                    size = 7f + r.nextFloat() * 8f,
                    spin = (r.nextFloat() - 0.5f) * 900f,
                    flip = 5f + r.nextFloat() * 9f,
                    color = r.nextInt(colors.size),
                    kind = r.nextInt(3),
                    delay = r.nextFloat() * 0.09f,
                )
            }
        }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            time.snapTo(0f)
            time.animateTo(1f, tween(3400, easing = LinearEasing))
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val g = time.value
        if (g >= 1f) return@Canvas
        val dp = density
        bits.forEach { b ->
            val t = ((g - b.delay) * 3.4f)
            if (t <= 0f) return@forEach
            val drag = (1f - exp(-1.35f * t)) / 1.35f
            val x = (b.x + b.vx * drag * 0.8f + 0.018f * sin(t * b.flip)) * size.width
            val y = size.height * (0.72f + b.vy * drag * 0.85f + 0.21f * t * t)
            if (y > size.height + 40f) return@forEach
            val alpha = ((1f - g) * 5f).coerceIn(0f, 1f)
            val p = Offset(x, y)
            val s = b.size * dp
            val col = colors[b.color].copy(alpha = alpha)
            rotate(b.spin * t, p) {
                scale(1f, abs(cos(t * b.flip)).coerceAtLeast(0.12f), p) {
                    when (b.kind) {
                        0 ->
                            drawRoundRect(
                                col,
                                p - Offset(s / 2, s / 3.4f),
                                Size(s, s / 1.7f),
                                CornerRadius(s / 6),
                            )
                        1 -> drawCircle(col, s / 2.6f, p)
                        else ->
                            drawRoundRect(
                                col,
                                p - Offset(s / 6, s / 1.6f),
                                Size(s / 3f, s * 1.25f),
                                CornerRadius(s / 6),
                            )
                    }
                }
            }
        }
    }
}
