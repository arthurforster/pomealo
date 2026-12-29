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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private enum class ProviderPage {
    Main,
    Edit,
    Remove,
}

/** Ein eingerichteter KI-Anbieter: wofür er zuständig ist, prüfen, bearbeiten, entfernen. */
@Composable
internal fun ProviderMenu(p: AiProviderSummary) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var page by remember { mutableStateOf(ProviderPage.Main) }
    TrayPages(page, { it.ordinal }) { at ->
        when (at) {
            ProviderPage.Main ->
                ProviderRoles(p, { page = ProviderPage.Edit }, { page = ProviderPage.Remove })
            ProviderPage.Edit -> ProviderEdit(p) { page = ProviderPage.Main }
            ProviderPage.Remove ->
                Confirm(
                    stringResource(R.string.provider_remove_title, p.name),
                    stringResource(R.string.provider_remove_text),
                    stringResource(R.string.action_remove),
                    back = { page = ProviderPage.Main },
                ) {
                    app.api.deleteAiProvider(p.id)
                    app.store.refreshAi()
                    tray.close()
                }
        }
    }
}

@Composable
private fun ProviderRoles(p: AiProviderSummary, edit: () -> Unit, remove: () -> Unit) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val ai by app.store.ai.collectAsStateWithLifecycle()
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Txt?>(null) }
    val s = ai ?: return
    fun save(n: AiSettings) {
        app.store.setAi(n)
        scope.launch {
            runCatching { app.api.saveAiSettings(n) }
                .onSuccess { app.store.setAi(it) }
                .onFailure {
                    app.store.fail(it)
                    app.store.refreshAi()
                }
        }
    }
    fun test() {
        if (testing) return
        testing = true
        result = null
        scope.launch {
            result =
                try {
                    val t = app.api.testAiProvider(p.id, app.api.aiProvider(p.id))
                    when {
                        !t.success -> t.message?.let(::plain) ?: txt(R.string.provider_no_answer)
                        t.supportsImages == true -> txt(R.string.provider_ok_photos)
                        else -> txt(R.string.provider_ok)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.readable()
                }
            testing = false
        }
    }
    Column(Modifier.padding(24.dp)) {
        TrayTitle(p.name)
        MenuRow(
            Ic.Type,
            stringResource(R.string.provider_for_text),
            trailing = { Toggle(s.defaultProviderId == p.id) },
        ) {
            save(s.copy(defaultProviderId = if (s.defaultProviderId == p.id) null else p.id))
        }
        MenuRow(
            Ic.Camera,
            stringResource(R.string.provider_for_photos),
            trailing = { Toggle(s.imageProviderId == p.id) },
        ) {
            save(s.copy(imageProviderId = if (s.imageProviderId == p.id) null else p.id))
        }
        MenuRow(
            Ic.Video,
            stringResource(R.string.provider_for_videos),
            sub = stringResource(R.string.provider_for_videos_sub),
            trailing = { Toggle(s.audioProviderId == p.id) },
        ) {
            save(s.copy(audioProviderId = if (s.audioProviderId == p.id) null else p.id))
        }
        if (app.session.server supports Feature.AiProviderTest)
            MenuRow(
                Ic.Activity,
                stringResource(R.string.provider_test),
                sub = result?.text(),
                trailing = { if (testing) Spinner(Modifier.size(20.dp), c.primary) },
            ) {
                test()
            }
        MenuRow(Ic.Pencil, stringResource(R.string.action_edit), chevron = true, onClick = edit)
        MenuRow(Ic.Trash, stringResource(R.string.action_remove), c.error, onClick = remove)
    }
}

@Composable
private fun ProviderEdit(p: AiProviderSummary, back: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var old by remember { mutableStateOf<JsonObject?>(null) }
    var d by remember { mutableStateOf(json()) }
    var key by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Txt?>(null) }
    var force by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        runCatching { app.api.aiProvider(p.id) }
            .onSuccess {
                old = it
                d = it
            }
            .onFailure { if (it !is CancellationException) error = it.readable() }
    }
    fun set(vararg v: Pair<String, Any?>) {
        d = d.with(*v)
        force = false
    }
    // Gespeicherte Geheimnisse gehen nie an eine andere Adresse, deshalb verlangt Mealie sie dann
    // neu.
    val moved = old != null && d.str("baseUrl").trim() != old!!.str("baseUrl")
    val stale =
        moved &&
            listOf("requestHeaders", "requestParams").any { k ->
                d.obj(k).orEmpty().any { (n, v) -> old!!.obj(k)?.get(n) == v }
            }
    fun save() {
        busy = true
        error = null
        scope.launch {
            try {
                val body =
                    d.with(
                            "name" to d.name.trim(),
                            "model" to d.str("model").trim(),
                            "baseUrl" to d.str("baseUrl").trim().ifEmpty { null },
                        )
                        .let { if (key.isBlank()) it else it.with("apiKey" to key.trim()) }
                val t =
                    if (force || !(app.session.server supports Feature.AiProviderTest)) null
                    else app.api.testAiProvider(p.id, body)
                if (t?.success == false) {
                    error = t.message?.let(::plain) ?: txt(R.string.provider_silent)
                    force = true
                } else {
                    app.api.saveAiProvider(p.id, body)
                    app.store.refreshAi()
                    app.store.say(R.string.message_saved)
                    tray.close()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.readable()
            }
            busy = false
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
        BackTitle(p.name, back)
        if (old != null) {
            Group {
                TextRow(
                    stringResource(R.string.word_name),
                    d.name,
                    { set("name" to it) },
                    divider = true,
                )
                TextRow(
                    stringResource(R.string.provider_model),
                    d.str("model"),
                    { set("model" to it) },
                    divider = true,
                )
                TextRow(
                    stringResource(R.string.provider_address),
                    d.str("baseUrl"),
                    { set("baseUrl" to it) },
                    hint = stringResource(R.string.provider_address_hint),
                    divider = true,
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                TextRow(
                    stringResource(R.string.provider_key),
                    key,
                    {
                        key = it
                        force = false
                    },
                    hint =
                        if (moved) stringResource(R.string.provider_key_again)
                        else stringResource(R.string.provider_key_kept),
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
            }
            Fold(moved && key.isBlank()) {
                Hint(stringResource(R.string.provider_key_needed), Modifier.padding(top = 8.dp))
            }
            Fold(stale) {
                Hint(stringResource(R.string.provider_stale), Modifier.padding(top = 8.dp))
            }
            MenuRow(
                Ic.SlidersHorizontal,
                stringResource(R.string.provider_advanced),
                modifier = Modifier.padding(top = 6.dp),
                chevron = true,
            ) {
                more = !more
            }
            Fold(more) {
                Group {
                    TextRow(
                        stringResource(R.string.provider_timeout),
                        if (d.int("timeout") == 0) "" else "${d.int("timeout")}",
                        { t ->
                            set("timeout" to (t.filter(Char::isDigit).take(5).toIntOrNull() ?: 0))
                        },
                        hint = stringResource(R.string.provider_timeout_hint),
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Pairs(
                    stringResource(R.string.provider_headers),
                    d.obj("requestHeaders") ?: json(),
                ) {
                    set("requestHeaders" to it)
                }
                Pairs(stringResource(R.string.provider_params), d.obj("requestParams") ?: json()) {
                    set("requestParams" to it)
                }
            }
        }
        Fold(error != null) {
            Text(
                error?.text().orEmpty(),
                Modifier.padding(top = 12.dp),
                c.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (old != null)
            PillButton(
                if (force) stringResource(R.string.provider_save_anyway)
                else stringResource(R.string.provider_test_save),
                Modifier.fillMaxWidth().padding(top = 14.dp),
                enabled =
                    d.name.isNotBlank() &&
                        d.str("model").isNotBlank() &&
                        (!moved || key.isNotBlank()) &&
                        !stale,
                loading = busy,
            ) {
                save()
            }
    }
}

/**
 * Paare aus Name und Wert. Gespeicherte Werte zeigt Mealie nur verdeckt, sie bleiben beim Sichern
 * trotzdem erhalten.
 */
@Composable
private fun Pairs(title: String, all: JsonObject, onChange: (JsonObject) -> Unit) {
    val c = MaterialTheme.colorScheme
    var name by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    Text(
        title,
        Modifier.padding(top = 14.dp, bottom = 8.dp),
        c.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall,
    )
    Group {
        all.forEach { (k, v) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextRow(
                    k,
                    (v as? JsonPrimitive)?.content.orEmpty(),
                    { t -> onChange(all.with(k to t)) },
                    Modifier.weight(1f),
                    divider = true,
                )
                Icon(
                    Ic.X,
                    stringResource(R.string.provider_pair_remove, k),
                    pressIcon { onChange(JsonObject(all - k)) }.size(18.dp),
                    c.onSurfaceVariant,
                )
            }
        }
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
                            onChange(all.with(name.trim() to value.trim()))
                            name = ""
                            value = ""
                        }
                        .size(20.dp),
                    c.primary,
                )
        }
    }
}
