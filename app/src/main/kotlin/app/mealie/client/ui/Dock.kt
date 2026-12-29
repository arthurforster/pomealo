package app.mealie.client.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.CookTimer
import app.mealie.client.data.Durations
import app.mealie.client.data.ImportState
import app.mealie.client.data.Txt
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.shrink
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.LightOrb
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.fromStart
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.NumberStyle
import app.mealie.client.ui.theme.glass
import app.mealie.client.ui.theme.luminous
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Tab(@param:StringRes val label: Int) {
    Recipes(R.string.tab_recipes),
    Plan(R.string.tab_plan),
    Shopping(R.string.tab_shopping),
    More(R.string.tab_more),
}

/**
 * Schwebende Glasleiste, das Plus daneben als eigener Leuchtknopf. Eine ruhige graue Fläche
 * markiert den aktiven Bereich. Beim Wechsel eilt sie vorne voraus und zieht hinten nach. Man kann
 * sie auch mit dem Finger über die Leiste schieben; beim Loslassen öffnet sich der Bereich
 * darunter. [onAgain] meldet einen Tipp auf den schon offenen Bereich.
 */
@Composable
fun Dock(
    tab: Tab,
    onTab: (Tab) -> Unit,
    onAgain: (Tab) -> Unit,
    onCreate: (Anchor) -> Unit,
    haze: HazeState,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val dark = LocalDark.current
    val mark = if (dark) Color.White.copy(alpha = 0.13f) else Color(0xFF14171C).copy(alpha = 0.075f)
    val left = remember { Animatable(tab.ordinal.toFloat()) }
    val right = remember { Animatable(tab.ordinal + 1f) }
    val current by rememberUpdatedState(tab)
    val open by rememberUpdatedState(onTab)
    // Platz unter dem Finger, 0 bis 3, solange er über die Leiste gleitet.
    var finger by remember { mutableStateOf<Float?>(null) }
    val hover = finger?.let { Tab.entries[it.roundToInt()] } ?: tab
    val grab by
        animateFloatAsState(if (finger != null) 1f else 0f, Springs.bouncy(), label = "grab")
    var bar by remember { mutableIntStateOf(0) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        // Jede neue Bewegung übernimmt das Tempo der laufenden, deshalb wird hier nichts vorher
        // abgebrochen.
        snapshotFlow { finger to current.ordinal }
            .collect { (f, o) ->
                val s = f ?: o.toFloat()
                val forward = s > left.value
                val lead = if (f != null) spring<Float>(0.9f, 2400f) else Springs.snappy()
                val trail = if (f != null) spring<Float>(0.9f, 1000f) else Springs.smooth()
                launch { left.animateTo(s, if (forward) trail else lead) }
                launch { right.animateTo(s + 1f, if (forward) lead else trail) }
            }
    }
    Row(
        modifier.widthIn(max = 460.dp).fillMaxWidth(),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            Row(
                Modifier.fillMaxWidth()
                    .height(62.dp)
                    .onSizeChanged { bar = it.width }
                    .glass(CircleShape, density = if (dark) 0.80f else 0.86f, backdrop = haze)
                    .drawBehind {
                        val pad = 5.dp.toPx()
                        val w = (size.width - 2 * pad) / 4f
                        val more = 2.5.dp.toPx() * grab
                        val b = (right.value - left.value) * w + 2 * more
                        val l = fromStart(pad + left.value * w - more, b)
                        val top = 5.dp.toPx() - more
                        val h = size.height - 2 * top
                        // Solange der Finger gleitet, bleibt der offene Bereich matt markiert.
                        val g = grab.coerceIn(0f, 1f)
                        if (g > 0f) {
                            val y = 5.dp.toPx()
                            drawRoundRect(
                                mark,
                                Offset(fromStart(pad + current.ordinal * w, w), y),
                                Size(w, size.height - 2 * y),
                                CornerRadius(size.height / 2 - y),
                                alpha = 0.55f * g,
                            )
                        }
                        drawRoundRect(mark, Offset(l, top), Size(b, h), CornerRadius(h / 2))
                    }
                    .pointerInput(Unit) {
                        val pad = 5.dp.toPx()
                        fun slot(x: Float) =
                            (((if (ahead > 0) x else size.width - x) - pad) /
                                    ((size.width - 2 * pad) / 4f) - 0.5f)
                                .coerceIn(0f, 3f)
                        detectHorizontalDragGestures(
                            onDragStart = { finger = slot(it.x) },
                            onDragEnd = {
                                finger?.let { open(Tab.entries[it.roundToInt()]) }
                                finger = null
                            },
                            onDragCancel = { finger = null },
                        ) { change, _ ->
                            val to = slot(change.position.x)
                            if (finger?.roundToInt() != to.roundToInt())
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            finger = to
                        }
                    }
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tab.entries.forEach {
                    DockItem(
                        it,
                        hover,
                        { t -> if (t == tab) onAgain(t) else onTab(t) },
                        Modifier.weight(1f),
                    )
                }
            }
            // Schild mit dem Namen, das über der Markierung mitschwebt.
            Box(
                Modifier.clearAndSetSemantics {}
                    .layout { m, _ ->
                        val b = m.measure(Constraints())
                        layout(0, 0) {
                            val pad = 5.dp.toPx()
                            val mid = pad + (left.value + right.value) / 2f * ((bar - 2 * pad) / 4f)
                            b.placeWithLayer(
                                ((if (ahead > 0) mid else bar - mid) - b.width / 2f)
                                    .roundToInt()
                                    .coerceIn(0, (bar - b.width).coerceAtLeast(0)),
                                -b.height - 10.dp.roundToPx(),
                            ) {
                                val g = grab
                                alpha = (g * 1.3f).coerceIn(0f, 1f)
                                val z = 0.7f + 0.3f * g
                                scaleX = z
                                scaleY = z
                                transformOrigin = TransformOrigin(0.5f, 1.4f)
                            }
                        }
                    }
                    .background(if (dark) Color(0xFFEDEDEF) else Color(0xFF1B1D21), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                MorphText(
                    stringResource(hover.label),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (dark) Color(0xFF111214) else Color.White,
                )
            }
        }
        val a = remember { Anchor() }
        val create = stringResource(R.string.dock_create)
        Box(
            Modifier.anchor(a)
                .pressable(scale = 0.88f, label = create, light = Color.White.copy(alpha = 0.5f)) {
                    onCreate(a)
                }
                .semantics { contentDescription = create }
                .size(62.dp)
                .luminous(c.primary, CircleShape),
            Alignment.Center,
        ) {
            Icon(Ic.Plus, null, Modifier.size(27.dp), Color.White)
        }
    }
}

@Composable
private fun DockItem(t: Tab, current: Tab, onTab: (Tab) -> Unit, modifier: Modifier) {
    val on = t == current
    val c = MaterialTheme.colorScheme
    val lit = animateFloatAsState(if (on) 1f else 0f, spring(1f, 320f), label = "lit")
    // Ein sanfter Schubs, sobald die Markierung ankommt.
    val kick = remember { Animatable(0f) }
    var seen by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !seen) kick.animateTo(0f, spring(0.38f, 260f), initialVelocity = 24f)
        seen = on
    }
    val tint =
        animateColorAsState(
            if (on) c.onSurface else c.onSurface.copy(alpha = 0.80f),
            Springs.fade(),
            label = "tint",
        )
    val paper = c.surfaceContainerLowest
    Column(
        modifier
            .fillMaxHeight()
            .pressable(
                scale = 0.9f,
                haptic = HapticFeedbackType.SegmentTick,
                light = Color.Transparent,
            ) {
                onTab(t)
            }
            .semantics { selected = on },
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        TabIcon(t, { lit.value }, { kick.value }, { tint.value }, paper, Modifier.size(24.dp))
        Text(
            stringResource(t.label),
            Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp).shrink(),
            style = MaterialTheme.typography.labelSmall,
            color = tint.value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Sekundentakt für Timer-Anzeigen, ohne pro Bild zu rechnen. */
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

    data class Work(val s: ImportState) : Isle

    data object Timers : Isle
}

/**
 * Die Insel: ein einziges, sich verwandelndes Element für alles, was nebenbei passiert – laufende
 * Timer, KI-Importe und kurze Rückmeldungen.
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
    val c = MaterialTheme.colorScheme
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
        contentKey = { it?.let { s -> s::class } },
        transitionSpec = {
            (fadeIn(Springs.fade()) + scaleIn(Springs.bouncy(), 0.5f)) togetherWith
                (fadeOut(Springs.fade()) + scaleOut(Springs.snappy(), 0.6f)) using
                SizeTransform(clip = false) { _, _ -> Springs.size }
        },
        contentAlignment = Alignment.Center,
        label = "island",
    ) { s ->
        if (s == null) {
            Box(Modifier.size(1.dp))
            return@AnimatedContent
        }
        val tap: () -> Unit =
            when (s) {
                is Isle.Work -> {
                    { onImport(anchor) }
                }
                Isle.Timers -> {
                    { onTimers(anchor) }
                }
                else -> {
                    {}
                }
            }
        // Unterlicht: Violett für die KI, sonst die Akzentfarbe
        val glow = if (s is Isle.Work) Color(0xFF8A6BFF) else c.primary
        Row(
            Modifier.anchor(anchor)
                .pressable(
                    enabled = s !is Isle.Message,
                    corner = 26.dp,
                    light = Color.White.copy(alpha = 0.2f),
                    onClick = tap,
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
            when (s) {
                is Isle.Message ->
                    Text(
                        s.text.text(),
                        Modifier.padding(vertical = 5.dp),
                        Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 3,
                    )
                is Isle.Work -> ImportLine(s.s)
                Isle.Timers -> TimerLine(timers)
            }
        }
    }
}

@Composable
private fun ImportLine(s: ImportState) {
    val c = MaterialTheme.colorScheme
    val failed = s is ImportState.Failed
    Box(Modifier.size(32.dp), Alignment.Center) {
        when (s) {
            is ImportState.Done -> Icon(Ic.CircleCheck, null, Modifier.size(24.dp), c.secondary)
            is ImportState.Failed -> Icon(Ic.TriangleAlert, null, Modifier.size(22.dp), c.tertiary)
            else -> LightOrb(Modifier.size(36.dp))
        }
    }
    MorphText(
        when (s) {
            is ImportState.Working ->
                s.message.text().trimEnd('.', '…').let {
                    if (it.length > 34) it.take(33).trimEnd() + "…" else it
                }
            is ImportState.Done -> stringResource(R.string.island_import_done)
            else -> if (failed) stringResource(R.string.island_import_failed) else ""
        },
        style = MaterialTheme.typography.titleSmall,
        color = Color.White,
    )
}

@Composable
private fun TimerLine(timers: List<CookTimer>) {
    val c = MaterialTheme.colorScheme
    val now = rememberNow(timers.any { !it.paused })
    val t = timers.minBy { it.leftMillis(now) }
    val done = t.done(now)
    val p by
        animateFloatAsState(
            if (t.total > 0) t.leftMillis(now) / t.total.toFloat() else 0f,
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
            360f * if (done) 1f else p,
            false,
            Offset(w / 2, w / 2),
            Size(size.width - w, size.height - w),
            style = Stroke(w, cap = StrokeCap.Round),
        )
    }
    MorphText(
        if (done) stringResource(R.string.timer_finished)
        else Durations.clock((t.leftMillis(now) + 999) / 1000),
        style =
            NumberStyle.merge(
                MaterialTheme.typography.titleMedium.copy(fontFamily = NumberStyle.fontFamily)
            ),
        color = Color.White,
        mode = if (done) MorphMode.Letters else MorphMode.Digits,
    )
    Text(
        t.label,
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
