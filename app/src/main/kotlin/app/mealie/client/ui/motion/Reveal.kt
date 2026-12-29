package app.mealie.client.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Merkt sich, welche Elemente schon aufgetreten sind – beim Zurückscrollen wird nichts wiederholt.
 */
class Entrance {
    private val seen = HashSet<Any>()

    fun first(key: Any) = seen.add(key)
}

/** Gestaffelter Auftritt: hebt sich an, wächst minimal und blendet ein. Nur Draw-Phase. */
fun Modifier.enter(entrance: Entrance, key: Any, index: Int, rise: Dp = 36.dp): Modifier =
    composed {
        val run = remember(key) { entrance.first(key) && index < 14 }
        val p = remember(key) { Animatable(if (run) 0f else 1f) }
        LaunchedEffect(key) {
            if (run) {
                delay(index * 38L)
                p.animateTo(1f, Springs.smooth())
            }
        }
        graphicsLayer {
            val v = p.value
            if (v != 1f) {
                alpha = v.coerceIn(0f, 1f)
                translationY = (1f - v) * rise.toPx()
                val s = 0.94f + 0.06f * v
                scaleX = s
                scaleY = s
            }
        }
    }

/**
 * Lichtschein für Platzhalter; alle Platzhalter teilen sich eine Bewegung über die
 * Bildschirmposition.
 */
@Composable
fun Modifier.shimmer(base: Color, light: Color): Modifier {
    val t =
        rememberInfiniteTransition(label = "shimmer")
            .animateFloat(
                0f,
                1f,
                infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
                label = "s",
            )
    return drawWithCache {
        onDrawBehind {
            val w = size.width * 1.6f
            val x = -w + (size.width + w) * t.value
            drawRect(base)
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, light, Color.Transparent),
                    Offset(x, 0f),
                    Offset(x + w * 0.6f, size.height * 0.5f),
                )
            )
        }
    }
}
