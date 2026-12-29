package app.mealie.client.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.BuildConfig
import app.mealie.client.data.Statistics
import app.mealie.client.data.ThemeMode
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalThemeSwitch
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.NumberStyle
import kotlinx.coroutines.launch

@Composable
fun MoreTab() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val c = MaterialTheme.colorScheme
    val user by app.store.user.collectAsStateWithLifecycle()
    val ai by app.store.ai.collectAsStateWithLifecycle()
    var stats by remember { mutableStateOf<Statistics?>(null) }
    var version by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { launch { runCatching { app.api.statistics() }.onSuccess { stats = it } }; launch { runCatching { app.api.probe(app.session.baseUrl!!) }.onSuccess { version = it.version } } }
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 160.dp), Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(Modifier.size(84.dp).pressable(scale = 0.9f, label = "Drehen") { scope.launch { spin.animateTo(spin.targetValue + 120f, Springs.bouncy()) } }, Alignment.Center) {
                Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin.value }.clip(MaterialShapes.Cookie9Sided.toShape()).background(c.primary))
                Text(user?.displayName?.take(1)?.uppercase().orEmpty(), style = MaterialTheme.typography.displaySmall, color = c.onPrimary)
            }
            Column {
                Text(user?.displayName.orEmpty(), style = MaterialTheme.typography.displaySmall)
                Text(listOfNotNull(user?.household?.takeIf { it.isNotBlank() }, app.session.baseUrl?.toUri()?.host).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(12.dp)) {
            Stat(stats?.totalRecipes, "Rezepte", c.primaryContainer, c.onPrimaryContainer, Modifier.weight(1.3f))
            Stat(stats?.totalTags, "Tags", c.secondaryContainer, c.onSecondaryContainer, Modifier.weight(1f))
            Stat(stats?.totalUsers, "Köche", c.tertiaryContainer, c.onTertiaryContainer, Modifier.weight(1f))
        }
        Column(Modifier.clip(RoundedCornerShape(32.dp)).background(c.surfaceContainerLowest).padding(horizontal = 18.dp, vertical = 8.dp)) {
            MenuRow(Ic.Salad, "Kochen, was da ist", sub = "Vorschläge aus deinen Vorräten") { nav.go(Route.Finder) }
            MenuRow(Ic.Sparkles, "KI-Anbieter", sub = when (ai?.aiEnabled) { true -> ai?.providers?.firstOrNull { it.id == ai?.defaultProviderId }?.name ?: "Eingerichtet"; false -> "Noch nicht eingerichtet"; null -> null }) { nav.go(Route.Ai) }
            MenuRow(Ic.Globe, "Mealie im Browser", sub = "Verwaltung und Einstellungen") {
                runCatching { androidx.browser.customtabs.CustomTabsIntent.Builder().build().launchUrl(ctx, app.session.baseUrl!!.toUri()) }
            }
        }
        Column(Modifier.clip(RoundedCornerShape(32.dp)).background(c.surfaceContainerLowest).padding(18.dp), Arrangement.spacedBy(14.dp)) {
            Text("Erscheinungsbild", style = MaterialTheme.typography.titleMedium)
            ThemePicker()
        }
        val a = remember { Anchor() }
        PillButton("Abmelden", Modifier.anchor(a).fillMaxWidth(), Ic.LogOut, container = c.surfaceContainerLowest, content = c.error) {
            tray.open(a.rect) {
                Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
                    Text("Wirklich abmelden?", style = MaterialTheme.typography.headlineMedium)
                    Text("Deine Rezepte bleiben auf dem Server.", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                    PillButton("Abmelden", Modifier.fillMaxWidth(), container = c.error, content = c.onError) { tray.close(); app.store.signOut() }
                }
            }
        }
        Text("App ${BuildConfig.VERSION_NAME}" + if (version.isNotBlank()) "   Server $version" else "", Modifier.align(Alignment.CenterHorizontally), c.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Stat(value: Int?, label: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    var shown by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(value) { if (value != null) shown = value }
    Column(modifier.clip(RoundedCornerShape(28.dp)).background(bg).padding(18.dp)) {
        MorphText("$shown", style = NumberStyle.copy(fontSize = MaterialTheme.typography.displaySmall.fontSize), color = fg, mode = MorphMode.Digits)
        Text(label, style = MaterialTheme.typography.titleSmall, color = fg.copy(alpha = 0.8f))
    }
}

@Composable
private fun ThemePicker() {
    val app = LocalApp.current
    val switch = LocalThemeSwitch.current
    val c = MaterialTheme.colorScheme
    val mode by app.session.theme.collectAsStateWithLifecycle()
    val left = remember { Animatable(mode.ordinal.toFloat()) }
    val right = remember { Animatable(mode.ordinal + 1f) }
    LaunchedEffect(mode) {
        val s = mode.ordinal.toFloat(); val fwd = s > left.value
        launch { left.animateTo(s, if (fwd) Springs.smooth() else Springs.snappy()) }; launch { right.animateTo(s + 1, if (fwd) Springs.snappy() else Springs.smooth()) }
    }
    Row(Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(c.surfaceContainerHigh).drawBehind {
        val w = size.width / 3; val i = 5.dp.toPx()
        drawRoundRect(c.onSurface, Offset(left.value * w + i, i), Size((right.value - left.value) * w - 2 * i, size.height - 2 * i), CornerRadius(size.height / 2))
    }) {
        ThemeMode.entries.forEach { m ->
            val a = remember { Anchor() }
            val fg by animateColorAsState(if (m == mode) c.surface else c.onSurface, Springs.fade(), label = "fg")
            Row(Modifier.weight(1f).fillMaxSize().anchor(a).pressable(scale = 0.92f, haptic = HapticFeedbackType.SegmentTick) { if (m != mode) switch.request?.invoke(m, a.rect.center) }, Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                Icon(when (m) { ThemeMode.System -> Ic.SunMoon; ThemeMode.Light -> Ic.Sun; ThemeMode.Dark -> Ic.Moon }, null, Modifier.size(18.dp), fg)
                Text(m.label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
            }
        }
    }
}
