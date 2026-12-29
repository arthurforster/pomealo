package app.mealie.client.ui.screens

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.AiSettings
import app.mealie.client.data.Txt
import app.mealie.client.data.comma
import app.mealie.client.data.plain
import app.mealie.client.data.readable
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.LightOrb
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.fromStart
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.Tile
import kotlinx.coroutines.launch

/**
 * Alle Anbieter sprechen die OpenAI-Schnittstelle. Die Modellnamen sind Vorschläge und frei
 * änderbar.
 */
private enum class Preset(
    @param:StringRes val label: Int,
    val url: String?,
    val model: String,
    val key: Boolean = true,
) {
    OpenAi(R.string.ai_openai, null, "gpt-6.1-terra"),
    Claude(R.string.ai_claude, "https://api.anthropic.com/v1/", "claude-sonnet-5-6"),
    Gemini(R.string.ai_gemini, "https://generativelanguage.googleapis.com/v1beta/openai/", ""),
    Ollama(R.string.ai_ollama, "http://192.168.178.20:11434/v1/", "qwen3-vl:8b", false),
    Other(R.string.ai_other, "https://", ""),
}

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
    fun save(s: AiSettings) {
        val old = ai
        app.store.setAi(s)
        scope.launch {
            runCatching { app.api.saveAiSettings(s) }
                .onSuccess { app.store.setAi(it) }
                .onFailure {
                    app.store.fail(it)
                    old?.let(app.store::setAi)
                }
        }
    }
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
            val s = ai
            if (s != null && user?.canManage == false && user?.admin == false)
                Text(
                    stringResource(R.string.ai_need_group),
                    color = c.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            if (!s?.providers.isNullOrEmpty())
                Column(
                    Modifier.background(c.surfaceContainerLowest, CardShape)
                        .padding(horizontal = 16.dp)
                ) {
                    s.providers.forEachIndexed { i, p ->
                        val a = remember(p.id) { Anchor() }
                        val roles =
                            listOfNotNull(
                                stringResource(R.string.ai_for_text).takeIf {
                                    s.defaultProviderId == p.id
                                },
                                stringResource(R.string.ai_for_photos).takeIf {
                                    s.imageProviderId == p.id
                                },
                                stringResource(R.string.ai_for_videos).takeIf {
                                    s.audioProviderId == p.id
                                },
                            )
                        MenuRow(
                            Ic.Plug,
                            p.name,
                            duo = Tile.Sky,
                            sub =
                                if (roles.isEmpty()) stringResource(R.string.ai_unused)
                                else roles.joinToString(comma),
                            modifier = Modifier.anchor(a),
                            chevron = true,
                            divider = i < s.providers.lastIndex,
                        ) {
                            tray.open(a.rect) { ProviderMenu(p) }
                        }
                    }
                }
            val a = remember { Anchor() }
            PillButton(
                if (s?.providers.isNullOrEmpty()) stringResource(R.string.ai_connect)
                else stringResource(R.string.ai_connect_more),
                Modifier.anchor(a).fillMaxWidth(),
                Ic.Plus,
            ) {
                tray.open(a.rect, c.primary) { ProviderTray() }
            }
            if (s?.aiEnabled == true)
                Row(
                    Modifier.fillMaxWidth()
                        .pressable(scale = 0.98f, role = null) {
                            save(s.copy(enrichNonAiImports = !s.enrichNonAiImports))
                        }
                        .background(c.surfaceContainerLowest, CardShape)
                        .padding(16.dp),
                    Arrangement.spacedBy(14.dp),
                    Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.ai_enrich),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            stringResource(R.string.ai_enrich_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceVariant,
                        )
                    }
                    Toggle(s.enrichNonAiImports)
                }
        }
    }
}

/** Schalter, dessen Knopf sich beim Umlegen in die Länge zieht. */
@Composable
fun Toggle(on: Boolean) {
    val c = MaterialTheme.colorScheme
    val lead by animateFloatAsState(if (on) 1f else 0f, Springs.snappy(), label = "lead")
    val lag by animateFloatAsState(if (on) 1f else 0f, Springs.smooth(), label = "lag")
    Box(
        Modifier.size(48.dp, 27.dp).drawBehind {
            val r = size.height / 2
            val i = 3.dp.toPx()
            val d = size.height - 2 * i
            val run = size.width - size.height
            drawRoundRect(
                lerp(c.surfaceContainerHighest, c.primary, lead.coerceIn(0f, 1f)),
                cornerRadius = CornerRadius(r),
            )
            val l = i + run * minOf(lead, lag)
            val e = i + d + run * maxOf(lead, lag)
            drawRoundRect(
                androidx.compose.ui.graphics.Color.White,
                Offset(fromStart(l, e - l), i),
                androidx.compose.ui.geometry.Size(e - l, d),
                CornerRadius(d / 2),
            )
        }
    )
}

@Composable
private fun ProviderTray() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var preset by remember { mutableStateOf<Preset?>(null) }
    AnimatedContent(
        preset,
        label = "preset",
        transitionSpec = {
            val d = if (targetState != null) ahead else -ahead
            (slideInHorizontally(Springs.offset) { d * it / 4 } +
                fadeIn(Springs.fade())) togetherWith
                (slideOutHorizontally(Springs.offset) { -d * it / 4 } +
                    fadeOut(Springs.fade())) using
                SizeTransform(false) { _, _ -> Springs.size }
        },
    ) { p ->
        if (p == null)
            Column(Modifier.padding(24.dp)) {
                TrayTitle(stringResource(R.string.ai_who))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = 2,
                ) {
                    Preset.entries.forEach { e ->
                        Box(
                            Modifier.weight(1f)
                                .pressable { preset = e }
                                .background(c.surfaceContainer, CardShape)
                                .padding(horizontal = 18.dp, vertical = 20.dp)
                        ) {
                            Text(
                                stringResource(e.label),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }
        else {
            val name = stringResource(p.label)
            val transcription = stringResource(R.string.ai_transcription, name)
            var url by remember { mutableStateOf(p.url.orEmpty()) }
            var key by remember { mutableStateOf("") }
            var model by remember { mutableStateOf(p.model) }
            var show by remember { mutableStateOf(false) }
            var video by remember { mutableStateOf(p == Preset.OpenAi) }
            var busy by remember { mutableStateOf(false) }
            var failed by remember { mutableStateOf<Txt?>(null) }
            val base = url.trim().takeIf { it.isNotEmpty() }
            val k = key.trim().ifEmpty { if (p.key) "" else "ollama" }
            fun go() {
                busy = true
                failed = null
                scope.launch {
                    runCatching {
                        val t = app.api.testAiProvider(name, base, k, model.trim())
                        if (!t.success)
                            failed = t.message?.let(::plain) ?: txt(R.string.ai_test_failed)
                        if (t.success) {
                            val made = app.api.createAiProvider(name, base, k, model.trim())
                            val old = app.api.aiSettings()
                            val audio =
                                if (video && p == Preset.OpenAi)
                                    app.api
                                        .createAiProvider(transcription, base, k, "gpt-transcribe")
                                        .id
                                else null
                            app.api.saveAiSettings(
                                old.copy(
                                    defaultProviderId = old.defaultProviderId ?: made.id,
                                    imageProviderId =
                                        old.imageProviderId
                                            ?: made.id.takeIf { t.supportsImages != false },
                                    audioProviderId = old.audioProviderId ?: audio,
                                )
                            )
                        } else null
                    }
                        .onSuccess {
                            if (it != null) {
                                app.store.setAi(it)
                                app.store.say(R.string.ai_connected, name)
                                tray.close()
                            }
                        }
                        .onFailure { failed = it.readable() }
                    busy = false
                }
            }
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    RoundButton(Ic.ArrowLeft, stringResource(R.string.action_back), size = 42.dp) {
                        preset = null
                    }
                    Text(name, style = MaterialTheme.typography.headlineMedium)
                }
                if (p == Preset.Ollama || p == Preset.Other)
                    Field(
                        url,
                        { url = it },
                        stringResource(R.string.ai_address),
                        icon = Ic.Globe,
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                if (p == Preset.Ollama)
                    Text(
                        stringResource(R.string.ai_address_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceVariant,
                    )
                if (p.key)
                    Field(
                        key,
                        { key = it },
                        stringResource(R.string.ai_key),
                        icon = Ic.KeyRound,
                        visual =
                            if (show) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailing = {
                            Icon(
                                if (show) Ic.EyeOff else Ic.Eye,
                                stringResource(R.string.provider_key_show),
                                pressIcon { show = !show }.size(20.dp),
                                c.onSurfaceVariant,
                            )
                        },
                    )
                Field(
                    model,
                    { model = it },
                    stringResource(R.string.ai_model),
                    icon = Ic.WandSparkles,
                )
                if (p == Preset.OpenAi)
                    Chip(stringResource(R.string.ai_videos), video, icon = Ic.Video) {
                        video = !video
                    }
                AnimatedVisibility(failed != null) {
                    Text(
                        failed?.text().orEmpty(),
                        Modifier.clip(RoundedCornerShape(20.dp))
                            .background(c.tertiaryContainer)
                            .padding(16.dp),
                        c.onTertiaryContainer,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                PillButton(
                    if (failed != null) stringResource(R.string.ai_test_again)
                    else stringResource(R.string.ai_test_connect),
                    Modifier.fillMaxWidth(),
                    enabled = model.isNotBlank() && (!p.key || key.isNotBlank()),
                    loading = busy,
                ) {
                    go()
                }
            }
        }
    }
}
