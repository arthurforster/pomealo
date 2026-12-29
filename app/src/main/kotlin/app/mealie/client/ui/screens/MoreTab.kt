package app.mealie.client.ui.screens

import android.content.Context
import android.content.Intent
import android.icu.util.ULocale
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import app.mealie.client.data.User
import app.mealie.client.data.attempt
import app.mealie.client.data.supports
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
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
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.NumberStyle
import app.mealie.client.ui.theme.Tile
import app.mealie.client.ui.theme.luminous
import coil3.compose.AsyncImage
import java.util.Locale

/**
 * Voluntary and without anything in return: giving here unlocks nothing. Google Play requires that
 * for tips, too.
 */
private const val SUPPORT_PAGE = "https://ko-fi.com/arthurforster"

private const val PRIVACY_PAGE = "https://github.com/arthurforster/pomealo/blob/main/PRIVACY"

/**
 * The privacy policy, in German or English. Google Play wants it to be reachable from within the
 * app as well.
 */
internal fun privacyPage(aboutDeletion: Boolean = false): String {
    val german = Locale.getDefault().language == "de"
    val heading = if (german) "#konto-löschen" else "#deleting-your-account"
    return PRIVACY_PAGE + (if (german) ".de.md" else ".md") + if (aboutDeletion) heading else ""
}

internal fun Context.openPage(url: String) {
    runCatching { CustomTabsIntent.Builder().build().launchUrl(this, url.toUri()) }
}

@Composable
fun MoreTab() {
    val app = LocalApp.current
    val user by app.store.user.collectAsStateWithLifecycle()
    var stats by remember { mutableStateOf<Statistics?>(null) }
    val version by app.session.serverText.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { attempt { app.api.statistics() }.onSuccess { stats = it } }

    val scroll = rememberScrollState()
    Pinned(stringResource(R.string.more_title), scroll) { top ->
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = top + 6.dp, bottom = 160.dp)
        ) {
            ProfileHeader(user)
            StatRow(stats)
            KitchenSection(version)
            OrganizeSection()
            HomeSection(user)
            Caption(stringResource(R.string.more_appearance), Modifier.padding(top = 8.dp))
            ThemePicker()
            if (Build.VERSION.SDK_INT >= 33) LanguageRow()
            SupportSection()
            PrivacyRow()
            Spacer(Modifier.height(24.dp))
            SignOutButton()
            Imprint(version)
        }
    }
}

@Composable
private fun ProfileHeader(user: User?) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val c = MaterialTheme.colorScheme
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
            if (user != null)
                AsyncImage(
                    "${app.session.baseUrl}/api/media/users/${user.id}/profile.webp?v=${user.cacheKey}",
                    null,
                    Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
        }
        Column(Modifier.weight(1f)) {
            Text(user?.displayName.orEmpty(), style = MaterialTheme.typography.headlineLarge)
            val household = user?.household?.takeIf { it.isNotBlank() }
            val server = app.session.baseUrl?.toUri()?.host
            Text(
                listOfNotNull(household, server).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant,
            )
        }
        Icon(Ic.ChevronRight, null, Modifier.size(18.dp), c.outline)
    }
}

@Composable
private fun StatRow(stats: Statistics?) =
    Row(
        Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        val equal = Modifier.weight(1f)
        Stat(stats?.totalRecipes, stringResource(R.string.more_stat_recipes), equal)
        Stat(stats?.totalTags, stringResource(R.string.more_stat_tags), equal)
        Stat(stats?.totalUsers, stringResource(R.string.more_stat_users), equal)
    }

@Composable
private fun KitchenSection(version: String) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val context = LocalContext.current
    Caption(stringResource(R.string.more_kitchen))
    Column(
        Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest, CardShape)
            .padding(horizontal = 16.dp)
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
        if (ServerVersion.parse(version) supports Feature.AiProviders) AiRow()
        MenuRow(
            Ic.Globe,
            stringResource(R.string.more_browser),
            duo = Tile.Sky,
            chevron = true,
        ) {
            context.openPage(app.session.baseUrl!!)
        }
    }
}

@Composable
private fun AiRow() {
    val nav = LocalNav.current
    val ai by LocalApp.current.store.ai.collectAsStateWithLifecycle()
    val settings = ai
    val provider = settings?.providers?.firstOrNull { it.id == settings.defaultProviderId }
    MenuRow(
        Ic.Sparkles,
        stringResource(R.string.more_ai),
        duo = Tile.Sand,
        value =
            when (settings?.aiEnabled) {
                true -> provider?.name ?: stringResource(R.string.word_on)
                false -> stringResource(R.string.word_off)
                null -> null
            },
        divider = true,
        chevron = true,
    ) {
        nav.go(Route.Ai)
    }
}

@Composable
private fun OrganizeSection() {
    val nav = LocalNav.current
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
}

@Composable
private fun HomeSection(user: User?) {
    val nav = LocalNav.current
    val admin = user?.admin == true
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
            divider = admin,
            chevron = true,
        ) {
            nav.go(Route.Panel(Route.Sub.Import))
        }
        if (admin)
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
}

/** The language in its own words, and for Chinese also which script it is. */
private fun Locale.ownName(): String {
    // "zh-TW" does not name its script, but implies it.
    val script = ULocale.addLikelySubtags(ULocale.forLocale(this)).script
    val written = Locale.Builder().setLanguage(language).setScript(script).build()
    return (if (language == "zh") written.getDisplayName(this) else getDisplayLanguage(this))
        .replaceFirstChar { it.titlecase(this) }
}

/** Opens Android's own page for the app's language, which exists from Android 13 on. */
@RequiresApi(33)
@Composable
private fun LanguageRow() {
    val app = LocalApp.current
    val context = LocalContext.current
    val locale = Locale.getDefault()
    Group(Modifier.padding(top = 10.dp)) {
        MenuRow(
            Ic.Languages,
            stringResource(R.string.more_language),
            duo = Tile.Sky,
            value = locale.ownName(),
            chevron = true,
        ) {
            val page =
                Intent(
                    Settings.ACTION_APP_LOCALE_SETTINGS,
                    "package:${context.packageName}".toUri(),
                )
            runCatching { context.startActivity(page) }.onFailure(app.store::fail)
        }
    }
}

@Composable
private fun SupportSection() {
    val context = LocalContext.current
    Caption(stringResource(R.string.more_thanks), Modifier.padding(top = 8.dp))
    Group {
        MenuRow(
            Ic.Coffee,
            stringResource(R.string.more_support),
            duo = Tile.Clay,
            sub = stringResource(R.string.more_support_sub),
            chevron = true,
        ) {
            context.openPage(SUPPORT_PAGE)
        }
    }
}

@Composable
private fun PrivacyRow() {
    val context = LocalContext.current
    Group(Modifier.padding(top = 10.dp)) {
        MenuRow(
            Ic.ShieldCheck,
            stringResource(R.string.more_privacy),
            duo = Tile.Green,
            chevron = true,
        ) {
            context.openPage(privacyPage())
        }
    }
}

@Composable
private fun SignOutButton() {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val anchor = remember { Anchor() }
    PillButton(
        stringResource(R.string.more_sign_out),
        Modifier.anchor(anchor).fillMaxWidth(),
        container = c.surfaceContainerLowest,
        content = c.error,
    ) {
        tray.open(anchor.rect) { SignOutTray() }
    }
}

@Composable
private fun SignOutTray() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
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

/** Versions and developer, in small print at the end of the page. */
@Composable
private fun ColumnScope.Imprint(serverVersion: String) {
    val c = MaterialTheme.colorScheme
    Text(
        if (serverVersion.isBlank()) stringResource(R.string.more_version, BuildConfig.VERSION_NAME)
        else stringResource(R.string.more_version_server, BuildConfig.VERSION_NAME, serverVersion),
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
