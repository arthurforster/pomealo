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
import androidx.compose.ui.geometry.Size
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

/** Flowing colours: an AGSL shader from Android 13 on, a drifting linear gradient before that. */
class FlowBrush(private val a: Color, private val b: Color, private val c: Color) {
    private val shader: Any? = if (Build.VERSION.SDK_INT >= 33) make() else null

    @RequiresApi(33)
    private fun make() =
        RuntimeShader(LIQUID).apply {
            setColorUniform("a", a.toArgb())
            setColorUniform("b", b.toArgb())
            setColorUniform("c", c.toArgb())
        }

    fun at(time: Float, width: Float, height: Float): Brush {
        if (Build.VERSION.SDK_INT >= 33) {
            (shader as RuntimeShader).run {
                setFloatUniform("size", width, height)
                setFloatUniform("time", time)
                return ShaderBrush(this)
            }
        }
        val drift = sin(time * 0.6f) * 0.3f
        return Brush.linearGradient(
            listOf(a, b, c),
            Offset(width * drift, 0f),
            Offset(width * (1f - drift), height),
        )
    }
}

/** The colours of everything AI: blue, violet, peach. */
private val Aurora = Triple(Color(0xFF3F8CFF), Color(0xFFA56BFF), Color(0xFFFF8F6B))

private const val ORB_POINTS = 72

/**
 * The orb shown while the AI works: a softly breathing drop of flowing light with a halo. It does
 * not morph between fixed shapes but overlays several waves, so the motion never visibly repeats.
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
        val extent = size.minDimension
        val t = time
        val radius = extent * 0.34f
        val breath = 1f + 0.035f * sin(t * 1.9f)
        drawCircle(
            Brush.radialGradient(
                listOf(
                    Aurora.second.copy(alpha = 0.34f),
                    Aurora.first.copy(alpha = 0.14f),
                    Color.Transparent,
                ),
                center,
                extent * 0.5f * breath,
            ),
            extent * 0.5f,
        )
        path.rewind()
        for (i in 0..ORB_POINTS) {
            val a = i / ORB_POINTS.toFloat() * 2f * PI.toFloat()
            val wave =
                1f +
                    0.045f * sin(2f * a + t * 1.3f) +
                    0.035f * sin(3f * a - t * 1.7f) +
                    0.018f * sin(5f * a + t * 2.3f)
            val q = radius * wave * breath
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
 * Loading indicator: a point of light drags a tail behind it. With [progress] the ring does not
 * turn but fills up to that value.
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
        val corner = Offset(center.x - r, center.y - r)
        val box = Size(r * 2, r * 2)
        if (progress != null)
            drawArc(
                color,
                -90f,
                300f * progress().coerceIn(0f, 1f),
                false,
                corner,
                box,
                style = Stroke(w, cap = StrokeCap.Round),
            )
        else
            rotate(turn) {
                drawArc(tail, 8f, 272f, false, corner, box, style = Stroke(w))
                val head = 280f / 180f * PI.toFloat()
                drawCircle(
                    color,
                    w * 0.5f,
                    Offset(center.x + cos(head) * r, center.y + sin(head) * r),
                )
            }
    }
}
