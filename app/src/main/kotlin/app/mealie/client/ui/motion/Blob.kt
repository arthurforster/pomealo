package app.mealie.client.ui.motion

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.graphics.shapes.Morph
import kotlinx.coroutines.delay

private const val LIQUID = """
uniform float2 size; uniform float time;
layout(color) uniform half4 a; layout(color) uniform half4 b; layout(color) uniform half4 c;
half4 main(float2 p) {
  float2 u = p / size * 2.4 - 1.2;
  for (float i = 1.0; i < 4.0; i++) {
    u.x += 0.45 / i * sin(i * 2.1 * u.y + time * 0.9);
    u.y += 0.45 / i * cos(i * 1.7 * u.x + time * 0.7);
  }
  float m = 0.5 + 0.5 * sin(u.x + u.y);
  float n = 0.5 + 0.5 * cos(u.x * 1.3 - u.y);
  half4 col = mix(a, b, smoothstep(0.15, 0.9, m));
  return mix(col, c, smoothstep(0.45, 1.0, n) * 0.75);
}"""

/** Fließender Farbverlauf: AGSL auf der GPU ab Android 13, davor ein drehender Verlauf. */
class FlowBrush(private val a: Color, private val b: Color, private val c: Color) {
    private val shader: Any? = if (Build.VERSION.SDK_INT >= 33) make() else null

    @RequiresApi(33) private fun make() = RuntimeShader(LIQUID).apply {
        setColorUniform("a", a.toArgb()); setColorUniform("b", b.toArgb()); setColorUniform("c", c.toArgb())
    }

    fun at(time: Float, w: Float, h: Float): Brush {
        if (Build.VERSION.SDK_INT >= 33) {
            (shader as RuntimeShader).run { setFloatUniform("size", w, h); setFloatUniform("time", time); return ShaderBrush(this) }
        }
        val k = kotlin.math.sin(time * 0.6f) * 0.3f
        return Brush.linearGradient(listOf(a, b, c), Offset(w * k, 0f), Offset(w * (1f - k), h))
    }
}

private val sequence by lazy {
    with(MaterialShapes) { listOf(Cookie9Sided, SoftBurst, Clover4Leaf, Pentagon, Cookie12Sided, Flower, Sunny, Cookie4Sided) }
}
private val morphs by lazy { sequence.indices.map { Morph(sequence[it], sequence[(it + 1) % sequence.size]) } }

/** Der „Teig" der KI: eine Form, die sich ständig weiterknetet. [energy] lässt sie stärker atmen. */
@Composable
fun DoughBlob(colors: Triple<Color, Color, Color>, modifier: Modifier = Modifier, running: Boolean = true, pace: Long = 780) {
    val morph = remember { Animatable(0f) }
    var index by remember { mutableIntStateOf(0) }
    var time by remember { mutableFloatStateOf(0f) }
    val spin = remember { Animatable(0f) }
    val brush = remember(colors) { FlowBrush(colors.first, colors.second, colors.third) }
    val path = remember { Path() }
    val matrix = remember { Matrix() }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (true) {
            delay(pace / 3)
            morph.animateTo(1f, Springs.bouncy())
            index = (index + 1) % morphs.size; morph.snapTo(0f)
        }
    }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (true) { spin.animateTo(spin.value + 45f, Springs.bouncy()); delay(pace / 3) }
    }
    LaunchedEffect(running) {
        val start = withFrameNanos { it } - (time * 1e9f).toLong()
        while (running) withFrameNanos { time = (it - start) / 1e9f }
    }
    Canvas(modifier) {
        val m = morphs[index]
        val p = m.toPath(morph.value, path)
        val s = size.minDimension
        matrix.reset()
        matrix.translate(center.x, center.y)
        matrix.rotateZ(spin.value + time * 14f)
        matrix.scale(s, s)
        matrix.translate(-0.5f, -0.5f)
        p.transform(matrix)
        drawPath(p, brush.at(time, size.width, size.height))
    }
}
