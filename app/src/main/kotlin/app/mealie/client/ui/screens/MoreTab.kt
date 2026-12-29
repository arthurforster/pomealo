package app.mealie.client.ui.screens

import app.mealie.client.ui.theme.Tile
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.luminous
import app.mealie.client.ui.theme.aura
import app.mealie.client.ui.theme.CardShape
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import app.mealie.client.data.Feature
import app.mealie.client.data.ServerVersion
import app.mealie.client.data.Statistics
import app.mealie.client.data.supports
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

/** Freiwillig und ohne Gegenleistung: Wer hier etwas gibt, schaltet nichts frei. Das verlangt auch Google Play für Trinkgeld. */
private const val SUPPORT_PAGE = "https://ko-fi.com/arthurforster"

private fun android.content.Context.openPage(url: String) {
    runCatching { androidx.browser.customtabs.CustomTabsIntent.Builder().build().launchUrl(this, url.toUri()) }
}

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
    val version by app.session.serverText.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { runCatching { app.api.statistics() }.onSuccess { stats = it } }

    val scroll = rememberScrollState()
    Pinned("Mehr", scroll) { top -> Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = top + 6.dp, bottom = 160.dp)) {
        Row(Modifier.fillMaxWidth().pressable(scale = 0.98f, corner = 20.dp, label = "Profil") { nav.go(Route.Panel(Route.Sub.Profile)) }.padding(horizontal = 4.dp, vertical = 4.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).luminous(c.primary, CircleShape).clip(CircleShape), Alignment.Center) {
                Text(user?.displayName?.take(1)?.uppercase().orEmpty(), style = MaterialTheme.typography.headlineLarge, color = c.onPrimary)
                user?.let { coil3.compose.AsyncImage("${app.session.baseUrl}/api/media/users/${it.id}/profile.webp?v=${it.cacheKey}", null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
            }
            Column(Modifier.weight(1f)) {
                Text(user?.displayName.orEmpty(), style = MaterialTheme.typography.headlineLarge)
                Text(listOfNotNull(user?.household?.takeIf { it.isNotBlank() }, app.session.baseUrl?.toUri()?.host).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
            Icon(Ic.ChevronRight, null, Modifier.size(18.dp), c.outline)
        }
        Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp), Arrangement.spacedBy(10.dp)) {
            Stat(stats?.totalRecipes, "Rezepte", Modifier.weight(1f))
            Stat(stats?.totalTags, "Tags", Modifier.weight(1f))
            Stat(stats?.totalUsers, "Köche", Modifier.weight(1f))
        }
        Caption("Küche")
        Column(Modifier.background(c.surfaceContainerLowest, CardShape).padding(horizontal = 16.dp)) {
            MenuRow(Ic.Salad, "Kochen, was da ist", duo = Tile.Leaf, sub = "Vorschläge aus deinen Vorräten", divider = true, chevron = true) { nav.go(Route.Finder) }
            MenuRow(Ic.History, "Verlauf", duo = Tile.Blue, sub = "Was zuletzt gekocht und geändert wurde", divider = true, chevron = true) { nav.go(Route.Panel(Route.Sub.Timeline)) }
            if (ServerVersion.parse(version) supports Feature.AiProviders) MenuRow(Ic.Sparkles, "KI-Anbieter", duo = Tile.Sand, value = when (ai?.aiEnabled) { true -> ai?.providers?.firstOrNull { it.id == ai?.defaultProviderId }?.name ?: "An"; false -> "Aus"; null -> null }, divider = true, chevron = true) { nav.go(Route.Ai) }
            MenuRow(Ic.Globe, "Mealie im Browser", duo = Tile.Sky, chevron = true) {
                ctx.openPage(app.session.baseUrl!!)
            }
        }
        Caption("Ordnung", Modifier.padding(top = 8.dp))
        Group {
            MenuRow(Ic.ListChecks, "Rezepte verwalten", duo = Tile.Orange, sub = "Mehrere auf einmal ändern", divider = true, chevron = true) { nav.go(Route.Panel(Route.Sub.Recipes)) }
            MenuRow(Ic.Library, "Kochbücher", duo = Tile.Clay, divider = true, chevron = true) { nav.go(Route.Panel(Route.Sub.Books)) }
            MenuRow(Ic.Tags, "Kategorien und Zutaten", duo = Tile.Violet, chevron = true) { nav.go(Route.Panel(Route.Sub.Sorting)) }
        }
        Caption("Zuhause", Modifier.padding(top = 8.dp))
        Group {
            MenuRow(Ic.House, "Haushalt", duo = Tile.Leaf, sub = "Menschen, Würfelregeln und Kalender", divider = true, chevron = true) { nav.go(Route.Panel(Route.Sub.Home)) }
            if (user?.canManageHousehold == true || user?.canOrganize == true) MenuRow(Ic.Zap, "Automatik", duo = Tile.Orange, sub = "Benachrichtigungen und andere Programme", divider = true, chevron = true) { nav.go(Route.Panel(Route.Sub.Automation)) }
            MenuRow(Ic.Download, "Rezepte umziehen", duo = Tile.Blue, sub = "Aus Paprika, Tandoor und anderen", divider = user?.admin == true, chevron = true) { nav.go(Route.Panel(Route.Sub.Import)) }
            if (user?.admin == true) MenuRow(Ic.ShieldCheck, "Verwaltung", duo = Tile.Red, sub = "Nutzer, Sicherungen und Server", chevron = true) { nav.go(Route.Panel(Route.Sub.Admin)) }
        }
        Caption("Darstellung", Modifier.padding(top = 8.dp))
        ThemePicker()
        Caption("Danke sagen", Modifier.padding(top = 8.dp))
        Group { MenuRow(Ic.Coffee, "Pomealo unterstützen", duo = Tile.Clay, sub = "Gib Arthur einen Kaffee aus", chevron = true) { ctx.openPage(SUPPORT_PAGE) } }
        androidx.compose.foundation.layout.Spacer(Modifier.height(24.dp))
        val a = remember { Anchor() }
        PillButton("Abmelden", Modifier.anchor(a).fillMaxWidth(), container = c.surfaceContainerLowest, content = c.error) {
            tray.open(a.rect) {
                Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
                    Text("Wirklich abmelden?", style = MaterialTheme.typography.headlineMedium)
                    Text("Deine Rezepte bleiben auf dem Server.", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                    PillButton("Abmelden", Modifier.fillMaxWidth(), container = c.error, content = c.onError) { tray.close(); app.store.signOut() }
                }
            }
        }
        Text("Pomealo ${BuildConfig.VERSION_NAME}" + if (version.isNotBlank()) " · Server $version" else "", Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp), c.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text("Entwickelt von Arthur Forster", Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp), c.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    } }
}

@Composable
private fun Stat(value: Int?, label: String, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    var shown by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(value) { if (value != null) shown = value }
    Column(modifier.background(c.surfaceContainerLowest, CardShape).padding(horizontal = 16.dp, vertical = 14.dp), Arrangement.spacedBy(14.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        MorphText("$shown", style = NumberStyle.copy(fontSize = MaterialTheme.typography.headlineLarge.fontSize), color = c.onSurface, mode = MorphMode.Digits)
    }
}

@Composable
private fun ThemePicker() {
    val app = LocalApp.current
    val switch = LocalThemeSwitch.current
    val c = MaterialTheme.colorScheme
    val mode by app.session.theme.collectAsStateWithLifecycle()
    val knob = if (LocalDark.current) c.surfaceContainerHighest else c.surfaceContainerLowest
    val left = remember { Animatable(mode.ordinal.toFloat()) }
    val right = remember { Animatable(mode.ordinal + 1f) }
    LaunchedEffect(mode) {
        val s = mode.ordinal.toFloat(); val fwd = s > left.value
        launch { left.animateTo(s, if (fwd) Springs.smooth() else Springs.snappy()) }; launch { right.animateTo(s + 1, if (fwd) Springs.snappy() else Springs.smooth()) }
    }
    Row(Modifier.fillMaxWidth().height(50.dp).background(c.surfaceContainerHigh, CircleShape).drawBehind {
        val w = size.width / 3; val i = 4.dp.toPx()
        drawRoundRect(knob, Offset(left.value * w + i, i), Size((right.value - left.value) * w - 2 * i, size.height - 2 * i), CornerRadius(size.height / 2))
    }) {
        ThemeMode.entries.forEach { m ->
            val a = remember { Anchor() }
            val fg by animateColorAsState(if (m == mode) c.onSurface else c.onSurfaceVariant, Springs.fade(), label = "fg")
            Row(Modifier.weight(1f).fillMaxSize().anchor(a).pressable(scale = 0.92f, haptic = HapticFeedbackType.SegmentTick) { switch.request?.invoke(m, a.rect.center) }, Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                Icon(when (m) { ThemeMode.System -> Ic.SunMoon; ThemeMode.Light -> Ic.Sun; ThemeMode.Dark -> Ic.Moon }, null, Modifier.size(18.dp), fg)
                Text(m.label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
            }
        }
    }
}
