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
 * Das Bewegungsvokabular der App. Alles sind Federn: Sie übernehmen die aktuelle Geschwindigkeit,
 * wenn man mitten in der Bewegung eingreift, und lassen sich deshalb jederzeit unterbrechen.
 */
object Springs {
    /** Direkte Antwort auf den Finger. */
    fun <T> snappy() = spring<T>(0.80f, 900f)

    /** Standard für Positionen und Größen. */
    fun <T> smooth() = spring<T>(0.86f, 380f)

    /** Belohnung: schwingt sichtbar nach. */
    fun <T> bouncy() = spring<T>(0.52f, 420f)

    /** Große Flächen, ohne Überschwingen. */
    fun <T> calm() = spring<T>(Spring.DampingRatioNoBouncy, 260f)

    /** Deckkraft und Farbe: nie überschwingen. */
    fun <T> fade() = spring<T>(Spring.DampingRatioNoBouncy, 700f)

    val offset = spring(0.86f, 380f, IntOffset(1, 1))
    val size = spring(0.88f, 420f, IntSize(1, 1))
    private val rect = spring(0.84f, 340f, Rect(Offset(0.5f, 0.5f), Size(0.5f, 0.5f)))
    val shared = BoundsTransform { _, _ -> rect }
}

fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
