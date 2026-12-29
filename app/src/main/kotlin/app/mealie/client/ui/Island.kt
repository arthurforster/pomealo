package app.mealie.client.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.CookTimer
import app.mealie.client.data.Durations
import app.mealie.client.data.ImportState
import app.mealie.client.data.Txt
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.LightOrb
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.NumberStyle
import app.mealie.client.ui.theme.glass
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay

/** The current time, updated once per second right after the tick. For timer displays. */
@Composable
fun rememberNow(active: Boolean): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) {
        while (active) {
            now = System.currentTimeMillis()
            delay(1000 - now % 1000 + 5)
        }
    }
    return now
}

private sealed interface Isle {
    data class Message(val text: Txt) : Isle

    data class Work(val state: ImportState) : Isle

    data object Timers : Isle
}

/**
 * The island: one single element that transforms for everything happening on the side, meaning
 * running timers, AI imports and brief messages.
 */
@Composable
fun Island(
    message: Txt?,
    import: ImportState,
    showImport: Boolean,
    timers: List<CookTimer>,
    onImport: (Anchor) -> Unit,
    onTimers: (Anchor) -> Unit,
    haze: HazeState,
    modifier: Modifier = Modifier,
) {
    val anchor = remember { Anchor() }
    val state: Isle? =
        when {
            message != null -> Isle.Message(message)
            showImport && import !is ImportState.Idle -> Isle.Work(import)
            timers.isNotEmpty() -> Isle.Timers
            else -> null
        }
    AnimatedContent(
        state,
        modifier,
        contentKey = { it?.let { isle -> isle::class } },
        transitionSpec = {
            (fadeIn(Springs.fade()) + scaleIn(Springs.bouncy(), 0.5f)) togetherWith
                (fadeOut(Springs.fade()) + scaleOut(Springs.snappy(), 0.6f)) using
                SizeTransform(clip = false) { _, _ -> Springs.size }
        },
        contentAlignment = Alignment.Center,
        label = "island",
    ) { isle ->
        if (isle == null) Box(Modifier.size(1.dp))
        else
            IslandPill(isle, timers, anchor, haze) {
                when (isle) {
                    is Isle.Work -> onImport(anchor)
                    Isle.Timers -> onTimers(anchor)
                    is Isle.Message -> Unit
                }
            }
    }
}

@Composable
private fun IslandPill(
    isle: Isle,
    timers: List<CookTimer>,
    anchor: Anchor,
    haze: HazeState,
    onClick: () -> Unit,
) {
    // Light from below: violet for the AI, the accent colour otherwise.
    val glow = if (isle is Isle.Work) Color(0xFF8A6BFF) else MaterialTheme.colorScheme.primary
    Row(
        Modifier.anchor(anchor)
            .pressable(
                enabled = isle !is Isle.Message,
                corner = 26.dp,
                light = Color.White.copy(alpha = 0.2f),
                onClick = onClick,
            )
            .glass(
                RoundedCornerShape(26.dp),
                tint = Color(0xFF0B0B0D),
                density = 0.80f,
                backdrop = haze,
            )
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        0.55f to Color.Transparent,
                        1f to glow.copy(alpha = 0.38f),
                    )
                )
            }
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .widthIn(max = 330.dp),
        Arrangement.spacedBy(11.dp),
        Alignment.CenterVertically,
    ) {
        when (isle) {
            is Isle.Message ->
                Text(
                    isle.text.text(),
                    Modifier.padding(vertical = 5.dp),
                    Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 3,
                )
            is Isle.Work -> ImportLine(isle.state)
            Isle.Timers -> TimerLine(timers)
        }
    }
}

@Composable
private fun ImportLine(state: ImportState) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(32.dp), Alignment.Center) {
        when (state) {
            is ImportState.Done -> Icon(Ic.CircleCheck, null, Modifier.size(24.dp), c.secondary)
            is ImportState.Failed -> Icon(Ic.TriangleAlert, null, Modifier.size(22.dp), c.tertiary)
            else -> LightOrb(Modifier.size(36.dp))
        }
    }
    MorphText(
        when (state) {
            is ImportState.Working -> {
                val step = state.message.text().trimEnd('.', '…')
                if (step.length > 34) step.take(33).trimEnd() + "…" else step
            }
            is ImportState.Done -> stringResource(R.string.island_import_done)
            is ImportState.Failed -> stringResource(R.string.island_import_failed)
            else -> ""
        },
        style = MaterialTheme.typography.titleSmall,
        color = Color.White,
    )
}

@Composable
private fun TimerLine(timers: List<CookTimer>) {
    val c = MaterialTheme.colorScheme
    val now = rememberNow(timers.any { !it.paused })
    val next = timers.minBy { it.leftMillis(now) }
    val done = next.done(now)
    val share by
        animateFloatAsState(
            if (next.total > 0) next.leftMillis(now) / next.total.toFloat() else 0f,
            Springs.calm(),
            label = "p",
        )
    val accent = if (done) c.secondary else c.inversePrimary
    Canvas(Modifier.size(26.dp)) {
        val w = 3.6f.dp.toPx()
        drawCircle(
            Color.White.copy(alpha = 0.18f),
            size.minDimension / 2 - w / 2,
            style = Stroke(w),
        )
        drawArc(
            accent,
            -90f,
            360f * if (done) 1f else share,
            false,
            Offset(w / 2, w / 2),
            Size(size.width - w, size.height - w),
            style = Stroke(w, cap = StrokeCap.Round),
        )
    }
    MorphText(
        if (done) stringResource(R.string.timer_finished)
        else Durations.clock((next.leftMillis(now) + 999) / 1000),
        style =
            NumberStyle.merge(
                MaterialTheme.typography.titleMedium.copy(fontFamily = NumberStyle.fontFamily)
            ),
        color = Color.White,
        mode = if (done) MorphMode.Letters else MorphMode.Digits,
    )
    Text(
        next.label,
        Modifier.widthIn(max = 150.dp),
        Color.White.copy(alpha = 0.72f),
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    if (timers.size > 1)
        Text(
            "+${timers.size - 1}",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.72f),
        )
}
