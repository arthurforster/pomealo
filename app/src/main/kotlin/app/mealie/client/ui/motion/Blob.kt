package app.mealie.client.ui.motion

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val LIQUID =
    """
uniform float2 size; uniform float time;
layout(color) uniform half4 a; layout(color) uniform half4 b; layout(color) uniform half4 c;
half4 main(float2 p) {
  float2 q = p / size * 2.0 - 1.0;
  float2 u = q * 0.85;
  u.x += 0.42 * sin(1.6 * u.y + time * 0.9);
  u.y += 0.42 * cos(1.5 * u.x + time * 0.7);
  u.x += 0.20 * sin(2.6 * u.y - time * 0.6);
  float m = 0.5 + 0.5 * sin(1.5 * u.x + 1.2 * u.y + time * 0.35);
  float n = 0.5 + 0.5 * cos(1.7 * u.x - 1.4 * u.y);
  half4 col = mix(a, b, smoothstep(0.0, 1.0, m));
  col = mix(col, c, smoothstep(0.35, 1.0, n) * 0.8);
  float d = length(q);
  float shine = smoothstep(0.9, 0.0, length(q - float2(-0.35, -0.45)));
  float rim = smoothstep(0.62, 1.0, d);
  return mix(col, half4(1.0), shine * 0.42 + rim * 0.30);
}"""

/** Fließender Farbverlauf: AGSL auf der GPU ab Android 13, davor ein wandernder Verlauf. */
class FlowBrush(private val a: Color, private val b: Color, private val c: Color) {
    private val shader: Any? = if (Build.VERSION.SDK_INT >= 33) make() else null

    @RequiresApi(33)
    private fun make() =
        RuntimeShader(LIQUID).apply {
            setColorUniform("a", a.toArgb())
            setColorUniform("b", b.toArgb())
            setColorUniform("c", c.toArgb())
        }

    fun at(time: Float, w: Float, h: Float): Brush {
        if (Build.VERSION.SDK_INT >= 33) {
            (shader as RuntimeShader).run {
                setFloatUniform("size", w, h)
                setFloatUniform("time", time)
                return ShaderBrush(this)
            }
        }
        val k = sin(time * 0.6f) * 0.3f
        return Brush.linearGradient(listOf(a, b, c), Offset(w * k, 0f), Offset(w * (1f - k), h))
    }
}

/** Farben der KI: Blau, Violett, Pfirsich. */
private val Aurora = Triple(Color(0xFF3F8CFF), Color(0xFFA56BFF), Color(0xFFFF8F6B))

/**
 * Lichtkugel der KI: ein weich atmender Tropfen aus fließendem Licht mit Schein. Kein Morphing
 * zwischen festen Formen, sondern überlagerte Wellen – dadurch wiederholt sich nie dieselbe
 * Bewegung.
 */
@Composable
fun LightOrb(modifier: Modifier = Modifier, running: Boolean = true) {
    var time by remember { mutableFloatStateOf(0f) }
    val brush = remember { FlowBrush(Aurora.first, Aurora.second, Aurora.third) }
    val path = remember { Path() }
    LaunchedEffect(running) {
        val start = withFrameNanos { it } - (time * 1e9f).toLong()
        while (running) withFrameNanos { time = (it - start) / 1e9f }
    }
    Canvas(modifier) {
        val s = size.minDimension
        val r = s * 0.34f
        val t = time
        val breath = 1f + 0.035f * sin(t * 1.9f)
        drawCircle(
            Brush.radialGradient(
                listOf(
                    Aurora.second.copy(alpha = 0.34f),
                    Aurora.first.copy(alpha = 0.14f),
                    Color.Transparent,
                ),
                center,
                s * 0.5f * breath,
            ),
            s * 0.5f,
        )
        path.rewind()
        val n = 72
        for (i in 0..n) {
            val a = i / n.toFloat() * 2f * PI.toFloat()
            val w =
                1f +
                    0.045f * sin(2f * a + t * 1.3f) +
                    0.035f * sin(3f * a - t * 1.7f) +
                    0.018f * sin(5f * a + t * 2.3f)
            val q = r * w * breath
            val x = center.x + cos(a) * q
            val y = center.y + sin(a) * q
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, brush.at(t, size.width, size.height))
        drawPath(path, Color.White.copy(alpha = 0.35f), style = Stroke(1.dp.toPx()))
    }
}

/**
 * Ladeanzeige: ein Lichtpunkt zieht einen Schweif hinter sich her. Mit [progress] füllt sich der
 * Ring stattdessen von Hand.
 */
@Composable
fun Spinner(
    modifier: Modifier = Modifier,
    color: Color,
    width: Dp = 2.6.dp,
    progress: (() -> Float)? = null,
) {
    var turn by remember { mutableFloatStateOf(0f) }
    if (progress == null)
        LaunchedEffect(Unit) {
            val start = withFrameNanos { it }
            while (true) withFrameNanos { turn = ((it - start) / 1e9f * 400f) % 360f }
        }
    val tail =
        remember(color) {
            Brush.sweepGradient(0f to color.copy(alpha = 0f), 0.78f to color, 1f to color)
        }
    Canvas(modifier) {
        val w = width.toPx()
        val r = size.minDimension / 2 - w / 2
        val o = Offset(center.x - r, center.y - r)
        val a = androidx.compose.ui.geometry.Size(r * 2, r * 2)
        if (progress != null)
            drawArc(
                color,
                -90f,
                300f * progress().coerceIn(0f, 1f),
                false,
                o,
                a,
                style = Stroke(w, cap = StrokeCap.Round),
            )
        else
            rotate(turn) {
                drawArc(tail, 8f, 272f, false, o, a, style = Stroke(w))
                val e = 280f / 180f * PI.toFloat()
                drawCircle(color, w * 0.5f, Offset(center.x + cos(e) * r, center.y + sin(e) * r))
            }
    }
}
