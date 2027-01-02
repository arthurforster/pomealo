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
 * Upper edge of a page with a large photo.
 *
 * If the finger starts at the very top and drags down, the page closes: [pull] follows the finger,
 * and the same animation as for the system's back gesture runs along to the same degree. Letting go
 * completes it or takes it back. If the list only reaches the top on the way, by finger or by
 * momentum, just the photo stretches ([value]).
 */
class Stretch(
    private val extent: Float,
    private val atTop: () -> Boolean,
    /** Whether the page is the one on top. On its way out, a finger no longer moves it. */
    private val onTop: () -> Boolean,
    private val back: DirectNavigationEventInput,
) : NestedScrollConnection {
    var value by mutableFloatStateOf(0f)
        private set

    var pull by mutableFloatStateOf(0f)
        private set

    private var settle: Job? = null
    private var dragging = false

    /** The finger started at the very top, so this drag may close the page. */
    private var armed = false

    /** The back animation is running along with the finger. */
    private var closing = false

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (pull > 0f && !onTop()) return available
        if (source == NestedScrollSource.UserInput) {
            settle?.cancel()
            if (!dragging) {
                dragging = true
                armed = value == 0f && atTop() && onTop()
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
            back.backStarted(NavigationEvent(progress = 0f))
        }
        // The springs of the back animation start off quadratically; the square root turns that
        // back
        // into a motion in step with the finger.
        if (closing)
            back.backProgressed(
                NavigationEvent(progress = 0.115f * sqrt((pull / extent).coerceIn(0f, 1f)))
            )
    }

    /**
     * Ends a pull whose page goes away under the finger. A back gesture that never ends would block
     * every later one in the whole app.
     */
    fun abandon() {
        if (closing) back.backCancelled()
        closing = false
        dragging = false
        armed = false
    }

    /** Brings a page back that was opened again while it was still closing. */
    suspend fun restore() {
        if (pull > 0f && !dragging)
            spring(pull, 0f) { x, _ ->
                pull = x
                true
            }
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        dragging = false
        if (closing) {
            closing = false
            val v = available.y
            if ((pull > extent * THRESHOLD && v > -500f) || (v > 1800f && pull > 0f)) {
                back.backCompleted()
                // No springing back: from here the page flies onto its card, the momentum just runs
                // out.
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

    /** Springs back. If it arrives with speed to spare, the rest is returned for the list. */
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
            // A new finger caught the motion: everything stays exactly where it is.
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
