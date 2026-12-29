package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.attempt
import app.mealie.client.data.flag
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.str
import app.mealie.client.data.strOrNull
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Dot
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.SaveButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.serialization.json.JsonObject

/** Title and explanation for the prompts this app knows. */
private val PromptNames =
    mapOf(
        "recipes.build-recipe" to (R.string.prompt_build to R.string.prompt_build_sub),
        "recipes.enrich-instructions" to (R.string.prompt_enrich to R.string.prompt_enrich_sub),
        "recipes.parse-recipe-ingredients" to (R.string.prompt_parse to R.string.prompt_parse_sub),
        "recipes.parse-recipe-video" to (R.string.prompt_video to R.string.prompt_video_sub),
        "recipes.resolve-organizers" to (R.string.prompt_organize to R.string.prompt_organize_sub),
        "recipes.translate-recipe" to (R.string.prompt_translate to R.string.prompt_translate_sub),
        "system.compile-source" to (R.string.prompt_source to R.string.prompt_source_sub),
        "system.transcribe-audio" to (R.string.prompt_audio to R.string.prompt_audio_sub),
    )

/** Finds the texts for a prompt, whether its name is written with a dot or a dash. */
private fun promptTitle(name: String) =
    PromptNames[name.replaceFirst("recipes-", "recipes.").replaceFirst("system-", "system.")]

/** One's own instructions for every request, and the prompt of each task. */
@Composable
fun PromptsScreen() {
    val app = LocalApp.current
    val load = rememberLoad("prompts") { one("groups/ai-providers/prompts") }
    var text by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val saved = load.value?.str("globalInstructions").orEmpty()
    if (text == null && load.value != null) text = saved
    fun save(instructions: String) =
        app.scope.launchBusy({ busy = it }) {
            val path = "groups/ai-providers/prompts/global"
            attempt {
                    val answer =
                        if (instructions.isEmpty()) app.api.call("DELETE", path)
                        else
                            app.api.call(
                                "PUT",
                                path,
                                json("mode" to "append", "content" to instructions),
                            )
                    answer as JsonObject
                }
                .onSuccess {
                    load.show(it)
                    app.store.say(R.string.message_saved)
                }
                .onFailure(app.store::fail)
        }
    LoadPage(
        stringResource(R.string.prompts_title),
        load,
        actions = {
            val typed = text?.trim()
            SaveButton(typed != null && typed != saved.trim(), busy) { save(typed.orEmpty()) }
        },
    ) { loaded ->
        item("g") { OwnInstructions(text.orEmpty()) { text = it } }
        item("c") { Caption(stringResource(R.string.prompts_tasks), Modifier.padding(top = 14.dp)) }
        val prompts = loaded.list("prompts")
        itemsIndexed(prompts, key = { _, prompt -> prompt.name }) { i, prompt ->
            PromptLine(prompt, i == 0, i == prompts.lastIndex) { load.show(it) }
        }
    }
}

@Composable
private fun OwnInstructions(text: String, onChange: (String) -> Unit) {
    Caption(stringResource(R.string.prompts_always))
    Group {
        TextRow(
            stringResource(R.string.prompts_own),
            text,
            onChange,
            hint = stringResource(R.string.prompts_own_hint),
            singleLine = false,
            minLines = 3,
            keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
    }
    Hint(stringResource(R.string.prompts_own_text), Modifier.padding(top = 8.dp))
}

@Composable
private fun PromptLine(
    prompt: JsonObject,
    first: Boolean,
    last: Boolean,
    done: (JsonObject) -> Unit,
) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val anchor = remember { Anchor() }
    val known = promptTitle(prompt.name)
    val title = known?.let { stringResource(it.first) } ?: prompt.name
    GroupLine(
        first,
        last,
        Modifier.anchor(anchor),
        { tray.open(anchor.rect) { PromptTray(prompt, title, done) } },
    ) {
        Lines(title, known?.let { stringResource(it.second) })
        if (prompt.flag("defaultChanged")) Dot(c.error)
        else if (prompt.strOrNull("mode") != null)
            Text(
                if (prompt.str("mode") == "append") stringResource(R.string.prompts_extended)
                else stringResource(R.string.prompts_replaced),
                style = MaterialTheme.typography.labelMedium,
                color = c.primary,
            )
        Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
    }
}

/** Keeps, extends or replaces the prompt of one task. */
@Composable
private fun PromptTray(prompt: JsonObject, title: String, done: (JsonObject) -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val savedMode = prompt.strOrNull("mode")
    // Without a mode Mealie uses its own prompt.
    var mode by remember { mutableStateOf(savedMode) }
    var text by remember { mutableStateOf(prompt.str("content")) }
    var busy by remember { mutableStateOf(false) }
    val path = "groups/ai-providers/prompts/${prompt.name}"
    fun save() =
        app.scope.launchBusy({ busy = it }) {
            attempt {
                    val answer =
                        if (mode == null) app.api.call("DELETE", path)
                        else
                            app.api.call(
                                "PUT",
                                path,
                                json("mode" to mode, "content" to text.trim()),
                            )
                    answer as JsonObject
                }
                .onSuccess {
                    done(it)
                    tray.close()
                    app.store.say(R.string.message_saved)
                }
                .onFailure(app.store::fail)
        }
    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        if (prompt.flag("isSystem")) Hint(stringResource(R.string.prompts_system))
        if (prompt.flag("defaultChanged"))
            Hint(stringResource(R.string.prompts_changed), color = MaterialTheme.colorScheme.error)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(stringResource(R.string.prompts_mode_default), mode == null) { mode = null }
            Chip(stringResource(R.string.prompts_mode_append), mode == "append") { mode = "append" }
            Chip(stringResource(R.string.prompts_mode_override), mode == "override") {
                if (text.isBlank()) text = prompt.str("defaultContent")
                mode = "override"
            }
        }
        Fold(mode != null) { PromptText(text, mode == "override") { text = it } }
        PillButton(
            stringResource(R.string.action_save),
            Modifier.fillMaxWidth(),
            enabled =
                if (mode == null) savedMode != null
                else text.isNotBlank() && (mode != savedMode || text != prompt.str("content")),
            loading = busy,
            onClick = ::save,
        )
        DefaultPrompt(prompt.str("defaultContent"))
    }
}

@Composable
private fun PromptText(text: String, override: Boolean, onChange: (String) -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Group {
            TextRow(
                if (override) stringResource(R.string.prompts_template)
                else stringResource(R.string.prompts_extra),
                text,
                onChange,
                singleLine = false,
                minLines = 4,
                keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
        }
        Hint(
            if (override) stringResource(R.string.prompts_override_text)
            else stringResource(R.string.prompts_append_text)
        )
    }

/** Mealie's own prompt, to unfold. */
@Composable
private fun DefaultPrompt(text: String) {
    var show by remember { mutableStateOf(false) }
    MenuRow(
        if (show) Ic.EyeOff else Ic.Eye,
        if (show) stringResource(R.string.prompts_hide) else stringResource(R.string.prompts_show),
    ) {
        show = !show
    }
    Fold(show) {
        Group {
            Text(
                text,
                Modifier.padding(vertical = 14.dp),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
