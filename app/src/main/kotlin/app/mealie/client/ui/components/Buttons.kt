package app.mealie.client.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.drawBurst
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalOnCard
import app.mealie.client.ui.theme.glass
import app.mealie.client.ui.theme.luminous
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** What a [PillButton] shows in front of its text. */
private enum class Lead {
    None,
    Symbol,
    Loading,
}

@Composable
fun PillButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    container: Color = MaterialTheme.colorScheme.primary,
    content: Color = MaterialTheme.colorScheme.onPrimary,
    height: Dp = 52.dp,
    onClick: () -> Unit,
) {
    val lit =
        container == MaterialTheme.colorScheme.primary ||
            container == MaterialTheme.colorScheme.error
    val opacity by
        animateFloatAsState(if (enabled || loading) 1f else 0.4f, Springs.fade(), label = "a")
    Row(
        modifier
            .background(
                MaterialTheme.colorScheme.background.copy(alpha = if (opacity < 1f) 0.92f else 0f),
                CircleShape,
            )
            .graphicsLayer { alpha = opacity }
            .pressable(
                enabled && !loading,
                light = if (lit) Color.White.copy(alpha = 0.42f) else Color.Unspecified,
                corner = height / 2,
                onClick = onClick,
            )
            .then(
                if (lit) Modifier.luminous(container, CircleShape, glow = enabled)
                else Modifier.background(container, CircleShape)
            )
            .heightIn(min = height)
            .sides(24.dp, 12.dp),
        Arrangement.Center,
        Alignment.CenterVertically,
    ) {
        AnimatedContent(
            when {
                loading -> Lead.Loading
                icon != null -> Lead.Symbol
                else -> Lead.None
            },
            label = "icon",
            transitionSpec = {
                (fadeIn(Springs.fade()) + scaleIn(Springs.bouncy(), 0.4f)) togetherWith
                    (fadeOut(Springs.fade()) + scaleOut(Springs.snappy(), 0.4f))
            },
        ) { lead ->
            when (lead) {
                Lead.Loading ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spinner(Modifier.size(19.dp), content)
                        Spacer(Modifier.width(10.dp))
                    }
                Lead.Symbol ->
                    Row {
                        AnimatedContent(icon, label = "i") { i ->
                            if (i != null) Icon(i, null, Modifier.size(20.dp), content)
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                Lead.None -> Spacer(Modifier)
            }
        }
        MorphText(text, style = MaterialTheme.typography.labelLarge, color = content)
    }
}

@Composable
fun RoundButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    container: Color = Color.Unspecified,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 44.dp,
    onClick: () -> Unit,
) {
    // On the page background the button floats as light glass, on cards it lies flat.
    val flat = LocalOnCard.current
    Box(
        modifier
            .pressable(scale = 0.86f, onClick = onClick)
            .semantics { contentDescription = label }
            .size(size)
            .then(
                if (container != Color.Unspecified) Modifier.background(container, CircleShape)
                else if (flat)
                    Modifier.background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                else Modifier.glass(CircleShape)
            ),
        Alignment.Center,
    ) {
        AnimatedContent(
            icon,
            label = "icon",
            transitionSpec = {
                (fadeIn(Springs.fade()) + scaleIn(Springs.bouncy(), 0.3f)) togetherWith
                    (fadeOut(Springs.fade()) + scaleOut(Springs.snappy(), 0.3f))
            },
        ) {
            Icon(it, null, Modifier.size(size * 0.44f), tint)
        }
    }
}

/** Heart that pops and throws a ring of sparks when it is switched on. */
@Composable
fun HeartButton(
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color,
    size: Dp = 44.dp,
) {
    val burst = remember { Animatable(1f) }
    val pop = remember { Animatable(1f) }
    val haptics = LocalHapticFeedback.current
    var last by remember { mutableStateOf(on) }
    val c = MaterialTheme.colorScheme
    LaunchedEffect(on) {
        if (on == last) return@LaunchedEffect
        last = on
        if (on) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            pop.snapTo(0.35f)
            burst.snapTo(0f)
            coroutineScope {
                launch { pop.animateTo(1f, Springs.bouncy(), 6f) }
                launch { burst.animateTo(1f, tween(620, easing = LinearEasing)) }
            }
        } else {
            pop.snapTo(0.7f)
            pop.animateTo(1f, Springs.smooth())
        }
    }
    val col by animateColorAsState(if (on) c.primary else tint, Springs.fade(), label = "heart")
    val words = stringResource(if (on) R.string.favorite_remove else R.string.favorite_add)
    Box(
        modifier
            .pressable(scale = 0.84f, haptic = null, onClick = onClick)
            .semantics { contentDescription = words }
            .size(size)
            .glass(CircleShape)
            .drawBehind {
                drawBurst(
                    burst.value,
                    listOf(c.primary, c.tertiary, c.secondary),
                    this.size.width * 0.78f,
                )
            },
        Alignment.Center,
    ) {
        Icon(
            if (on) Ic.HeartFilled else Ic.Heart,
            null,
            Modifier.size(size * 0.46f).graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
            col,
        )
    }
}

/** Button in the page header that is only there while there is something to save. */
@Composable
fun SaveButton(
    show: Boolean,
    busy: Boolean,
    text: String = stringResource(R.string.action_save),
    enabled: Boolean = true,
    onClick: () -> Unit,
) =
    AnimatedVisibility(show, enter = fadeIn(Springs.fade()), exit = fadeOut(Springs.fade())) {
        PillButton(text, height = 44.dp, loading = busy, enabled = enabled, onClick = onClick)
    }
