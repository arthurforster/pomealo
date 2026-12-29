package app.mealie.client.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Taste, die unter dem Finger nachgibt und beim Loslassen zurückfedert. Läuft nur in der Draw-Phase. */
fun Modifier.pressable(
    enabled: Boolean = true,
    scale: Float = 0.955f,
    haptic: HapticFeedbackType? = HapticFeedbackType.ContextClick,
    role: Role? = Role.Button,
    label: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val press = rememberPress(source)
    val haptics = LocalHapticFeedback.current
    graphicsLayer {
        val s = lerp(1f, scale, press.value)
        scaleX = s; scaleY = s
    }.combinedClickable(
        interactionSource = source, indication = null, enabled = enabled, role = role, onClickLabel = label,
        onLongClick = onLongClick?.let { { haptics.performHapticFeedback(HapticFeedbackType.LongPress); it() } },
        onClick = { haptic?.let(haptics::performHapticFeedback); onClick() },
    )
}

@Composable
fun rememberPress(source: MutableInteractionSource): Animatable<Float, *> {
    val press = remember { Animatable(0f) }
    LaunchedEffect(source) {
        var down: Job? = null
        source.interactions.collect { i ->
            when (i) {
                is PressInteraction.Press -> down = launch { press.animateTo(1f, Springs.snappy()) }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    // Auch ein kurzer Tipp soll sichtbar eintauchen, bevor er zurückfedert.
                    val d = down
                    launch {
                        if (press.value < 0.5f) d?.join()
                        press.animateTo(0f, Springs.bouncy())
                    }
                }
            }
        }
    }
    return press
}
