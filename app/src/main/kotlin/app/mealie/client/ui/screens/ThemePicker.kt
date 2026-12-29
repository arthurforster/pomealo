package app.mealie.client.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.data.ThemeMode
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalThemeSwitch
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.shrink
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.fromStart
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import kotlinx.coroutines.launch

/** Light, dark or like the system. The knob slides to the chosen one. */
@Composable
internal fun ThemePicker() {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val current by app.session.theme.collectAsStateWithLifecycle()
    val knob = if (LocalDark.current) c.surfaceContainerHighest else c.surfaceContainerLowest
    // The edge in front runs ahead of the one behind, so the knob stretches on its way.
    val left = remember { Animatable(current.ordinal.toFloat()) }
    val right = remember { Animatable(current.ordinal + 1f) }
    LaunchedEffect(current) {
        val target = current.ordinal.toFloat()
        val forward = target > left.value
        launch { left.animateTo(target, if (forward) Springs.smooth() else Springs.snappy()) }
        launch { right.animateTo(target + 1, if (forward) Springs.snappy() else Springs.smooth()) }
    }
    Row(
        Modifier.fillMaxWidth()
            .height(50.dp)
            .background(c.surfaceContainerHigh, CircleShape)
            .drawBehind {
                val third = size.width / 3
                val inset = 4.dp.toPx()
                val width = (right.value - left.value) * third - 2 * inset
                drawRoundRect(
                    knob,
                    Offset(fromStart(left.value * third + inset, width), inset),
                    Size(width, size.height - 2 * inset),
                    CornerRadius(size.height / 2),
                )
            }
    ) {
        ThemeMode.entries.forEach { ThemeOption(it, it == current) }
    }
}

@Composable
private fun RowScope.ThemeOption(mode: ThemeMode, selected: Boolean) {
    val switch = LocalThemeSwitch.current
    val c = MaterialTheme.colorScheme
    val anchor = remember { Anchor() }
    val color by
        animateColorAsState(
            if (selected) c.onSurface else c.onSurfaceVariant,
            Springs.fade(),
            label = "fg",
        )
    Row(
        Modifier.weight(1f)
            .fillMaxSize()
            .anchor(anchor)
            .pressable(scale = 0.92f, haptic = HapticFeedbackType.SegmentTick) {
                switch.request?.invoke(mode, anchor.rect.center)
            }
            .padding(horizontal = 10.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Icon(
            when (mode) {
                ThemeMode.System -> Ic.SunMoon
                ThemeMode.Light -> Ic.Sun
                ThemeMode.Dark -> Ic.Moon
            },
            null,
            Modifier.size(18.dp),
            color,
        )
        Text(
            stringResource(mode.label),
            Modifier.weight(1f, false).shrink(),
            style = MaterialTheme.typography.labelLarge,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
