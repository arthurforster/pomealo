package app.mealie.client.ui.motion

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.tan
import kotlinx.coroutines.flow.first

/**
 * Oberfläche einer Flüssigkeit als gedämpftes Pendel: Sie folgt der Schwerkraft des Geräts und
 * schwappt nach, wenn man wischt ([kick]) oder das Handy kippt.
 */
@Stable
class SloshState {
    var angle by mutableFloatStateOf(0f)
        private set

    var energy by mutableFloatStateOf(0f)
        private set

    var phase by mutableFloatStateOf(0f)
        private set

    /**
     * Beruhigt sich die Oberfläche, hört die Rechnung ganz auf – ein stehender Timer kostet so
     * keinen Akku.
     */
    internal var awake by mutableStateOf(true)
    private var velocity = 0f
    private var calm = 0f

    var gravity = 0f
        set(v) {
            if (abs(v - angle) > 0.035f) {
                awake = true
                calm = 0f
            }
            field = v
        }

    fun kick(v: Float) {
        velocity = (velocity + v).coerceIn(-9f, 9f)
        if (abs(v) > 0.01f) {
            awake = true
            calm = 0f
        }
    }

    fun step(dt: Float) {
        val target = gravity.coerceIn(-0.9f, 0.9f)
        velocity += ((target - angle) * 62f - velocity * 2.6f) * dt
        angle = (angle + velocity * dt).coerceIn(-1.1f, 1.1f)
        energy += ((abs(velocity) * 0.5f).coerceAtMost(1f) - energy) * (dt * 3f).coerceAtMost(1f)
        phase = (phase + dt * (1.7f + energy * 5f)) % (2f * PI.toFloat())
        calm = if (energy < 0.02f) calm + dt else 0f
        if (calm > 1.2f) awake = false
    }
}

@Composable
fun rememberSlosh(active: Boolean): SloshState {
    val s = remember { SloshState() }
    val ctx = LocalContext.current
    DisposableEffect(active) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor =
            sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val l =
            object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) {
                    val (x, y) = e.values
                    // Flach auf dem Tisch gibt es keine sinnvolle Neigung.
                    s.gravity = if (abs(x) + abs(y) < 2f) 0f else atan2(x, y.coerceAtLeast(1f))
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
        if (active && sensor != null)
            sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(l) }
    }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            snapshotFlow { s.awake }.first { it }
            var last = withFrameNanos { it }
            while (s.awake) withFrameNanos { now ->
                s.step(((now - last) / 1e9f).coerceIn(0.001f, 0.032f))
                last = now
            }
        }
    }
    return s
}

/** Runder Topf von oben: Füllstand = verbleibende Zeit. */
@Composable
fun LiquidDial(
    level: () -> Float,
    slosh: SloshState,
    color: Color,
    track: Color,
    modifier: Modifier = Modifier,
    stroke: Float = 10f,
) {
    val back = remember { Path() }
    val front = remember { Path() }
    val clip = remember { Path() }
    Canvas(modifier) {
        val w = stroke * density
        val r = size.minDimension / 2 - w / 2
        val c = center
        val lv = level().coerceIn(0f, 1f)
        val inner = r - w * 1.15f
        drawCircle(track, r, c, style = Stroke(w))
        if (lv > 0f) {
            drawArc(
                color,
                -90f,
                360f * lv,
                false,
                Offset(c.x - r, c.y - r),
                androidx.compose.ui.geometry.Size(r * 2, r * 2),
                style = Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            )
        }
        clip.rewind()
        clip.addOval(androidx.compose.ui.geometry.Rect(c, inner))
        clipPath(clip) {
            val top = c.y + inner - 2 * inner * lv
            wave(
                back,
                c,
                inner,
                top - 3 * density,
                slosh.angle * 0.8f,
                slosh.phase + 1.9f,
                slosh.energy,
                density,
            )
            drawPath(back, color.copy(alpha = 0.20f))
            wave(front, c, inner, top, slosh.angle, slosh.phase, slosh.energy, density)
            drawPath(front, color.copy(alpha = 0.34f))
        }
    }
}

private fun wave(
    p: Path,
    c: Offset,
    r: Float,
    top: Float,
    angle: Float,
    phase: Float,
    energy: Float,
    d: Float,
) {
    val slope = tan(angle * 0.62f)
    val amp = (1.3f + energy * 7.5f) * d
    p.rewind()
    val n = 26
    for (i in 0..n) {
        val x = c.x - r + 2 * r * i / n
        val y = top + (x - c.x) * slope + sin(phase + i / n.toFloat() * 2.3f * PI.toFloat()) * amp
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.lineTo(c.x + r, c.y + r * 2.4f)
    p.lineTo(c.x - r, c.y + r * 2.4f)
    p.close()
}
