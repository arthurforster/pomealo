package app.mealie.client.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.CookTimer
import app.mealie.client.data.Durations
import app.mealie.client.data.MealType
import app.mealie.client.data.Quantities
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.label
import app.mealie.client.data.plain
import app.mealie.client.data.txt
import app.mealie.client.data.written
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.shrink
import app.mealie.client.ui.motion.LiquidDial
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.SloshState
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.rememberSlosh
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.rememberNow
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.NumberStyle
import java.time.LocalDate
import java.time.format.TextStyle
import kotlinx.coroutines.launch

/** Asks for what a timer needs in order to ring when the first one starts, not before. */
@Composable
fun rememberTimerAsk(): () -> Unit {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    fun askForExact() {
        if (app.timers.shouldAskForExact()) tray.open { ExactTimersTray() }
    }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
            if (allowed) askForExact()
        }
    return {
        if (
            Build.VERSION.SDK_INT >= 33 &&
                ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
        )
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else askForExact()
    }
}

@Composable
private fun ExactTimersTray() {
    val tray = LocalTray.current
    val context = LocalContext.current
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.timer_exact_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            stringResource(R.string.timer_exact_text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PillButton(stringResource(R.string.login_open_settings), Modifier.fillMaxWidth()) {
            tray.close()
            if (Build.VERSION.SDK_INT >= 31)
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            "package:${context.packageName}".toUri(),
                        )
                    )
                }
        }
    }
}

fun LocalDate.dayName(): Txt =
    when (this) {
        LocalDate.now() -> txt(R.string.date_today)
        LocalDate.now().plusDays(1) -> txt(R.string.date_tomorrow)
        else -> plain(dayOfWeek.label())
    }

@Composable
fun DayPicker(
    selected: LocalDate,
    days: List<LocalDate> = remember { List(14) { LocalDate.now().plusDays(it.toLong()) } },
    onSelect: (LocalDate) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    LazyRow(
        Modifier.bleed(24),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
    ) {
        items(days) { day ->
            val on = day == selected
            val bg by
                animateColorAsState(
                    if (on) c.primary else c.surfaceContainer,
                    Springs.fade(),
                    label = "bg",
                )
            val fg by
                animateColorAsState(
                    if (on) c.onPrimary else c.onSurface,
                    Springs.fade(),
                    label = "fg",
                )
            Column(
                Modifier.pressable(scale = 0.9f) {
                        onSelect(day)
                    }
                    .width(58.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    day.dayOfWeek.label(TextStyle.SHORT_STANDALONE),
                    Modifier.padding(horizontal = 4.dp).shrink(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                    color = fg.copy(alpha = 0.75f),
                )
                Text(
                    Quantities.number(day.dayOfMonth.toDouble(), 0),
                    style =
                        NumberStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize),
                    color = fg,
                )
            }
        }
    }
}

/** Puts a recipe into the meal plan, on [preset] unless somebody picks another day. */
@Composable
fun ToPlanTray(recipeId: String, preset: LocalDate?) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val scope = rememberCoroutineScope()
    var day by remember { mutableStateOf(preset ?: LocalDate.now()) }
    var type by remember { mutableStateOf(MealType.Dinner) }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(16.dp)) {
        MorphText(
            when (day) {
                LocalDate.now() -> stringResource(R.string.to_plan_today)
                LocalDate.now().plusDays(1) -> stringResource(R.string.to_plan_tomorrow)
                else -> stringResource(R.string.to_plan_on, day.dayOfWeek.written())
            },
            style = MaterialTheme.typography.headlineMedium,
        )
        DayPicker(day) { day = it }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MealType.entries.forEach { t -> Chip(stringResource(t.label), t == type) { type = t } }
        }
        PillButton(
            stringResource(R.string.to_plan_add),
            Modifier.fillMaxWidth(),
            Ic.CalendarDays,
            loading = busy,
        ) {
            busy = true
            scope.launch {
                attempt { app.api.addPlan(day.toString(), type, recipeId, "") }
                    .onSuccess {
                        app.store.touchPlan()
                        app.store.say(R.string.to_plan_done, day.dayName(), txt(type.label))
                        tray.close()
                    }
                    .onFailure {
                        app.store.fail(it)
                        busy = false
                    }
            }
        }
    }
}

@Composable
fun TimersTray() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val timers by app.timers.timers.collectAsStateWithLifecycle()
    LaunchedEffect(timers.isEmpty()) { if (timers.isEmpty()) tray.close() }
    Column(Modifier.padding(24.dp)) {
        TrayTitle(pluralStringResource(R.plurals.timers_title, timers.size, timers.size))
        Column(
            Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(12.dp),
        ) {
            timers.forEach { t -> key(t.id) { TimerCard(t) } }
        }
    }
}

@Composable
private fun TimerCard(timer: CookTimer) {
    val c = MaterialTheme.colorScheme
    val now = rememberNow(!timer.paused)
    val slosh = rememberSlosh(true)
    val done = timer.done(now)
    Row(
        Modifier.fillMaxWidth()
            .background(c.surfaceContainer, RoundedCornerShape(20.dp))
            .padding(14.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        LiquidDial(
            { if (done) 1f else timer.leftMillis() / timer.total.toFloat() },
            slosh,
            if (done) c.secondary else c.primary,
            c.surfaceContainerHighest,
            Modifier.size(78.dp),
            5f,
        )
        Column(Modifier.weight(1f)) {
            MorphText(
                if (done) stringResource(R.string.timer_finished)
                else Durations.clock((timer.leftMillis(now) + 999) / 1000),
                style =
                    NumberStyle.copy(fontSize = MaterialTheme.typography.headlineMedium.fontSize),
                mode = MorphMode.Digits,
            )
            Text(timer.label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(
                timer.recipeName,
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                maxLines = 1,
            )
        }
        TimerButtons(timer, done, slosh)
    }
}

/** Pause, remove and one more minute; the liquid in the dial sloshes along. */
@Composable
private fun TimerButtons(timer: CookTimer, done: Boolean, slosh: SloshState) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!done) {
                RoundButton(
                    if (timer.paused) Ic.PlayFilled else Ic.PauseFilled,
                    if (timer.paused) stringResource(R.string.timers_resume)
                    else stringResource(R.string.timers_pause),
                    size = 42.dp,
                    container = c.surfaceContainerHighest,
                ) {
                    app.timers.toggle(timer.id)
                    slosh.kick(3f)
                }
            }
            RoundButton(
                if (done) Ic.Check else Ic.X,
                stringResource(R.string.timers_remove),
                size = 42.dp,
                container = c.surfaceContainerHighest,
            ) {
                app.timers.remove(timer.id)
            }
        }
        Text(
            stringResource(R.string.timer_add_minute),
            pressIcon {
                    app.timers.addMinute(timer.id)
                    slosh.kick(-4f)
                }
                .padding(6.dp)
                .align(Alignment.CenterHorizontally),
            c.primary,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
