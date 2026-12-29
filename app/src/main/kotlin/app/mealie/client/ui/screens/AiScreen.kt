package app.mealie.client.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.data.AiProviderSummary
import app.mealie.client.data.AiSettings
import app.mealie.client.data.AiTestResult
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.motion.DoughBlob
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch

/** Alle Anbieter sprechen die OpenAI-Schnittstelle. Die Modellnamen sind Vorschläge und frei änderbar. */
private enum class Preset(val label: String, val url: String?, val model: String, val key: Boolean = true) {
    OpenAi("OpenAI", null, "gpt-6.1-terra"),
    Claude("Claude", "https://api.anthropic.com/v1/", "claude-sonnet-5-6"),
    Gemini("Gemini", "https://generativelanguage.googleapis.com/v1beta/openai/", ""),
    Ollama("Ollama", "http://192.168.178.20:11434/v1/", "qwen3-vl:8b", false),
    Other("Anderer", "https://", ""),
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
        val old = ai; app.store.setAi(s)
        scope.launch { runCatching { app.api.saveAiSettings(s) }.onSuccess { app.store.setAi(it) }.onFailure { app.store.fail(it); old?.let(app.store::setAi) } }
    }
    Column(Modifier.fillMaxSize().background(c.background).verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(16.dp), Arrangement.spacedBy(16.dp)) {
        RoundButton(Ic.ArrowLeft, "Zurück") { nav.back() }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                Text("KI-Küche", style = MaterialTheme.typography.displaySmall)
                Text("Dein Mealie-Server spricht direkt mit dem Anbieter. Der Schlüssel liegt nur dort, nicht in der App.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
            DoughBlob(Triple(c.primary, c.tertiaryContainer, c.secondary), Modifier.size(104.dp))
        }
        val s = ai
        if (s != null && user?.canManage == false && user?.admin == false) Text("Anbieter kann nur verwalten, wer die Gruppe verwalten darf.", color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        s?.providers?.forEach { p ->
            val a = remember(p.id) { Anchor() }
            Row(Modifier.anchor(a).pressable(scale = 0.98f) { tray.open(a.rect) { ProviderMenu(p) } }.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.surfaceContainerLowest).padding(18.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(c.primaryContainer), Alignment.Center) { Icon(Ic.Plug, null, Modifier.size(20.dp), c.onPrimaryContainer) }
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.titleMedium)
                    val roles = listOfNotNull("Texte".takeIf { s.defaultProviderId == p.id }, "Fotos".takeIf { s.imageProviderId == p.id }, "Videos".takeIf { s.audioProviderId == p.id })
                    MorphText(if (roles.isEmpty()) "Nicht verwendet" else roles.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
                Icon(Ic.Ellipsis, null, Modifier.size(20.dp), c.onSurfaceVariant)
            }
        }
        val a = remember { Anchor() }
        PillButton(if (s?.providers.isNullOrEmpty()) "Anbieter verbinden" else "Weiteren Anbieter verbinden", Modifier.anchor(a).fillMaxWidth(), Ic.Plus) { tray.open(a.rect, c.primary) { ProviderTray() } }
        if (s?.aiEnabled == true) Row(Modifier.fillMaxWidth().pressable(scale = 0.98f, role = null) { save(s.copy(enrichNonAiImports = !s.enrichNonAiImports)) }.clip(RoundedCornerShape(28.dp)).background(c.surfaceContainerLowest).padding(18.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Importe verfeinern", style = MaterialTheme.typography.titleMedium)
                Text("Ordnet auch bei normalen Links Zutaten den Schritten zu und ergänzt Zeiten.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            Toggle(s.enrichNonAiImports)
        }
    }
}

/** Schalter, dessen Knopf sich beim Umlegen in die Länge zieht. */
@Composable
fun Toggle(on: Boolean) {
    val c = MaterialTheme.colorScheme
    val lead by animateFloatAsState(if (on) 1f else 0f, Springs.snappy(), label = "lead")
    val lag by animateFloatAsState(if (on) 1f else 0f, Springs.smooth(), label = "lag")
    Box(Modifier.size(54.dp, 32.dp).drawBehind {
        val r = size.height / 2; val i = 4.dp.toPx(); val d = size.height - 2 * i; val run = size.width - size.height
        drawRoundRect(lerp(c.outlineVariant, c.primary, lead.coerceIn(0f, 1f)), cornerRadius = CornerRadius(r))
        val l = i + run * minOf(lead, lag); val e = i + d + run * maxOf(lead, lag)
        drawRoundRect(c.surfaceContainerLowest, Offset(l, i), androidx.compose.ui.geometry.Size(e - l, d), CornerRadius(d / 2))
    })
}

@Composable
private fun ProviderMenu(p: AiProviderSummary) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val scope = rememberCoroutineScope()
    val ai by app.store.ai.collectAsStateWithLifecycle()
    val s = ai ?: return
    fun save(n: AiSettings) { app.store.setAi(n); scope.launch { runCatching { app.api.saveAiSettings(n) }.onSuccess { app.store.setAi(it) }.onFailure { app.store.fail(it); app.store.refreshAi() } } }
    Column(Modifier.padding(24.dp)) {
        TrayTitle(p.name)
        MenuRow(Ic.Type, "Für Texte und Links", trailing = { Toggle(s.defaultProviderId == p.id) }) { save(s.copy(defaultProviderId = if (s.defaultProviderId == p.id) null else p.id)) }
        MenuRow(Ic.Camera, "Für Fotos", trailing = { Toggle(s.imageProviderId == p.id) }) { save(s.copy(imageProviderId = if (s.imageProviderId == p.id) null else p.id)) }
        MenuRow(Ic.Video, "Für Videos", sub = "Braucht ein Modell zur Transkription", trailing = { Toggle(s.audioProviderId == p.id) }) { save(s.copy(audioProviderId = if (s.audioProviderId == p.id) null else p.id)) }
        MenuRow(Ic.Trash, "Entfernen", MaterialTheme.colorScheme.error) {
            app.scope.launch { runCatching { app.api.deleteAiProvider(p.id) }.onFailure(app.store::fail); app.store.refreshAi() }; tray.close()
        }
    }
}

@Composable
private fun ProviderTray() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var preset by remember { mutableStateOf<Preset?>(null) }
    AnimatedContent(preset, label = "preset", transitionSpec = {
        val d = if (targetState != null) 1 else -1
        (slideInHorizontally(Springs.offset) { d * it / 4 } + fadeIn(Springs.fade())) togetherWith (slideOutHorizontally(Springs.offset) { -d * it / 4 } + fadeOut(Springs.fade())) using SizeTransform(false) { _, _ -> Springs.size }
    }) { p ->
        if (p == null) Column(Modifier.padding(24.dp)) {
            TrayTitle("Wer kocht mit?")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 2) {
                Preset.entries.forEach { e ->
                    Box(Modifier.weight(1f).pressable { preset = e }.clip(RoundedCornerShape(24.dp)).background(if (e == Preset.Other) c.surfaceContainerHigh else c.primaryContainer).padding(20.dp)) {
                        Text(e.label, style = MaterialTheme.typography.titleLarge, color = if (e == Preset.Other) c.onSurface else c.onPrimaryContainer)
                    }
                }
            }
        } else {
            var url by remember { mutableStateOf(p.url.orEmpty()) }
            var key by remember { mutableStateOf("") }
            var model by remember { mutableStateOf(p.model) }
            var show by remember { mutableStateOf(false) }
            var video by remember { mutableStateOf(p == Preset.OpenAi) }
            var busy by remember { mutableStateOf(false) }
            var result by remember { mutableStateOf<AiTestResult?>(null) }
            val base = url.trim().takeIf { it.isNotEmpty() }
            val k = key.trim().ifEmpty { if (p.key) "" else "ollama" }
            fun go() {
                busy = true; result = null
                scope.launch {
                    runCatching {
                        val t = app.api.testAiProvider(p.label, base, k, model.trim())
                        result = t
                        if (t.success) {
                            val made = app.api.createAiProvider(p.label, base, k, model.trim())
                            val old = app.api.aiSettings()
                            val audio = if (video && p == Preset.OpenAi) app.api.createAiProvider("${p.label} Transkription", base, k, "gpt-transcribe").id else null
                            app.api.saveAiSettings(old.copy(defaultProviderId = old.defaultProviderId ?: made.id, imageProviderId = old.imageProviderId ?: made.id.takeIf { t.supportsImages != false }, audioProviderId = old.audioProviderId ?: audio))
                        } else null
                    }.onSuccess { if (it != null) { app.store.setAi(it); app.store.say("${p.label} ist verbunden"); tray.close() } }
                        .onFailure { result = AiTestResult(false, it.readable()) }
                    busy = false
                }
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    RoundButton(Ic.ArrowLeft, "Zurück", size = 42.dp) { preset = null }
                    Text(p.label, style = MaterialTheme.typography.headlineMedium)
                }
                if (p == Preset.Ollama || p == Preset.Other) Field(url, { url = it }, "Adresse", icon = Ic.Globe, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri))
                if (p == Preset.Ollama) Text("Die Adresse muss vom Mealie-Server aus erreichbar sein.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                if (p.key) Field(key, { key = it }, "API-Schlüssel", icon = Ic.KeyRound, visual = if (show) VisualTransformation.None else PasswordVisualTransformation(), keyboard = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailing = { Icon(if (show) Ic.EyeOff else Ic.Eye, "Schlüssel zeigen", pressIcon { show = !show }.size(20.dp), c.onSurfaceVariant) })
                Field(model, { model = it }, "Modellname", icon = Ic.WandSparkles)
                if (p == Preset.OpenAi) Chip("Auch Videos verstehen", video, icon = Ic.Video) { video = !video }
                AnimatedVisibility(result?.success == false) {
                    Text(result?.message ?: "Der Test ist fehlgeschlagen.", Modifier.clip(RoundedCornerShape(20.dp)).background(c.tertiaryContainer).padding(16.dp), c.onTertiaryContainer, style = MaterialTheme.typography.bodyMedium)
                }
                PillButton(if (result?.success == false) "Erneut prüfen" else "Prüfen und verbinden", Modifier.fillMaxWidth(), enabled = model.isNotBlank() && (!p.key || key.isNotBlank()), loading = busy) { go() }
            }
        }
    }
}
