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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Overshoot an allen Listenkanten, wie man ihn von ColorOS kennt: Beim Ziehen gibt der Inhalt wie
 * ein Gummiband nach, und ein schneller Wurf läuft über die Kante hinaus und federt in einer
 * einzigen Bewegung zurück.
 *
 * ColorOS baut das nur in klassische Android-Views ein, Compose-Oberflächen bekommen davon nichts
 * mit. Deshalb ersetzt die App den Kanteneffekt für jede scrollbare Fläche selbst – dadurch fühlt
 * er sich überall gleich an.
 */
data object OvershootFactory : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = Overshoot()
}

private class Overshoot : OverscrollEffect {
    private var x by mutableFloatStateOf(0f)
    private var y by mutableFloatStateOf(0f)
    private var size = IntSize.Zero
    private var settle: Job? = null

    private var slack = 0f
    private val stretched
        get() = x != 0f || y != 0f

    /**
     * Compose fragt das, wenn ein Finger aufsetzt: Bei true fängt er die Bewegung, statt zu tippen.
     * Die letzten Millimeter der Rückkehr zählen deshalb nicht. Dort wirkt die Liste schon ruhig,
     * und ein Tipp muss sofort ankommen.
     */
    override val isInProgress
        get() = abs(x) > slack || abs(y) > slack

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        if (source == NestedScrollSource.UserInput) settle?.cancel()
        // Erst das Gummiband entspannen, dann die Liste bewegen.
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
        // Ist das Band schon gespannt, geht der ganze Schwung in die Rückbewegung statt in die
        // Liste.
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
            // Ein neuer Finger hat die Bewegung gefangen – der Inhalt bleibt genau dort unter ihm
            // liegen.
            if (settle?.isCancelled != true) throw e
        } finally {
            settle = null
        }
    }

    private inline fun release(now: Float, d: Float, set: (Float) -> Unit): Float {
        if (now == 0f || d == 0f || sign(d) == sign(now)) return 0f
        val used = if (abs(d) > abs(now)) -now else d
        set(now + used)
        return used
    }

    /** Widerstand wächst mit dem Weg; ein Drittel der Fläche ist die weiche Grenze. */
    private fun give(now: Float, d: Float, extent: Int): Float {
        if (extent == 0) return 0f
        val t = (abs(now) / (extent * 0.36f)).coerceIn(0f, 1f)
        return d * 0.52f * (1f - t) * (1f - t)
    }

    private suspend fun spring(from: Float, v: Float, extent: Int, set: (Float) -> Unit) {
        if (from == 0f && abs(v) < 60f) return
        val limit = extent * 0.22f
        // Kritisch gedämpft: genau ein Überschwinger, kein Nachzittern. Weiter Ausschlag wird über
        // den Schwung begrenzt.
        val omega = kotlin.math.sqrt(STIFFNESS)
        val speed = v.coerceIn(-limit * omega * Math.E.toFloat(), limit * omega * Math.E.toFloat())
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
                // Verschoben wird nur die Ebene: kein neues Layout, kein neues Zeichnen des
                // Inhalts.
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
