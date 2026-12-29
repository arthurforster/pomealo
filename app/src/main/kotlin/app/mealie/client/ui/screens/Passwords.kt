package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.json
import app.mealie.client.data.readable
import app.mealie.client.data.str
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.text
import app.mealie.client.ui.theme.Ic
import kotlinx.serialization.json.JsonObject

/** Whether Mealie itself keeps the password, rather than a service such as LDAP. */
internal val JsonObject.signsInByPassword
    get() = signIn == "Mealie"

/** How a user signs in: Mealie, LDAP, OIDC or Proxy. Older servers do not say. */
internal val JsonObject.signIn
    get() = str("authMethod").ifEmpty { "Mealie" }

/** Two fields for a new password. Says what is wrong as soon as there is something to say. */
@Composable
internal fun NewPassword(
    value: String,
    again: String,
    onValue: (String) -> Unit,
    onAgain: (String) -> Unit,
    done: () -> Unit,
) =
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val dots = PasswordVisualTransformation()
        Field(
            value,
            onValue,
            stringResource(R.string.password_new),
            icon = Ic.Lock,
            visual = dots,
            keyboard =
                KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
        )
        Field(
            again,
            onAgain,
            stringResource(R.string.password_again),
            icon = Ic.Lock,
            visual = dots,
            keyboard =
                KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            actions = KeyboardActions(onDone = { done() }),
        )
        Fold(value.isNotEmpty() && value.length < 8 || again.isNotEmpty() && again != value) {
            Hint(
                if (value.length < 8) stringResource(R.string.password_at_least)
                else stringResource(R.string.password_mismatch),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }

/** Changes the user's own password. */
@Composable
internal fun PasswordTray() {
    val app = LocalApp.current
    val tray = LocalTray.current
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Txt?>(null) }
    val valid = old.isNotEmpty() && new.length >= 8 && new == again
    fun save() {
        if (!valid || busy) return
        error = null
        val body = json("currentPassword" to old, "newPassword" to new)
        app.scope.launchBusy({ busy = it }) {
            attempt { app.api.call("PUT", "users/password", body) }
                .onSuccess {
                    tray.close()
                    app.store.say(R.string.password_changed)
                }
                .onFailure { error = it.readable() }
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.profile_password),
            style = MaterialTheme.typography.headlineMedium,
        )
        Field(
            old,
            {
                old = it
                error = null
            },
            stringResource(R.string.password_current),
            icon = Ic.KeyRound,
            visual = PasswordVisualTransformation(),
            keyboard =
                KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
        )
        NewPassword(new, again, { new = it }, { again = it }, ::save)
        error?.let { Hint(it.text(), color = MaterialTheme.colorScheme.error) }
        PillButton(
            stringResource(R.string.password_change),
            Modifier.fillMaxWidth(),
            enabled = valid,
            loading = busy,
            onClick = ::save,
        )
        Hint(stringResource(R.string.password_after))
    }
}
