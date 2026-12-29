package app.mealie.client.ui.motion

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Ein Wert, der erst am Finger hängt und dann weiterfedert. Der Finger setzt ihn sofort und nicht
 * über eine Coroutine: So kann keine verspätete Bewegung die Feder nach dem Loslassen abbrechen.
 */
class Slide {
    var value by mutableFloatStateOf(0f)
        private set

    private var job: Job? = null

    fun to(v: Float) {
        job?.cancel()
        value = v
    }

    /** [done] läuft immer genau einmal: am Ziel oder wenn die Bewegung vorher endet. */
    fun settle(
        scope: CoroutineScope,
        target: Float,
        spec: AnimationSpec<Float>,
        velocity: Float = 0f,
        done: () -> Unit = {},
    ): Job {
        job?.cancel()
        return scope
            .launch {
                try {
                    animate(value, target, velocity, spec) { v, _ -> value = v }
                } finally {
                    done()
                }
            }
            .also { job = it }
    }
}
