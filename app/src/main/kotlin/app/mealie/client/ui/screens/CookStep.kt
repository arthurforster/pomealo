package app.mealie.client.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.CookTimer
import app.mealie.client.data.Durations
import app.mealie.client.data.Ingredient
import app.mealie.client.data.Note
import app.mealie.client.data.Quantities
import app.mealie.client.data.Recipe
import app.mealie.client.data.Step
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.motion.LiquidDial
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.SloshState
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.rememberNow
import app.mealie.client.ui.theme.NumberStyle

/**
 * One step in cook mode. [active] is true for the visible page and its neighbours; only there does
 * the time keep counting.
 */
@Composable
internal fun CookStep(
    index: Int,
    step: Step,
    recipe: Recipe,
    scale: Double,
    slosh: SloshState,
    active: Boolean,
) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val askNotifications = rememberNotificationAsk()
    val timers by app.timers.timers.collectAsStateWithLifecycle()
    val prefix = "${recipe.slug}-$index-"
    val label =
        step.summary?.takeIf { it.isNotBlank() } ?: stringResource(R.string.cook_step, index + 1)
    val seconds =
        remember(step) {
            step.durationSeconds ?: Durations.findIn(step.text).firstOrNull()?.second
        }
    val timer = timers.firstOrNull { it.key.startsWith(prefix) }
    fun start(duration: Long) {
        askNotifications()
        app.timers.start("$prefix$duration", label, recipe.name, duration)
        slosh.kick(5f)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(26.dp),
        Arrangement.spacedBy(18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                Quantities.number(index + 1.0, 0),
                style =
                    MaterialTheme.typography.displayLarge.copy(
                        fontSize = 64.sp,
                        lineHeight = 68.sp,
                    ),
                color = c.primary,
            )
            if (!step.title.isNullOrBlank())
                Text(
                    step.title,
                    Modifier.padding(bottom = 12.dp),
                    c.onSurfaceVariant,
                    style = MaterialTheme.typography.titleMedium,
                )
        }
        if (!step.summary.isNullOrBlank())
            Text(step.summary, style = MaterialTheme.typography.headlineLarge.written)
        StepText(
            step.text,
            MaterialTheme.typography.bodyLarge.copy(fontSize = 21.sp, lineHeight = 32.sp).written,
        ) { duration, _ ->
            start(duration)
        }
        StepImages(step.text)

        val notes =
            remember(step, recipe) {
                step.noteReferences.mapNotNull { ref ->
                    recipe.notes.firstOrNull {
                        it.referenceId != null && it.referenceId == ref.referenceId
                    }
                }
            }
        notes.forEach { StepNote(it) }
        val ingredients = remember(step, recipe) { recipe.ingredientsOf(step) }
        if (ingredients.isNotEmpty()) StepIngredients(ingredients, scale)

        if (seconds != null || timer != null)
            StepTimer(timer, seconds ?: 0, active, slosh) { start(it) }
    }
}

@Composable
private fun StepNote(note: Note) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth()
            .background(c.tertiaryContainer, RoundedCornerShape(18.dp))
            .padding(16.dp),
        Arrangement.spacedBy(3.dp),
    ) {
        if (note.title.isNotBlank())
            Text(
                note.title,
                style = MaterialTheme.typography.titleMedium,
                color = c.onTertiaryContainer,
            )
        Text(
            note.text,
            style = MaterialTheme.typography.bodyLarge.written,
            color = c.onTertiaryContainer,
        )
    }
}

/** What this step needs, as chips with quantities. */
@Composable
private fun StepIngredients(ingredients: List<Ingredient>, scale: Double) {
    val c = MaterialTheme.colorScheme
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ingredients.forEach {
            Row(
                Modifier.background(c.surfaceContainer, CircleShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                Arrangement.spacedBy(7.dp),
            ) {
                val amount = it.amount(scale)
                if (amount.isNotEmpty())
                    Text(
                        amount,
                        style = NumberStyle.copy(fontSize = 15.sp).written,
                        color = c.onSurface,
                    )
                Text(
                    it.label,
                    style = MaterialTheme.typography.bodyMedium.written,
                    color = c.onSurface,
                )
            }
        }
    }
}

/** The dial of a step. Without a running [timer] it offers to start one of [seconds]. */
@Composable
private fun StepTimer(
    timer: CookTimer?,
    seconds: Long,
    active: Boolean,
    slosh: SloshState,
    onStart: (Long) -> Unit,
) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val now = rememberNow(active && timer != null && !timer.paused)
    val done = timer?.done(now) == true
    val left = if (timer == null) seconds else (timer.leftMillis(now) + 999) / 1000
    val total = timer?.total ?: (seconds * 1000)
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.pressable(
                scale = 0.95f,
                haptic = HapticFeedbackType.Confirm,
                label = stringResource(R.string.cook_timer_label),
            ) {
                when {
                    timer == null -> onStart(seconds)
                    done -> app.timers.remove(timer.id)
                    else -> {
                        app.timers.toggle(timer.id)
                        slosh.kick(3.5f)
                    }
                }
            },
            Alignment.Center,
        ) {
            LiquidDial(
                { if (timer == null || done) 1f else timer.leftMillis() / timer.total.toFloat() },
                slosh,
                if (done) c.secondary else c.primary,
                c.surfaceContainerHigh,
                Modifier.size(224.dp),
                11f,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MorphText(
                    if (done) stringResource(R.string.timer_finished) else Durations.clock(left),
                    // From an hour on, the digits need more room.
                    style = NumberStyle.copy(fontSize = if (total >= 3_600_000) 38.sp else 50.sp),
                    mode = MorphMode.Digits,
                )
                MorphText(
                    when {
                        timer == null -> stringResource(R.string.cook_timer_start)
                        done -> stringResource(R.string.cook_timer_stop)
                        timer.paused -> stringResource(R.string.cook_timer_paused)
                        else -> stringResource(R.string.cook_timer_pause)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = c.onSurfaceVariant,
                )
            }
        }
        AnimatedVisibility(timer != null && !done, enter = fadeIn() + scaleIn(Springs.bouncy())) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    stringResource(R.string.timer_add_minute),
                    height = 46.dp,
                    container = c.surfaceContainerHigh,
                    content = c.onSurface,
                ) {
                    timer?.let { app.timers.addMinute(it.id) }
                    slosh.kick(-5f)
                }
                PillButton(
                    stringResource(R.string.action_cancel),
                    height = 46.dp,
                    container = c.surfaceContainerHigh,
                    content = c.onSurface,
                ) {
                    timer?.let { app.timers.remove(it.id) }
                }
            }
        }
    }
}
