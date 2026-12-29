package app.mealie.client.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mealie.client.ui.theme.LocalDark
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A button that gives way and lights up: a soft glow appears under the finger and follows it, the
 * surface leans a little towards it and springs back on release. Runs entirely in the draw phase.
 *
 * @param corner corner radius of the glow; by default a pill for small areas, the card radius for
 *   large ones.
 * @param light colour of the glow; `Color.Unspecified` picks one that suits the theme,
 *   `Color.Transparent` turns it off.
 */
fun Modifier.pressable(
    enabled: Boolean = true,
    scale: Float = 0.955f,
    haptic: HapticFeedbackType? = HapticFeedbackType.ContextClick,
    role: Role? = Role.Button,
    label: String? = null,
    corner: Dp? = null,
    light: Color = Color.Unspecified,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val press = rememberPress(source)
    val haptics = LocalHapticFeedback.current
    val glow =
        if (light != Color.Unspecified) light
        else if (LocalDark.current) Color.White.copy(alpha = 0.17f)
        else Color(0xFF6B7486).copy(alpha = 0.15f)
    var finger by remember { mutableStateOf(Offset.Unspecified) }
    val clip = remember { Path() }
    val lean = 5.dp

    graphicsLayer {
            val p = press.value
            val s = lerp(1f, scale, p)
            scaleX = s
            scaleY = s
            val f = finger
            if (p != 0f && f != Offset.Unspecified && size.minDimension > 0f) {
                val max = lean.toPx()
                translationX =
                    ((f.x / size.width - 0.5f) * 2f).coerceIn(-1.6f, 1.6f) * max * 0.55f * p
                translationY =
                    ((f.y / size.height - 0.5f) * 2f).coerceIn(-1.6f, 1.6f) * max * 0.4f * p
            }
        }
        .drawWithContent {
            drawContent()
            val p = press.value.coerceIn(0f, 1f)
            val f = finger
            if (p > 0.01f && f != Offset.Unspecified && glow.alpha > 0f) {
                // On release the light widens and fades away.
                val reach =
                    (maxOf(size.minDimension, size.width * 0.5f) * (1.25f - 0.45f * p))
                        .coerceAtLeast(1f)
                val radius =
                    when {
                        corner != null -> corner.toPx()
                        size.minDimension <= 64.dp.toPx() -> size.minDimension / 2
                        else -> 20.dp.toPx()
                    }
                clip.rewind()
                clip.addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
                clipPath(clip) {
                    drawRect(
                        Brush.radialGradient(
                            listOf(glow.copy(alpha = glow.alpha * p), glow.copy(alpha = 0f)),
                            f,
                            reach,
                        ),
                        Offset.Zero,
                        Size(size.width, size.height),
                    )
                }
            }
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent(PointerEventPass.Initial)
                    .changes
                    .firstOrNull()
                    ?.let { if (it.pressed) finger = it.position }
            }
        }
        .combinedClickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            role = role,
            onClickLabel = label,
            onLongClick =
                onLongClick?.let {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        it()
                    }
                },
            onClick = {
                haptic?.let(haptics::performHapticFeedback)
                onClick()
            },
        )
}

/** How far the element behind [source] is pressed: 0 at rest, 1 fully down. */
@Composable
fun rememberPress(source: MutableInteractionSource): Animatable<Float, *> {
    val press = remember { Animatable(0f) }
    LaunchedEffect(source) {
        var down: Job? = null
        source.interactions.collect { i ->
            when (i) {
                is PressInteraction.Press -> down = launch { press.animateTo(1f, Springs.snappy()) }
                is PressInteraction.Release,
                is PressInteraction.Cancel -> {
                    // Even a short tap should visibly sink in before it springs back.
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
