package app.mealie.client.ui.motion

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Overshoot at every list edge, as known from ColorOS: while dragging, the content yields like a
 * rubber band, and a fast fling runs past the edge and springs back in one single motion.
 *
 * ColorOS only builds this into classic Android views, Compose gets none of it. So the app replaces
 * the edge effect of every scrollable itself, which also makes it feel the same everywhere.
 */
data object OvershootFactory : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = Overshoot()
}

private class Overshoot : OverscrollEffect {
    private var x by mutableFloatStateOf(0f)
    private var y by mutableFloatStateOf(0f)
    private var size = IntSize.Zero
    private var settle: Job? = null

    /** Displacement in pixels that still counts as resting, see [isInProgress]. */
    private var slack = 0f
    private val stretched
        get() = x != 0f || y != 0f

    /**
     * Compose asks this when a finger lands: if true, the finger catches the motion instead of
     * tapping. That is why the last millimetres of the way back do not count. The list already
     * looks still there, and a tap has to register right away.
     */
    override val isInProgress
        get() = abs(x) > slack || abs(y) > slack

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        if (source == NestedScrollSource.UserInput) settle?.cancel()
        // Relax the rubber band first, then move the list.
        val usedX = release(x, delta.x) { x = it }
        val usedY = release(y, delta.y) { y = it }
        val used = Offset(usedX, usedY)
        val rest = delta - used
        val consumed = performScroll(rest)
        val left = rest - consumed
        if (source == NestedScrollSource.UserInput) {
            if (abs(left.x) > 0.5f) x += give(x, left.x, size.width)
            if (abs(left.y) > 0.5f) y += give(y, left.y, size.height)
            return used +
                consumed +
                Offset(
                    if (abs(left.x) > 0.5f) left.x else 0f,
                    if (abs(left.y) > 0.5f) left.y else 0f,
                )
        }
        return used + consumed
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity,
    ) {
        // If the band is already stretched, all momentum goes into the way back, not into the list.
        val pulled = stretched
        val left = if (pulled) velocity else velocity - performFling(velocity)
        if (!stretched && abs(left.x) < 60f && abs(left.y) < 60f) return
        try {
            coroutineScope {
                settle = coroutineContext[Job]
                launch { spring(x, left.x, size.width) { x = it } }
                launch { spring(y, left.y, size.height) { y = it } }
            }
        } catch (e: CancellationException) {
            // A new finger caught the motion: the content stays exactly where it is under it.
            if (settle?.isCancelled != true) throw e
        } finally {
            settle = null
        }
    }

    /** Uses up the part of [d] that brings the band back towards rest, and returns that part. */
    private inline fun release(now: Float, d: Float, set: (Float) -> Unit): Float {
        if (now == 0f || d == 0f || sign(d) == sign(now)) return 0f
        val used = if (abs(d) > abs(now)) -now else d
        set(now + used)
        return used
    }

    /** Resistance grows with the distance; about a third of the area is the soft limit. */
    private fun give(now: Float, d: Float, extent: Int): Float {
        if (extent == 0) return 0f
        val t = (abs(now) / (extent * 0.36f)).coerceIn(0f, 1f)
        return d * 0.52f * (1f - t) * (1f - t)
    }

    private suspend fun spring(from: Float, v: Float, extent: Int, set: (Float) -> Unit) {
        if (from == 0f && abs(v) < 60f) return
        val limit = extent * 0.22f
        // Critically damped: exactly one overshoot, no trembling. Such a spring started at rest
        // with
        // speed v peaks at v / (omega * e), so capping the speed caps the displacement.
        val top = limit * sqrt(STIFFNESS) * Math.E.toFloat()
        val speed = v.coerceIn(-top, top)
        AnimationState(from, speed).animateTo(0f, spring(1f, STIFFNESS, 0.4f)) { set(value) }
        set(0f)
    }

    override val node: DelegatableNode =
        object : Modifier.Node(), LayoutModifierNode {
            override fun MeasureScope.measure(
                measurable: Measurable,
                constraints: Constraints,
            ): MeasureResult {
                val p = measurable.measure(constraints)
                size = IntSize(p.width, p.height)
                slack = 12.dp.toPx()
                // Only the layer moves: no new layout, no redrawing of the content.
                return layout(p.width, p.height) {
                    p.placeWithLayer(0, 0) {
                        translationX = x
                        translationY = y
                    }
                }
            }
        }

    private companion object {
        const val STIFFNESS = 210f
    }
}
