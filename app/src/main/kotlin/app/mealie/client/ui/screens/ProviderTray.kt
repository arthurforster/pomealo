package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.AiProviderSummary
import app.mealie.client.data.AiSettings
import app.mealie.client.data.Feature
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.plain
import app.mealie.client.data.readable
import app.mealie.client.data.str
import app.mealie.client.data.supports
import app.mealie.client.data.txt
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private enum class ProviderPage {
    Main,
    Edit,
    Remove,
}

/** A connected AI provider: what it is used for, test it, edit it, remove it. */
@Composable
internal fun ProviderMenu(provider: AiProviderSummary) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var page by remember { mutableStateOf(ProviderPage.Main) }
    val toMain = { page = ProviderPage.Main }
    TrayPages(page, { it.ordinal }) { current ->
        when (current) {
            ProviderPage.Main ->
                ProviderRoles(
                    provider,
                    { page = ProviderPage.Edit },
                    { page = ProviderPage.Remove },
                )
            ProviderPage.Edit -> ProviderEdit(provider, toMain)
            ProviderPage.Remove ->
                Confirm(
                    stringResource(R.string.provider_remove_title, provider.name),
                    stringResource(R.string.provider_remove_text),
                    stringResource(R.string.action_remove),
                    back = toMain,
                ) {
                    app.api.deleteAiProvider(provider.id)
                    app.store.refreshAi()
                    tray.close()
                }
        }
    }
}

@Composable
private fun ProviderRoles(provider: AiProviderSummary, edit: () -> Unit, remove: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val ai by app.store.ai.collectAsStateWithLifecycle()
    val settings = ai ?: return
    fun save(changed: AiSettings) {
        app.store.setAi(changed)
        scope.launch {
            attempt { app.api.saveAiSettings(changed) }
                .onSuccess { app.store.setAi(it) }
                .onFailure {
                    app.store.fail(it)
                    app.store.refreshAi()
                }
        }
    }
    // Takes a role away from this provider if it has it, and gives it the role otherwise.
    fun toggled(current: String?) = provider.id.takeIf { it != current }
    Column(Modifier.padding(24.dp)) {
        TrayTitle(provider.name)
        MenuRow(
            Ic.Type,
            stringResource(R.string.provider_for_text),
            trailing = { Toggle(settings.defaultProviderId == provider.id) },
        ) {
            save(settings.copy(defaultProviderId = toggled(settings.defaultProviderId)))
        }
        MenuRow(
            Ic.Camera,
            stringResource(R.string.provider_for_photos),
            trailing = { Toggle(settings.imageProviderId == provider.id) },
        ) {
            save(settings.copy(imageProviderId = toggled(settings.imageProviderId)))
        }
        MenuRow(
            Ic.Video,
            stringResource(R.string.provider_for_videos),
            sub = stringResource(R.string.provider_for_videos_sub),
            trailing = { Toggle(settings.audioProviderId == provider.id) },
        ) {
            save(settings.copy(audioProviderId = toggled(settings.audioProviderId)))
        }
        if (app.session.server supports Feature.AiProviderTest) TestRow(provider.id)
        MenuRow(Ic.Pencil, stringResource(R.string.action_edit), chevron = true, onClick = edit)
        MenuRow(
            Ic.Trash,
            stringResource(R.string.action_remove),
            MaterialTheme.colorScheme.error,
            onClick = remove,
        )
    }
}

/** Asks the provider for an answer and shows below what came of it. */
@Composable
private fun TestRow(id: String) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Txt?>(null) }
    fun test() {
        if (testing) return
        result = null
        scope.launchBusy({ testing = it }) {
            attempt { app.api.testAiProvider(id, app.api.aiProvider(id)) }
                .onSuccess {
                    result =
                        when {
                            !it.success ->
                                it.message?.let(::plain) ?: txt(R.string.provider_no_answer)
                            it.supportsImages == true -> txt(R.string.provider_ok_photos)
                            else -> txt(R.string.provider_ok)
                        }
                }
                .onFailure { result = it.readable() }
        }
    }
    MenuRow(
        Ic.Activity,
        stringResource(R.string.provider_test),
        sub = result?.text(),
        trailing = {
            if (testing) Spinner(Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
        },
        onClick = ::test,
    )
}

/** What is being changed about a provider. */
@Stable
private class ProviderDraft {
    var saved by mutableStateOf<JsonObject?>(null)
        private set

    var now by mutableStateOf(json())
        private set

    var key by mutableStateOf("")
        private set

    /** The test failed, but nothing has changed since: the next attempt saves without testing. */
    var untested by mutableStateOf(false)

    /** Mealie never sends stored secrets to another address, so it wants them again then. */
    val moved
        get() = saved?.let { now.str("baseUrl").trim() != it.str("baseUrl") } == true

    /** Whether a header or parameter still holds the hidden value stored for the old address. */
    val stale
        get() =
            moved &&
                listOf("requestHeaders", "requestParams").any { field ->
                    val before = saved?.obj(field)
                    now.obj(field).orEmpty().any { (name, value) -> before?.get(name) == value }
                }

    val complete
        get() =
            now.name.isNotBlank() &&
                now.str("model").isNotBlank() &&
                (!moved || key.isNotBlank()) &&
                !stale

    fun start(provider: JsonObject) {
        saved = provider
        now = provider
    }

    fun set(field: String, value: Any?) {
        now = now.with(field to value)
        untested = false
    }

    fun changeKey(value: String) {
        key = value
        untested = false
    }

    fun body(): JsonObject {
        val provider =
            now.with(
                "name" to now.name.trim(),
                "model" to now.str("model").trim(),
                "baseUrl" to now.str("baseUrl").trim().ifEmpty { null },
            )
        return if (key.isBlank()) provider else provider.with("apiKey" to key.trim())
    }
}

@Composable
private fun ProviderEdit(provider: AiProviderSummary, back: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val scope = rememberCoroutineScope()
    val draft = remember { ProviderDraft() }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Txt?>(null) }
    LaunchedEffect(Unit) {
        attempt { app.api.aiProvider(provider.id) }
            .onSuccess(draft::start)
            .onFailure { error = it.readable() }
    }
    fun save() {
        error = null
        scope.launchBusy({ busy = it }) {
            attempt {
                val body = draft.body()
                val canTest = app.session.server supports Feature.AiProviderTest
                val test =
                    if (canTest && !draft.untested) app.api.testAiProvider(provider.id, body)
                    else null
                if (test?.success == false) {
                    error = test.message?.let(::plain) ?: txt(R.string.provider_silent)
                    draft.untested = true
                } else {
                    app.api.saveAiProvider(provider.id, body)
                    app.store.refreshAi()
                    app.store.say(R.string.message_saved)
                    tray.close()
                }
            }
                .onFailure { error = it.readable() }
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
        BackTitle(provider.name, back)
        if (draft.saved != null) {
            ProviderFields(draft)
            Advanced(draft)
        }
        Fold(error != null) {
            Text(
                error?.text().orEmpty(),
                Modifier.padding(top = 12.dp),
                MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (draft.saved != null)
            PillButton(
                if (draft.untested) stringResource(R.string.provider_save_anyway)
                else stringResource(R.string.provider_test_save),
                Modifier.fillMaxWidth().padding(top = 14.dp),
                enabled = draft.complete,
                loading = busy,
                onClick = ::save,
            )
    }
}

@Composable
private fun ProviderFields(draft: ProviderDraft) {
    var show by remember { mutableStateOf(false) }
    Group {
        TextRow(
            stringResource(R.string.word_name),
            draft.now.name,
            { draft.set("name", it) },
            divider = true,
        )
        TextRow(
            stringResource(R.string.provider_model),
            draft.now.str("model"),
            { draft.set("model", it) },
            divider = true,
        )
        TextRow(
            stringResource(R.string.provider_address),
            draft.now.str("baseUrl"),
            { draft.set("baseUrl", it) },
            hint = stringResource(R.string.provider_address_hint),
            divider = true,
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        TextRow(
            stringResource(R.string.provider_key),
            draft.key,
            draft::changeKey,
            hint =
                if (draft.moved) stringResource(R.string.provider_key_again)
                else stringResource(R.string.provider_key_kept),
            visual = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailing = { ShowKeyIcon(show) { show = !show } },
        )
    }
    Fold(draft.moved && draft.key.isBlank()) {
        Hint(stringResource(R.string.provider_key_needed), Modifier.padding(top = 8.dp))
    }
    Fold(draft.stale) {
        Hint(stringResource(R.string.provider_stale), Modifier.padding(top = 8.dp))
    }
}

/** Timeout, headers and parameters, to unfold. */
@Composable
private fun Advanced(draft: ProviderDraft) {
    var open by remember { mutableStateOf(false) }
    MenuRow(
        Ic.SlidersHorizontal,
        stringResource(R.string.provider_advanced),
        modifier = Modifier.padding(top = 6.dp),
        chevron = true,
    ) {
        open = !open
    }
    Fold(open) {
        val timeout = draft.now.int("timeout")
        Group {
            TextRow(
                stringResource(R.string.provider_timeout),
                if (timeout == 0) "" else "$timeout",
                { draft.set("timeout", it.filter(Char::isDigit).take(5).toIntOrNull() ?: 0) },
                hint = stringResource(R.string.provider_timeout_hint),
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        Pairs(
            stringResource(R.string.provider_headers),
            draft.now.obj("requestHeaders") ?: json(),
        ) {
            draft.set("requestHeaders", it)
        }
        Pairs(
            stringResource(R.string.provider_params),
            draft.now.obj("requestParams") ?: json(),
        ) {
            draft.set("requestParams", it)
        }
    }
}

/** Shows or hides a key that is being typed. */
@Composable
internal fun ShowKeyIcon(shown: Boolean, toggle: () -> Unit) =
    Icon(
        if (shown) Ic.EyeOff else Ic.Eye,
        stringResource(R.string.provider_key_show),
        pressIcon(onClick = toggle).size(20.dp),
        MaterialTheme.colorScheme.onSurfaceVariant,
    )

/** Pairs of name and value. Mealie hides stored values, but keeps them when they are saved. */
@Composable
private fun Pairs(title: String, all: JsonObject, onChange: (JsonObject) -> Unit) {
    val c = MaterialTheme.colorScheme
    Text(
        title,
        Modifier.padding(top = 14.dp, bottom = 8.dp),
        c.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall,
    )
    Group {
        all.forEach { (name, value) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextRow(
                    name,
                    (value as? JsonPrimitive)?.content.orEmpty(),
                    { onChange(all.with(name to it)) },
                    Modifier.weight(1f),
                    divider = true,
                )
                Icon(
                    Ic.X,
                    stringResource(R.string.provider_pair_remove, name),
                    pressIcon { onChange(JsonObject(all - name)) }.size(18.dp),
                    c.onSurfaceVariant,
                )
            }
        }
        NewPair { name, value -> onChange(all.with(name to value)) }
    }
}

@Composable
private fun NewPair(add: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextRow(stringResource(R.string.word_name), name, { name = it }, Modifier.weight(1f))
        TextRow(
            stringResource(R.string.provider_pair_value),
            value,
            { value = it },
            Modifier.weight(1f),
        )
        if (name.isNotBlank() && value.isNotBlank())
            Icon(
                Ic.Plus,
                stringResource(R.string.provider_pair_add),
                pressIcon {
                        add(name.trim(), value.trim())
                        name = ""
                        value = ""
                    }
                    .size(20.dp),
                MaterialTheme.colorScheme.primary,
            )
    }
}
