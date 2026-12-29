package app.mealie.client.ui.motion

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope

/**
 * Oberer Rand einer Seite mit großem Foto.
 *
 * Beginnt der Finger ganz oben und zieht nach unten, schließt sich die Seite: [pull] folgt dem
 * Finger, und dieselbe Zurück-Animation wie bei der Wischgeste läuft im gleichen Maß mit. Loslassen
 * vollendet sie oder nimmt sie zurück. Läuft die Liste dagegen erst unterwegs oben an, per Finger
 * oder mit Schwung, dehnt sich nur das Foto ([value]).
 */
class Stretch(
    private val extent: Float,
    private val atTop: () -> Boolean,
    private val back: DirectNavigationEventInput,
    private val onThreshold: () -> Unit,
) : NestedScrollConnection {
    var value by mutableFloatStateOf(0f)
        private set

    var pull by mutableFloatStateOf(0f)
        private set

    private var settle: Job? = null
    private var dragging = false
    private var armed = false
    private var closing = false
    private var past = false

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput) {
            settle?.cancel()
            if (!dragging) {
                dragging = true
                armed = value == 0f && atTop()
            }
        }
        val dy = available.y
        if (dy >= 0f) return Offset.Zero
        if (pull > 0f) {
            val use = maxOf(dy, -pull)
            drag(pull + use)
            return Offset(0f, use)
        }
        if (closing) {
            closing = false
            back.backCancelled()
        }
        if (value > 0f) {
            val use = maxOf(dy, -value)
            value += use
            return Offset(0f, use)
        }
        return Offset.Zero
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
        if (armed) drag(pull + available.y)
        else value += available.y * 0.5f / (1f + value / (extent * 0.35f))
        return Offset(0f, available.y)
    }

    private fun drag(to: Float) {
        pull = to.coerceAtLeast(0f)
        if (!closing && pull > 0f) {
            closing = true
            past = false
            back.backStarted(NavigationEvent(progress = 0f))
        }
        // Die Federn der Animation starten quadratisch; die Wurzel macht daraus wieder eine
        // Bewegung im Takt des Fingers.
        if (closing)
            back.backProgressed(
                NavigationEvent(progress = 0.115f * sqrt((pull / extent).coerceIn(0f, 1f)))
            )
        val now = pull > extent * THRESHOLD
        if (now != past) {
            past = now
            onThreshold()
        }
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        dragging = false
        if (closing) {
            closing = false
            val v = available.y
            if ((pull > extent * THRESHOLD && v > -500f) || (v > 1800f && pull > 0f)) {
                back.backCompleted()
                // Nicht zurückfedern: Von hier aus fliegt die Seite auf ihre Karte, der Schwung
                // läuft nur noch aus.
                val push = v.coerceIn(0f, 2500f)
                spring(pull, push, pull + push * 0.06f) { x, _ ->
                    pull = x
                    true
                }
            } else {
                back.backCancelled()
                spring(pull, v.coerceIn(-4000f, 2500f)) { x, _ ->
                    pull = x
                    true
                }
            }
            return available
        }
        return if (value > 0f) Velocity(0f, available.y - release(available.y)) else Velocity.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (available.y < 60f) return Velocity.Zero
        release(available.y)
        return Velocity(0f, available.y)
    }

    /**
     * Federt zurück. Kommt der Inhalt mit Schwung nach oben an, gehört der Rest davon wieder der
     * Liste.
     */
    private suspend fun release(velocity: Float): Float {
        var rest = 0f
        val max = extent * 0.24f * sqrt(STIFFNESS) * Math.E.toFloat()
        spring(value, velocity.coerceAtMost(max)) { x, v ->
            value = x
            if (x <= 0f && v < 0f) {
                rest = v
                false
            } else true
        }
        return rest
    }

    private suspend fun spring(
        from: Float,
        velocity: Float,
        to: Float = 0f,
        step: (Float, Float) -> Boolean,
    ) {
        try {
            coroutineScope {
                settle = coroutineContext[Job]
                AnimationState(from, velocity).animateTo(to, spring(1f, STIFFNESS, 0.4f)) {
                    if (!step(value.coerceAtLeast(0f), this.velocity)) cancelAnimation()
                }
            }
        } catch (e: CancellationException) {
            // Ein neuer Finger hat die Bewegung gefangen: Alles bleibt genau dort stehen.
            if (settle?.isCancelled != true) throw e
        } finally {
            settle = null
        }
    }

    private companion object {
        const val STIFFNESS = 210f
        const val THRESHOLD = 0.24f
    }
}
