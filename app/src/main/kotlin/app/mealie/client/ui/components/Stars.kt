package app.mealie.client.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.theme.Ic
import kotlin.math.roundToInt

/** Stars to tap or swipe across; each one lights up on its own. Read-only without [onRate]. */
@Composable
fun Stars(
    value: Double,
    onRate: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    color: Color = MaterialTheme.colorScheme.tertiary,
) {
    var preview by remember { mutableStateOf<Int?>(null) }
    val shown = preview?.toDouble() ?: value
    val haptics = LocalHapticFeedback.current
    val rate by rememberUpdatedState(onRate)
    fun starAt(x: Float, width: Int): Int {
        val fromStart = if (ahead > 0) x else width - x
        return (fromStart / width * 5).toInt().plus(1).coerceIn(1, 5)
    }
    val gesture =
        if (onRate == null) Modifier
        else
            Modifier.pointerInput(Unit) {
                    detectTapGestures { tap ->
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        rate?.invoke(starAt(tap.x, this.size.width))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { preview = starAt(it.x, this.size.width) },
                        onDragEnd = {
                            preview?.let { rate?.invoke(it) }
                            preview = null
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        },
                        onDragCancel = { preview = null },
                    ) { change, _ ->
                        val star = starAt(change.position.x, this.size.width)
                        if (star != preview) {
                            preview = star
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                    }
                }
    val words = stringResource(R.string.rating_stars, value.roundToInt())
    Row(modifier.then(gesture).semantics { contentDescription = words }) {
        repeat(5) { i ->
            val on = shown >= i + 0.5
            val s by animateFloatAsState(if (on) 1f else 0.82f, Springs.bouncy(), label = "star")
            val col by
                animateColorAsState(
                    if (on) color else MaterialTheme.colorScheme.outlineVariant,
                    Springs.fade(),
                    label = "col",
                )
            Icon(
                if (on) Ic.StarFilled else Ic.Star,
                null,
                Modifier.size(size).padding(2.dp).graphicsLayer {
                    scaleX = s
                    scaleY = s
                    rotationZ = (1f - s) * -120f
                },
                col,
            )
        }
    }
}
