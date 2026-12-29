package app.mealie.client.ui

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.Image
import app.mealie.client.ui.theme.tinted
import app.mealie.client.ui.theme.luminous
import app.mealie.client.ui.theme.glass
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
import app.mealie.client.ui.motion.LightOrb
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

enum class Tab(val label: String, val icon: ImageVector, val solid: ImageVector) {
    Recipes("Rezepte", Ic.BookOpen, Ic.BookSolid), Plan("Planer", Ic.CalendarDays, Ic.CalendarSolid),
    Shopping("Einkauf", Ic.ShoppingBasket, Ic.BasketSolid), More("Mehr", Ic.User, Ic.UserSolid)
}

/**
 * Schwebende Glasleiste, das Plus daneben als eigener Leuchtknopf. Statt einer Markierung wandert ein Lichtfleck
 * unter das aktive Symbol: Vorne eilt er voraus, hinten zieht er nach.
 */
@Composable
fun Dock(tab: Tab, onTab: (Tab) -> Unit, onCreate: (Anchor) -> Unit, haze: HazeState, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val dark = LocalDark.current
    val left = remember { Animatable(tab.ordinal.toFloat()) }
    val right = remember { Animatable(tab.ordinal + 1f) }
    LaunchedEffect(tab) {
        val s = tab.ordinal.toFloat()
        val forward = s > left.value
        launch { left.animateTo(s, if (forward) Springs.smooth() else Springs.snappy()) }
        launch { right.animateTo(s + 1f, if (forward) Springs.snappy() else Springs.smooth()) }
    }
    Row(modifier.widthIn(max = 460.dp).fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).height(62.dp).glass(CircleShape, backdrop = haze).drawBehind {
                val pad = 8.dp.toPx(); val w = (size.width - 2 * pad) / 4f
                val l = pad + left.value * w; val r = pad + right.value * w
                val mid = Offset((l + r) / 2, size.height * 0.40f); val rad = size.height * 0.62f
                scale(((r - l) / (2 * rad) * 1.15f).coerceAtLeast(0.5f), 1f, mid) {
                    drawCircle(Brush.radialGradient(listOf(c.primary.copy(alpha = if (dark) 0.34f else 0.20f), c.primary.copy(alpha = 0f)), mid, rad), rad, mid)
                }
            }.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { Tab.entries.forEach { DockItem(it, tab, onTab, Modifier.weight(1f)) } }
        val a = remember { Anchor() }
        Box(
            Modifier.anchor(a).pressable(scale = 0.88f, label = "Rezept anlegen", light = Color.White.copy(alpha = 0.5f)) { onCreate(a) }
                .semantics { contentDescription = "Rezept anlegen" }.size(62.dp).luminous(c.primary, CircleShape),
            Alignment.Center,
        ) { Icon(Ic.Plus, null, Modifier.size(27.dp), Color.White) }
    }
}

@Composable
private fun DockItem(t: Tab, current: Tab, onTab: (Tab) -> Unit, modifier: Modifier) {
    val on = t == current
    val c = MaterialTheme.colorScheme
    val lit by animateFloatAsState(if (on) 1f else 0f, Springs.bouncy(), label = "lit")
    val tint by animateColorAsState(if (on) c.onSurface else c.onSurface.copy(alpha = 0.80f), Springs.fade(), label = "tint")
    val paper = c.surfaceContainerLowest
    Column(
        modifier.fillMaxHeight().pressable(scale = 0.9f, haptic = HapticFeedbackType.SegmentTick) { onTab(t) }.semantics { selected = on },
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(24.dp).graphicsLayer { val s = 1f + 0.08f * lit; scaleX = s; scaleY = s }) {
            Icon(t.icon, null, Modifier.fillMaxSize().graphicsLayer { alpha = 1f - lit.coerceIn(0f, 1f) }, tint)
            // Die gefüllte Fassung trägt ihre Aussparungen in der Kartenfarbe, deshalb als Bild statt als einfarbiges Symbol.
            Image(rememberVectorPainter(remember(t, tint, paper) { t.solid.tinted(tint, paper) }), null, Modifier.fillMaxSize().graphicsLayer { alpha = lit.coerceIn(0f, 1f) })
        }
        Text(t.label, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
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
    onImport: (Anchor) -> Unit, onTimers: (Anchor) -> Unit, haze: HazeState, modifier: Modifier = Modifier,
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
        // Unterlicht: Violett für die KI, sonst die Akzentfarbe
        val glow = if (s is Isle.Work) Color(0xFF8A6BFF) else c.primary
        Row(
            Modifier.anchor(anchor).pressable(enabled = s !is Isle.Message, corner = 26.dp, light = Color.White.copy(alpha = 0.2f), onClick = tap)
                .glass(RoundedCornerShape(26.dp), tint = Color(0xFF0B0B0D), density = 0.80f, backdrop = haze)
                .drawBehind { drawRect(Brush.verticalGradient(0.55f to Color.Transparent, 1f to glow.copy(alpha = 0.38f))) }
                .padding(horizontal = 16.dp, vertical = 9.dp).widthIn(max = 330.dp),
            Arrangement.spacedBy(11.dp), Alignment.CenterVertically,
        ) {
            when (s) {
                is Isle.Message -> Text(s.text, Modifier.padding(vertical = 5.dp), Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 3)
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
            is ImportState.Working -> s.message.trimEnd('.', '…').take(34)
            is ImportState.Done -> "Rezept ist fertig"
            else -> if (failed) "Import hat nicht geklappt" else ""
        },
        style = MaterialTheme.typography.titleSmall, color = Color.White,
    )
}

@Composable
private fun TimerLine(timers: List<CookTimer>) {
    val c = MaterialTheme.colorScheme
    val now = rememberNow(timers.any { !it.paused })
    val t = timers.minBy { it.leftMillis(now) }
    val done = t.done(now)
    val p by animateFloatAsState(if (t.total > 0) t.leftMillis(now) / t.total.toFloat() else 0f, Springs.calm(), label = "p")
    val accent = if (done) c.secondary else c.inversePrimary
    Canvas(Modifier.size(26.dp)) {
        val w = 3.6f.dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.18f), size.minDimension / 2 - w / 2, style = Stroke(w))
        drawArc(accent, -90f, 360f * if (done) 1f else p, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
    }
    MorphText(if (done) "Fertig" else Durations.clock((t.leftMillis(now) + 999) / 1000), style = NumberStyle.merge(MaterialTheme.typography.titleMedium.copy(fontFamily = NumberStyle.fontFamily)), color = Color.White, mode = if (done) MorphMode.Letters else MorphMode.Digits)
    Text(t.label, Modifier.widthIn(max = 150.dp), Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (timers.size > 1) Text("+${timers.size - 1}", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.72f))
}
