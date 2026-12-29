package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.attempt
import app.mealie.client.data.copyText
import app.mealie.client.data.day
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.moment
import app.mealie.client.data.name
import app.mealie.client.data.shareText
import app.mealie.client.data.str
import app.mealie.client.data.txt
import app.mealie.client.data.written
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.serialization.json.JsonObject

/** Keys that devices and programs use to sign in to Mealie. */
@Composable
fun TokensScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val load =
        rememberLoad("tokens") {
            one("users/self").list("tokens").sortedByDescending { it.str("createdAt") }
        }
    val plus = remember { Anchor() }
    LoadPage(
        stringResource(R.string.tokens_title),
        load,
        actions = {
            RoundButton(Ic.Plus, stringResource(R.string.tokens_new), Modifier.anchor(plus)) {
                tray.open(plus.rect) { NewTokenTray { load.reload() } }
            }
        },
    ) { tokens ->
        if (tokens.isEmpty())
            item("e") {
                Empty(
                    Ic.KeyRound,
                    stringResource(R.string.tokens_empty),
                    stringResource(R.string.tokens_empty_text),
                )
            }
        else
            item("h") {
                Hint(stringResource(R.string.tokens_hint), Modifier.padding(bottom = 14.dp))
            }
        itemsIndexed(tokens, key = { _, token -> token.int("id") }) { i, token ->
            val anchor = remember { Anchor() }
            // Deleting the key this app uses would sign the user out right here.
            val isThisApp = token.int("id") == app.session.tokenId
            val delete = {
                tray.confirm(
                    anchor.rect,
                    txt(R.string.tokens_delete_title, token.name),
                    txt(R.string.tokens_delete_text),
                    txt(R.string.action_delete),
                ) {
                    app.api.call("DELETE", "users/api-tokens/${token.int("id")}")
                    load.reload()
                }
            }
            GroupLine(
                i == 0,
                i == tokens.lastIndex,
                Modifier.anchor(anchor),
                delete.takeIf { !isThisApp },
            ) {
                TokenLine(token, isThisApp)
            }
        }
    }
}

@Composable
private fun RowScope.TokenLine(token: JsonObject, isThisApp: Boolean) {
    val c = MaterialTheme.colorScheme
    val since = moment(token.str("createdAt"))?.day()?.written()
    val sinceText = if (isThisApp) R.string.tokens_since_here else R.string.tokens_since
    Icon(
        if (isThisApp) Ic.Smartphone else Ic.KeyRound,
        null,
        Modifier.size(22.dp),
        c.onSurfaceVariant,
    )
    Lines(token.name, since?.let { stringResource(sinceText, it) })
    if (!isThisApp)
        Icon(Ic.Trash, stringResource(R.string.action_delete), Modifier.size(19.dp), c.error)
}

/** Names a new key and shows it once; Mealie never tells it again. */
@Composable
private fun NewTokenTray(done: () -> Unit) {
    val app = LocalApp.current
    var name by remember { mutableStateOf("") }
    var token by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun create() {
        if (name.isBlank() || busy) return
        val body = json("name" to name.trim())
        app.scope.launchBusy({ busy = it }) {
            attempt { app.api.call("POST", "users/api-tokens", body) as JsonObject }
                .onSuccess {
                    token = it.str("token")
                    done()
                }
                .onFailure(app.store::fail)
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        val finished = token
        if (finished != null) FinishedToken(finished)
        else {
            Text(
                stringResource(R.string.tokens_new),
                style = MaterialTheme.typography.headlineMedium,
            )
            Field(
                name,
                { name = it },
                stringResource(R.string.tokens_name_hint),
                keyboard =
                    KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                actions = KeyboardActions(onDone = { create() }),
            )
            PillButton(
                stringResource(R.string.tokens_create),
                Modifier.fillMaxWidth(),
                enabled = name.isNotBlank(),
                loading = busy,
                onClick = ::create,
            )
        }
    }
}

@Composable
private fun FinishedToken(token: String) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    Text(stringResource(R.string.tokens_copy_now), style = MaterialTheme.typography.headlineMedium)
    Text(
        stringResource(R.string.tokens_copy_text),
        style = MaterialTheme.typography.bodyLarge,
        color = c.onSurfaceVariant,
    )
    Group {
        Text(
            token,
            Modifier.padding(vertical = 14.dp),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 4,
        )
    }
    PillButton(stringResource(R.string.tokens_copy), Modifier.fillMaxWidth(), Ic.Copy) {
        copyText(context, token)
        app.store.say(R.string.tokens_copied)
        tray.close()
    }
    PillButton(
        stringResource(R.string.action_share),
        Modifier.fillMaxWidth(),
        Ic.Share,
        container = c.surfaceContainer,
        content = c.onSurface,
    ) {
        shareText(context, token)
    }
}
