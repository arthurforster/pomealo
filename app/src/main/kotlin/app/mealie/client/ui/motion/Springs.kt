package app.mealie.client.ui.motion

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * The app's vocabulary of motion. Everything is a spring: springs take over the current speed when
 * someone interferes halfway, so they can be interrupted at any time. ANIMATIONS.md explains when
 * to use which.
 */
object Springs {
    /** Direct response to the finger. */
    fun <T> snappy() = spring<T>(0.80f, 900f)

    /** Default for position and size. */
    fun <T> smooth() = spring<T>(0.86f, 380f)

    /** Reward: visibly overshoots. */
    fun <T> bouncy() = spring<T>(0.52f, 420f)

    /** Large areas, no overshoot. */
    fun <T> calm() = spring<T>(Spring.DampingRatioNoBouncy, 260f)

    /** Opacity and colour: never overshoot. */
    fun <T> fade() = spring<T>(Spring.DampingRatioNoBouncy, 700f)

    /** [smooth] for sliding whole pixels. */
    val offset = spring(0.86f, 380f, IntOffset(1, 1))
    /** Containers that change their size. */
    val size = spring(0.88f, 420f, IntSize(1, 1))
    private val rect = spring(0.84f, 340f, Rect(Offset(0.5f, 0.5f), Size(0.5f, 0.5f)))
    /** A card that becomes a page. */
    val shared = BoundsTransform { _, _ -> rect }
}

fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
