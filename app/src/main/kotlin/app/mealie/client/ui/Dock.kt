package app.mealie.client.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mealie.client.data.CookTimer
import app.mealie.client.data.Durations
import app.mealie.client.data.ImportState
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.motion.DoughBlob
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.NumberStyle
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Tab(val label: String, val icon: ImageVector) {
    Recipes("Rezepte", Ic.BookOpen), Plan("Planer", Ic.CalendarDays), Shopping("Einkauf", Ic.ShoppingBasket), More("Mehr", Ic.User)
}

private fun slot(t: Tab) = if (t.ordinal < 2) t.ordinal else t.ordinal + 1

/** Schwebende Leiste. Die Markierung hat eine schnelle Vorder- und eine träge Hinterkante und zieht sich beim Wechsel lang. */
@Composable
fun Dock(tab: Tab, onTab: (Tab) -> Unit, onCreate: (Anchor) -> Unit, haze: HazeState, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val dark = LocalDark.current
    val left = remember { Animatable(slot(tab).toFloat()) }
    val right = remember { Animatable(slot(tab) + 1f) }
    LaunchedEffect(tab) {
        val s = slot(tab).toFloat()
        val forward = s > left.value
        launch { left.animateTo(s, if (forward) Springs.smooth() else Springs.snappy()) }
        launch { right.animateTo(s + 1f, if (forward) Springs.snappy() else Springs.smooth()) }
    }
    val glass = remember(c, dark) {
        HazeBlurStyle {
            backgroundColor(c.surface); blurRadius(26.dp); noiseFactor(0f)
            colorEffects(listOf(HazeColorEffect.tint(c.surfaceContainerLowest.copy(alpha = if (dark) 0.72f else 0.76f))))
            fallbackColorEffect(HazeColorEffect.tint(c.surfaceContainerLowest.copy(alpha = 0.97f)))
        }
    }
    Row(
        modifier.widthIn(max = 460.dp).fillMaxWidth().height(70.dp)
            .shadow(if (dark) 0.dp else 18.dp, CircleShape, ambientColor = Color(0x33101810), spotColor = Color(0x40101810))
            .clip(CircleShape).hazeBlur(HazeInput.Backdrop(haze), glass)
            .border(1.dp, c.onSurface.copy(alpha = if (dark) 0.10f else 0.05f), CircleShape)
            .drawBehind {
                val w = size.width / 5f
                val inset = 7.dp.toPx()
                val l = left.value * w + inset; val r = right.value * w - inset
                val stretch = ((r - l) / (w - 2 * inset)).coerceAtLeast(1f)
                val h = (size.height - 2 * inset) / (1f + (stretch - 1f) * 0.16f)
                drawRoundRect(c.onSurface.copy(alpha = 0.085f), Offset(l, (size.height - h) / 2), Size((r - l).coerceAtLeast(0f), h), CornerRadius(h / 2))
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DockItem(Tab.Recipes, tab, onTab, Modifier.weight(1f))
        DockItem(Tab.Plan, tab, onTab, Modifier.weight(1f))
        val a = remember { Anchor() }
        Box(Modifier.weight(1f).fillMaxHeight(), Alignment.Center) {
            Box(
                Modifier.anchor(a).pressable(scale = 0.84f, label = "Rezept anlegen") { onCreate(a) }
                    .semantics { contentDescription = "Rezept anlegen" }.size(54.dp).clip(CircleShape).background(c.primary),
                Alignment.Center,
            ) { Icon(Ic.Plus, null, Modifier.size(26.dp), c.onPrimary) }
        }
        DockItem(Tab.Shopping, tab, onTab, Modifier.weight(1f))
        DockItem(Tab.More, tab, onTab, Modifier.weight(1f))
    }
}

@Composable
private fun DockItem(t: Tab, current: Tab, onTab: (Tab) -> Unit, modifier: Modifier) {
    val on = t == current
    val c = MaterialTheme.colorScheme
    val lift by animateFloatAsState(if (on) 1f else 0f, Springs.bouncy(), label = "lift")
    val tint by animateColorAsState(if (on) c.onSurface else c.onSurfaceVariant, Springs.fade(), label = "tint")
    Column(
        modifier.fillMaxHeight().pressable(scale = 0.88f, haptic = HapticFeedbackType.SegmentTick) { onTab(t) }.semantics { selected = on },
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Icon(t.icon, null, Modifier.size(23.dp).graphicsLayer { translationY = -1.5f.dp.toPx() * lift; val s = 1f + 0.1f * lift; scaleX = s; scaleY = s }, tint)
        Text(t.label, Modifier.padding(top = 3.dp), style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}

/** Sekundentakt für Timer-Anzeigen, ohne pro Bild zu rechnen. */
@Composable
fun rememberNow(active: Boolean): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) { while (active) { now = System.currentTimeMillis(); delay(1000 - now % 1000 + 5) } }
    return now
}

private sealed interface Isle {
    data class Message(val text: String) : Isle
    data class Work(val s: ImportState) : Isle
    data object Timers : Isle
}

/**
 * Die Insel: ein einziges, sich verwandelndes Element für alles, was nebenbei passiert –
 * laufende Timer, KI-Importe und kurze Rückmeldungen.
 */
@Composable
fun Island(
    message: String?, import: ImportState, showImport: Boolean, timers: List<CookTimer>,
    onImport: (Anchor) -> Unit, onTimers: (Anchor) -> Unit, modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val anchor = remember { Anchor() }
    val state: Isle? = when {
        message != null -> Isle.Message(message)
        showImport && import !is ImportState.Idle -> Isle.Work(import)
        timers.isNotEmpty() -> Isle.Timers
        else -> null
    }
    AnimatedContent(
        state, modifier, contentKey = { it?.let { s -> s::class } },
        transitionSpec = {
            (fadeIn(Springs.fade()) + scaleIn(Springs.bouncy(), 0.5f)) togetherWith (fadeOut(Springs.fade()) + scaleOut(Springs.snappy(), 0.6f)) using
                SizeTransform(clip = false) { _, _ -> Springs.size }
        },
        contentAlignment = Alignment.Center, label = "island",
    ) { s ->
        if (s == null) { Box(Modifier.size(1.dp)); return@AnimatedContent }
        val tap: () -> Unit = when (s) { is Isle.Work -> { { onImport(anchor) } }; Isle.Timers -> { { onTimers(anchor) } }; else -> { {} } }
        Row(
            Modifier.anchor(anchor).pressable(enabled = s !is Isle.Message, onClick = tap)
                .shadow(14.dp, RoundedCornerShape(26.dp), spotColor = Color(0x59000000)).clip(RoundedCornerShape(26.dp)).background(c.inverseSurface)
                .padding(horizontal = 16.dp, vertical = 9.dp).widthIn(max = 330.dp),
            Arrangement.spacedBy(11.dp), Alignment.CenterVertically,
        ) {
            when (s) {
                is Isle.Message -> Text(s.text, Modifier.padding(vertical = 5.dp), c.inverseOnSurface, style = MaterialTheme.typography.titleSmall, maxLines = 3)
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
            is ImportState.Done -> Icon(Ic.CircleCheck, null, Modifier.size(24.dp), c.tertiaryContainer)
            is ImportState.Failed -> Icon(Ic.TriangleAlert, null, Modifier.size(22.dp), c.tertiaryContainer)
            else -> DoughBlob(Triple(c.primary, c.tertiaryContainer, c.secondary), Modifier.size(30.dp))
        }
    }
    MorphText(
        when (s) {
            is ImportState.Working -> s.message.trimEnd('.', '…').take(34)
            is ImportState.Done -> "Rezept ist fertig"
            else -> if (failed) "Import hat nicht geklappt" else ""
        },
        style = MaterialTheme.typography.titleSmall, color = c.inverseOnSurface,
    )
}

@Composable
private fun TimerLine(timers: List<CookTimer>) {
    val c = MaterialTheme.colorScheme
    val now = rememberNow(timers.any { !it.paused })
    val t = timers.minBy { it.leftMillis(now) }
    val done = t.done(now)
    val p by animateFloatAsState(if (t.total > 0) t.leftMillis(now) / t.total.toFloat() else 0f, Springs.calm(), label = "p")
    val accent = if (done) c.tertiaryContainer else c.inversePrimary
    Canvas(Modifier.size(26.dp)) {
        val w = 3.6f.dp.toPx()
        drawCircle(c.inverseOnSurface.copy(alpha = 0.18f), size.minDimension / 2 - w / 2, style = Stroke(w))
        drawArc(accent, -90f, 360f * if (done) 1f else p, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
    }
    MorphText(if (done) "Fertig" else Durations.clock((t.leftMillis(now) + 999) / 1000), style = NumberStyle.merge(MaterialTheme.typography.titleMedium.copy(fontFamily = NumberStyle.fontFamily)), color = c.inverseOnSurface, mode = if (done) MorphMode.Letters else MorphMode.Digits)
    Text(t.label, Modifier.widthIn(max = 150.dp), c.inverseOnSurface.copy(alpha = 0.72f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (timers.size > 1) Text("+${timers.size - 1}", style = MaterialTheme.typography.labelMedium, color = c.inverseOnSurface.copy(alpha = 0.72f))
}
