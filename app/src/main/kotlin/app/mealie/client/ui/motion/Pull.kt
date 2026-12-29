package app.mealie.client.ui.motion

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Pull to refresh. [fraction] follows the finger; at 1 the circle is full and [onFull] fires at
 * once, still under the finger. Every pull fires exactly once, whatever the finger does afterwards.
 */
class Pull(
    private val scope: CoroutineScope,
    private val limit: Float,
    private val onFull: () -> Unit,
) : NestedScrollConnection {
    var fraction by mutableFloatStateOf(0f)
        private set

    /** This pull has already fired; reset when the finger lifts. */
    private var spent = false
    private var job: Job? = null
    internal var busy = false
        set(on) {
            if (field != on) {
                field = on
                glide(if (on) 1f else 0f)
            }
        }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val dy = available.y
        if (source != NestedScrollSource.UserInput || dy >= 0f || fraction <= 0f || busy || spent)
            return Offset.Zero
        val use = maxOf(dy, -fraction * limit)
        drag(use)
        return Offset(0f, use)
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
        if (!busy && !spent) drag(available.y)
        return Offset(0f, available.y)
    }

    private fun drag(dy: Float) {
        job?.cancel()
        fraction = (fraction + dy / limit).coerceIn(0f, 1f)
        if (fraction >= 1f) {
            spent = true
            onFull()
        }
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        spent = false
        if (busy || fraction <= 0f) return Velocity.Zero
        glide(0f)
        return available
    }

    private fun glide(to: Float) {
        job?.cancel()
        job = scope.launch {
            AnimationState(fraction).animateTo(to, Springs.smooth()) {
                fraction = value.coerceAtLeast(0f)
            }
        }
    }
}

@Composable
fun rememberPull(busy: Boolean, onRefresh: () -> Unit): Pull {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val go by rememberUpdatedState(onRefresh)
    val limit = with(LocalDensity.current) { 132.dp.toPx() }
    val pull =
        remember(limit) {
            Pull(scope, limit) {
                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                go()
            }
        }
    LaunchedEffect(pull, busy) { pull.busy = busy }
    return pull
}
