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
 * A value that first sticks to the finger and then springs on. The finger sets it directly and not
 * through a coroutine, so no late move can cancel the spring after the release.
 */
class Slide {
    var value by mutableFloatStateOf(0f)
        private set

    private var job: Job? = null

    fun to(v: Float) {
        job?.cancel()
        value = v
    }

    /** [done] always runs exactly once: at the target or when the motion ends early. */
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
