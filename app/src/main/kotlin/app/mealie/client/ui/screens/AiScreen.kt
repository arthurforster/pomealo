package app.mealie.client.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.AiSettings
import app.mealie.client.data.attempt
import app.mealie.client.data.comma
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.motion.LightOrb
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.fromStart
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.Tile
import kotlinx.coroutines.launch

@Composable
fun AiScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val ai by app.store.ai.collectAsStateWithLifecycle()
    val user by app.store.user.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { app.store.refreshAi() }
    fun save(changed: AiSettings) {
        val before = ai
        app.store.setAi(changed)
        scope.launch {
            attempt { app.api.saveAiSettings(changed) }
                .onSuccess { app.store.setAi(it) }
                .onFailure {
                    app.store.fail(it)
                    before?.let(app.store::setAi)
                }
        }
    }
    val settings = ai
    val connect = remember { Anchor() }
    val scroll = rememberScrollState()
    Pinned(stringResource(R.string.ai_title), scroll, onBack = { nav.back() }) { top ->
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = top, bottom = 24.dp),
            Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        stringResource(R.string.ai_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                    )
                }
                LightOrb(Modifier.size(112.dp))
            }
            if (settings != null && user?.canManage == false && user?.admin == false)
                Text(
                    stringResource(R.string.ai_need_group),
                    color = c.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            if (settings != null && settings.providers.isNotEmpty()) Providers(settings)
            PillButton(
                if (settings?.providers.isNullOrEmpty()) stringResource(R.string.ai_connect)
                else stringResource(R.string.ai_connect_more),
                Modifier.anchor(connect).fillMaxWidth(),
                Ic.Plus,
            ) {
                tray.open(connect.rect, c.primary) { ConnectTray() }
            }
            if (settings?.aiEnabled == true)
                EnrichSwitch(settings.enrichNonAiImports) {
                    save(settings.copy(enrichNonAiImports = !settings.enrichNonAiImports))
                }
        }
    }
}

/** The connected providers and what each of them is used for. */
@Composable
private fun Providers(settings: AiSettings) {
    val tray = LocalTray.current
    Column(
        Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest, CardShape)
            .padding(horizontal = 16.dp)
    ) {
        settings.providers.forEachIndexed { i, provider ->
            val anchor = remember(provider.id) { Anchor() }
            val roles =
                listOf(
                        settings.defaultProviderId to R.string.ai_for_text,
                        settings.imageProviderId to R.string.ai_for_photos,
                        settings.audioProviderId to R.string.ai_for_videos,
                    )
                    .filter { (id, _) -> id == provider.id }
                    .map { (_, role) -> stringResource(role) }
            MenuRow(
                Ic.Plug,
                provider.name,
                duo = Tile.Sky,
                sub =
                    if (roles.isEmpty()) stringResource(R.string.ai_unused)
                    else roles.joinToString(comma),
                modifier = Modifier.anchor(anchor),
                chevron = true,
                divider = i < settings.providers.lastIndex,
            ) {
                tray.open(anchor.rect) { ProviderMenu(provider) }
            }
        }
    }
}

/** Whether recipes that were read without AI are completed by it. */
@Composable
private fun EnrichSwitch(on: Boolean, toggle: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .pressable(scale = 0.98f, role = null, onClick = toggle)
            .background(c.surfaceContainerLowest, CardShape)
            .padding(16.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.ai_enrich), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.ai_enrich_sub),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
            )
        }
        Toggle(on)
    }
}

/** A switch whose knob stretches while it moves. */
@Composable
fun Toggle(on: Boolean) {
    val c = MaterialTheme.colorScheme
    val lead by animateFloatAsState(if (on) 1f else 0f, Springs.snappy(), label = "lead")
    val lag by animateFloatAsState(if (on) 1f else 0f, Springs.smooth(), label = "lag")
    Box(
        Modifier.size(48.dp, 27.dp).drawBehind {
            val inset = 3.dp.toPx()
            val knob = size.height - 2 * inset
            val run = size.width - size.height
            drawRoundRect(
                lerp(c.surfaceContainerHighest, c.primary, lead.coerceIn(0f, 1f)),
                cornerRadius = CornerRadius(size.height / 2),
            )
            val start = inset + run * minOf(lead, lag)
            val end = inset + knob + run * maxOf(lead, lag)
            drawRoundRect(
                Color.White,
                Offset(fromStart(start, end - start), inset),
                Size(end - start, knob),
                CornerRadius(knob / 2),
            )
        }
    )
}
