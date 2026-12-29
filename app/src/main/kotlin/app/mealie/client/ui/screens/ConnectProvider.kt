package app.mealie.client.ui.screens

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.AiSettings
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.plain
import app.mealie.client.data.readable
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic

/** All of them speak the same interface. The models are suggestions and free to change. */
private enum class Preset(
    @param:StringRes val label: Int,
    val url: String?,
    val model: String,
    val key: Boolean = true,
) {
    OpenAi(R.string.ai_openai, null, "gpt-6.1-terra"),
    Claude(R.string.ai_claude, "https://api.anthropic.com/v1/", "claude-sonnet-5-6"),
    Gemini(R.string.ai_gemini, "https://generativelanguage.googleapis.com/v1beta/openai/", ""),
    Ollama(R.string.ai_ollama, "http://192.168.1.20:11434/v1/", "qwen3-vl:8b", false),
    Other(R.string.ai_other, "https://", ""),
}

/** Choose a provider, then fill in what it needs. */
@Composable
internal fun ConnectTray() {
    var preset by remember { mutableStateOf<Preset?>(null) }
    AnimatedContent(
        preset,
        label = "preset",
        transitionSpec = {
            val direction = if (targetState != null) ahead else -ahead
            (slideInHorizontally(Springs.offset) { direction * it / 4 } +
                fadeIn(Springs.fade())) togetherWith
                (slideOutHorizontally(Springs.offset) { -direction * it / 4 } +
                    fadeOut(Springs.fade())) using
                SizeTransform(false) { _, _ -> Springs.size }
        },
    ) { chosen ->
        if (chosen == null) PresetTiles { preset = it } else ConnectForm(chosen) { preset = null }
    }
}

@Composable
private fun PresetTiles(choose: (Preset) -> Unit) =
    Column(Modifier.padding(24.dp)) {
        TrayTitle(stringResource(R.string.ai_who))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            maxItemsInEachRow = 2,
        ) {
            Preset.entries.forEach { preset ->
                Box(
                    Modifier.weight(1f)
                        .pressable { choose(preset) }
                        .background(MaterialTheme.colorScheme.surfaceContainer, CardShape)
                        .padding(horizontal = 18.dp, vertical = 20.dp)
                ) {
                    Text(
                        stringResource(preset.label),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }

@Composable
private fun ConnectForm(preset: Preset, back: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val scope = rememberCoroutineScope()
    val name = stringResource(preset.label)
    val transcription = stringResource(R.string.ai_transcription, name)
    var url by remember { mutableStateOf(preset.url.orEmpty()) }
    var key by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(preset.model) }
    var video by remember { mutableStateOf(preset == Preset.OpenAi) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<Txt?>(null) }
    fun connect() {
        // A provider that needs no key gets a placeholder instead.
        val access =
            Access(
                url.trim().ifEmpty { null },
                key.trim().ifEmpty { if (preset.key) "" else "ollama" },
            )
        failed = null
        scope.launchBusy({ busy = it }) {
            attempt {
                val test = app.api.testAiProvider(name, access.url, access.key, model.trim())
                if (test.success)
                    app.connect(
                        access,
                        name,
                        model.trim(),
                        test.supportsImages != false,
                        transcription.takeIf { video && preset == Preset.OpenAi },
                    )
                else {
                    failed = test.message?.let(::plain) ?: txt(R.string.ai_test_failed)
                    null
                }
            }
                .onSuccess { settings ->
                    if (settings != null) {
                        app.store.setAi(settings)
                        app.store.say(R.string.ai_connected, name)
                        tray.close()
                    }
                }
                .onFailure { failed = it.readable() }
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
            RoundButton(
                Ic.ArrowLeft,
                stringResource(R.string.action_back),
                size = 42.dp,
                onClick = back,
            )
            Text(name, style = MaterialTheme.typography.headlineMedium)
        }
        if (preset == Preset.Ollama || preset == Preset.Other)
            AddressField(url, withHint = preset == Preset.Ollama) { url = it }
        if (preset.key) KeyField(key) { key = it }
        Field(model, { model = it }, stringResource(R.string.ai_model), icon = Ic.WandSparkles)
        if (preset == Preset.OpenAi)
            Chip(stringResource(R.string.ai_videos), video, icon = Ic.Video) { video = !video }
        Problem(failed)
        PillButton(
            if (failed != null) stringResource(R.string.ai_test_again)
            else stringResource(R.string.ai_test_connect),
            Modifier.fillMaxWidth(),
            enabled = model.isNotBlank() && (!preset.key || key.isNotBlank()),
            loading = busy,
            onClick = ::connect,
        )
    }
}

/** Where a provider is and how it lets Mealie in. */
private class Access(val url: String?, val key: String)

/**
 * Sets a provider up and hands it every job nobody does yet. With a [transcription] name it is set
 * up a second time, to listen to videos.
 */
private suspend fun MealieApp.connect(
    access: Access,
    name: String,
    model: String,
    readsImages: Boolean,
    transcription: String?,
): AiSettings {
    val made = api.createAiProvider(name, access.url, access.key, model)
    val before = api.aiSettings()
    val audio = transcription?.let {
        api.createAiProvider(it, access.url, access.key, "gpt-transcribe").id
    }
    return api.saveAiSettings(
        before.copy(
            defaultProviderId = before.defaultProviderId ?: made.id,
            imageProviderId = before.imageProviderId ?: made.id.takeIf { readsImages },
            audioProviderId = before.audioProviderId ?: audio,
        )
    )
}

/** The address of a provider, with a hint for those that run at home. */
@Composable
private fun AddressField(url: String, withHint: Boolean, onChange: (String) -> Unit) {
    Field(
        url,
        onChange,
        stringResource(R.string.ai_address),
        icon = Ic.Globe,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri),
    )
    if (withHint)
        Text(
            stringResource(R.string.ai_address_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
}

@Composable
private fun KeyField(key: String, onChange: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    Field(
        key,
        onChange,
        stringResource(R.string.ai_key),
        icon = Ic.KeyRound,
        visual = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailing = { ShowKeyIcon(show) { show = !show } },
    )
}

@Composable
private fun ColumnScope.Problem(problem: Txt?) {
    val c = MaterialTheme.colorScheme
    AnimatedVisibility(problem != null) {
        Text(
            problem?.text().orEmpty(),
            Modifier.clip(RoundedCornerShape(20.dp)).background(c.tertiaryContainer).padding(16.dp),
            c.onTertiaryContainer,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
