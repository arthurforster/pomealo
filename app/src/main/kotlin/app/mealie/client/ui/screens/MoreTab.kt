package app.mealie.client.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.BuildConfig
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.Quantities
import app.mealie.client.data.ServerVersion
import app.mealie.client.data.Statistics
import app.mealie.client.data.ThemeMode
import app.mealie.client.data.supports
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalThemeSwitch
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.shrink
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.fromStart
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.NumberStyle
import app.mealie.client.ui.theme.Tile
import app.mealie.client.ui.theme.luminous
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Freiwillig und ohne Gegenleistung: Wer hier etwas gibt, schaltet nichts frei. Das verlangt auch
 * Google Play für Trinkgeld.
 */
private const val SUPPORT_PAGE = "https://ko-fi.com/arthurforster"

private fun android.content.Context.openPage(url: String) {
    runCatching {
        androidx.browser.customtabs.CustomTabsIntent.Builder().build().launchUrl(this, url.toUri())
    }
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
    Pinned(stringResource(R.string.more_title), scroll) { top ->
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = top + 6.dp, bottom = 160.dp)
        ) {
            Row(
                Modifier.fillMaxWidth()
                    .pressable(
                        scale = 0.98f,
                        corner = 20.dp,
                        label = stringResource(R.string.more_profile),
                    ) {
                        nav.go(Route.Panel(Route.Sub.Profile))
                    }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                Arrangement.spacedBy(16.dp),
                Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(64.dp).luminous(c.primary, CircleShape).clip(CircleShape),
                    Alignment.Center,
                ) {
                    Text(
                        user?.displayName?.take(1)?.uppercase().orEmpty(),
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.onPrimary,
                    )
                    user?.let {
                        coil3.compose.AsyncImage(
                            "${app.session.baseUrl}/api/media/users/${it.id}/profile.webp?v=${it.cacheKey}",
                            null,
                            Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        user?.displayName.orEmpty(),
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(
                        listOfNotNull(
                                user?.household?.takeIf { it.isNotBlank() },
                                app.session.baseUrl?.toUri()?.host,
                            )
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                    )
                }
                Icon(Ic.ChevronRight, null, Modifier.size(18.dp), c.outline)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp),
                Arrangement.spacedBy(10.dp),
            ) {
                Stat(
                    stats?.totalRecipes,
                    stringResource(R.string.more_stat_recipes),
                    Modifier.weight(1f),
                )
                Stat(stats?.totalTags, stringResource(R.string.more_stat_tags), Modifier.weight(1f))
                Stat(
                    stats?.totalUsers,
                    stringResource(R.string.more_stat_users),
                    Modifier.weight(1f),
                )
            }
            Caption(stringResource(R.string.more_kitchen))
            Column(
                Modifier.background(c.surfaceContainerLowest, CardShape).padding(horizontal = 16.dp)
            ) {
                MenuRow(
                    Ic.Salad,
                    stringResource(R.string.more_finder),
                    duo = Tile.Leaf,
                    sub = stringResource(R.string.more_finder_sub),
                    divider = true,
                    chevron = true,
                ) {
                    nav.go(Route.Finder)
                }
                MenuRow(
                    Ic.History,
                    stringResource(R.string.more_timeline),
                    duo = Tile.Blue,
                    sub = stringResource(R.string.more_timeline_sub),
                    divider = true,
                    chevron = true,
                ) {
                    nav.go(Route.Panel(Route.Sub.Timeline))
                }
                if (ServerVersion.parse(version) supports Feature.AiProviders)
                    MenuRow(
                        Ic.Sparkles,
                        stringResource(R.string.more_ai),
                        duo = Tile.Sand,
                        value =
                            when (ai?.aiEnabled) {
                                true ->
                                    ai?.providers
                                        ?.firstOrNull { it.id == ai?.defaultProviderId }
                                        ?.name ?: stringResource(R.string.word_on)
                                false -> stringResource(R.string.word_off)
                                null -> null
                            },
                        divider = true,
                        chevron = true,
                    ) {
                        nav.go(Route.Ai)
                    }
                MenuRow(
                    Ic.Globe,
                    stringResource(R.string.more_browser),
                    duo = Tile.Sky,
                    chevron = true,
                ) {
                    ctx.openPage(app.session.baseUrl!!)
                }
            }
            Caption(stringResource(R.string.more_organize), Modifier.padding(top = 8.dp))
            Group {
                MenuRow(
                    Ic.ListChecks,
                    stringResource(R.string.more_manage_recipes),
                    duo = Tile.Orange,
                    sub = stringResource(R.string.more_manage_recipes_sub),
                    divider = true,
                    chevron = true,
                ) {
                    nav.go(Route.Panel(Route.Sub.Recipes))
                }
                MenuRow(
                    Ic.Library,
                    stringResource(R.string.more_cookbooks),
                    duo = Tile.Clay,
                    divider = true,
                    chevron = true,
                ) {
                    nav.go(Route.Panel(Route.Sub.Books))
                }
                MenuRow(
                    Ic.Tags,
                    stringResource(R.string.more_sorting),
                    duo = Tile.Violet,
                    chevron = true,
                ) {
                    nav.go(Route.Panel(Route.Sub.Sorting))
                }
            }
            Caption(stringResource(R.string.more_home), Modifier.padding(top = 8.dp))
            Group {
                MenuRow(
                    Ic.House,
                    stringResource(R.string.more_household),
                    duo = Tile.Leaf,
                    sub = stringResource(R.string.more_household_sub),
                    divider = true,
                    chevron = true,
                ) {
                    nav.go(Route.Panel(Route.Sub.Home))
                }
                if (user?.canManageHousehold == true || user?.canOrganize == true)
                    MenuRow(
                        Ic.Zap,
                        stringResource(R.string.more_automation),
                        duo = Tile.Orange,
                        sub = stringResource(R.string.more_automation_sub),
                        divider = true,
                        chevron = true,
                    ) {
                        nav.go(Route.Panel(Route.Sub.Automation))
                    }
                MenuRow(
                    Ic.Download,
                    stringResource(R.string.more_import),
                    duo = Tile.Blue,
                    sub = stringResource(R.string.more_import_sub),
                    divider = user?.admin == true,
                    chevron = true,
                ) {
                    nav.go(Route.Panel(Route.Sub.Import))
                }
                if (user?.admin == true)
                    MenuRow(
                        Ic.ShieldCheck,
                        stringResource(R.string.more_admin),
                        duo = Tile.Red,
                        sub = stringResource(R.string.more_admin_sub),
                        chevron = true,
                    ) {
                        nav.go(Route.Panel(Route.Sub.Admin))
                    }
            }
            Caption(stringResource(R.string.more_appearance), Modifier.padding(top = 8.dp))
            ThemePicker()
            if (Build.VERSION.SDK_INT >= 33)
                Group(Modifier.padding(top = 10.dp)) {
                    MenuRow(
                        Ic.Languages,
                        stringResource(R.string.more_language),
                        duo = Tile.Sky,
                        value =
                            Locale.getDefault().let {
                                it.getDisplayLanguage(it).replaceFirstChar { x -> x.titlecase(it) }
                            },
                        chevron = true,
                    ) {
                        runCatching {
                                ctx.startActivity(
                                    Intent(
                                        Settings.ACTION_APP_LOCALE_SETTINGS,
                                        "package:${ctx.packageName}".toUri(),
                                    )
                                )
                            }
                            .onFailure(app.store::fail)
                    }
                }
            Caption(stringResource(R.string.more_thanks), Modifier.padding(top = 8.dp))
            Group {
                MenuRow(
                    Ic.Coffee,
                    stringResource(R.string.more_support),
                    duo = Tile.Clay,
                    sub = stringResource(R.string.more_support_sub),
                    chevron = true,
                ) {
                    ctx.openPage(SUPPORT_PAGE)
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(24.dp))
            val a = remember { Anchor() }
            PillButton(
                stringResource(R.string.more_sign_out),
                Modifier.anchor(a).fillMaxWidth(),
                container = c.surfaceContainerLowest,
                content = c.error,
            ) {
                tray.open(a.rect) {
                    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
                        Text(
                            stringResource(R.string.more_sign_out_title),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            stringResource(R.string.more_sign_out_text),
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.onSurfaceVariant,
                        )
                        PillButton(
                            stringResource(R.string.more_sign_out),
                            Modifier.fillMaxWidth(),
                            container = c.error,
                            content = c.onError,
                        ) {
                            tray.close()
                            app.store.signOut()
                        }
                    }
                }
            }
            Text(
                if (version.isBlank())
                    stringResource(R.string.more_version, BuildConfig.VERSION_NAME)
                else
                    stringResource(R.string.more_version_server, BuildConfig.VERSION_NAME, version),
                Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp),
                c.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                stringResource(R.string.more_developer),
                Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp),
                c.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun Stat(value: Int?, label: String, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    var shown by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(value) { if (value != null) shown = value }
    Column(
        modifier
            .background(c.surfaceContainerLowest, CardShape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Text(
            label,
            Modifier.shrink(),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MorphText(
            Quantities.number(shown.toDouble(), 0),
            style = NumberStyle.copy(fontSize = MaterialTheme.typography.headlineLarge.fontSize),
            color = c.onSurface,
            mode = MorphMode.Digits,
        )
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
        val s = mode.ordinal.toFloat()
        val fwd = s > left.value
        launch { left.animateTo(s, if (fwd) Springs.smooth() else Springs.snappy()) }
        launch { right.animateTo(s + 1, if (fwd) Springs.snappy() else Springs.smooth()) }
    }
    Row(
        Modifier.fillMaxWidth()
            .height(50.dp)
            .background(c.surfaceContainerHigh, CircleShape)
            .drawBehind {
                val w = size.width / 3
                val i = 4.dp.toPx()
                val b = (right.value - left.value) * w - 2 * i
                drawRoundRect(
                    knob,
                    Offset(fromStart(left.value * w + i, b), i),
                    Size(b, size.height - 2 * i),
                    CornerRadius(size.height / 2),
                )
            }
    ) {
        ThemeMode.entries.forEach { m ->
            val a = remember { Anchor() }
            val fg by
                animateColorAsState(
                    if (m == mode) c.onSurface else c.onSurfaceVariant,
                    Springs.fade(),
                    label = "fg",
                )
            Row(
                Modifier.weight(1f)
                    .fillMaxSize()
                    .anchor(a)
                    .pressable(scale = 0.92f, haptic = HapticFeedbackType.SegmentTick) {
                        switch.request?.invoke(m, a.rect.center)
                    }
                    .padding(horizontal = 10.dp),
                Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                Alignment.CenterVertically,
            ) {
                Icon(
                    when (m) {
                        ThemeMode.System -> Ic.SunMoon
                        ThemeMode.Light -> Ic.Sun
                        ThemeMode.Dark -> Ic.Moon
                    },
                    null,
                    Modifier.size(18.dp),
                    fg,
                )
                Text(
                    stringResource(m.label),
                    Modifier.weight(1f, false).shrink(),
                    style = MaterialTheme.typography.labelLarge,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
