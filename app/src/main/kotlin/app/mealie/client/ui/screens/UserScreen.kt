package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.attempt
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.str
import app.mealie.client.data.txt
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.SaveButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private val NewUser =
    json(
        "username" to "",
        "fullName" to "",
        "email" to "",
        "password" to "",
        "admin" to false,
        "authMethod" to "Mealie",
    )

/** Creates a user or edits the one with this [id]. */
@Composable
fun UserScreen(id: String?) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val me by app.store.user.collectAsStateWithLifecycle()
    val load =
        rememberLoad("user-${id ?: "new"}") {
            json(
                "user" to if (id != null) one("admin/users/$id") else NewUser,
                "households" to all("admin/households"),
            )
        }
    var saved by remember { mutableStateOf<JsonObject?>(null) }
    var draft by remember { mutableStateOf<JsonObject?>(null) }
    if (draft == null)
        load.value?.obj("user")?.let {
            draft = it
            saved = it
        }
    var busy by remember { mutableStateOf(false) }
    val now = draft
    val dirty = now != null && now != saved
    val isMe = id != null && id == me?.id
    val leave = leaveOrAsk(dirty)
    fun save(user: JsonObject) =
        app.scope.launchBusy({ busy = it }) {
            attempt {
                    if (id == null) app.api.call("POST", "admin/users", user)
                    else app.api.call("PUT", "admin/users/$id", user)
                }
                .onSuccess {
                    saved = user
                    if (isMe) app.store.refreshProfile()
                    app.store.say(
                        if (id == null) R.string.users_created else R.string.message_saved
                    )
                    nav.back()
                }
                .onFailure(app.store::fail)
        }
    LoadPage(
        if (id == null) stringResource(R.string.users_new)
        else saved?.displayName ?: stringResource(R.string.users_one),
        load,
        onBack = leave,
        actions = {
            SaveButton(
                dirty,
                busy,
                if (id == null) stringResource(R.string.action_create)
                else stringResource(R.string.action_save),
                now != null && isComplete(now, isNew = id == null),
            ) {
                save(now!!)
            }
        },
    ) { loaded ->
        if (now == null) return@LoadPage
        item("fields") {
            Group {
                PersonRows(now) { draft = it }
                if (id == null) FirstPasswordRow(now) { draft = it }
                HouseholdRow(now, loaded.list("households"), divider = id != null) { draft = it }
                if (id != null) SignInRow(now) { draft = it }
            }
        }
        item("rights") { UserRights(now, isMe) { draft = it } }
        if (id != null) item("more") { AccountSection(id, now, saved ?: now, isMe) }
    }
}

private fun isComplete(user: JsonObject, isNew: Boolean) =
    user.str("username").isNotBlank() &&
        user.str("fullName").isNotBlank() &&
        '@' in user.str("email") &&
        user.str("household").isNotEmpty() &&
        (!isNew || user.str("password").length >= 8)

/** Name, user name and email address. */
@Composable
private fun PersonRows(user: JsonObject, onChange: (JsonObject) -> Unit) {
    TextRow(
        stringResource(R.string.person_name),
        user.str("fullName"),
        { onChange(user.with("fullName" to it)) },
        divider = true,
        keyboard = KeyboardOptions(KeyboardCapitalization.Words),
    )
    TextRow(
        stringResource(R.string.person_username),
        user.str("username"),
        { onChange(user.with("username" to it.filterNot(Char::isWhitespace))) },
        divider = true,
        keyboard = KeyboardOptions(autoCorrectEnabled = false),
    )
    TextRow(
        stringResource(R.string.person_email),
        user.str("email"),
        { onChange(user.with("email" to it.trim())) },
        divider = true,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Email),
    )
}

@Composable
private fun FirstPasswordRow(user: JsonObject, onChange: (JsonObject) -> Unit) =
    TextRow(
        stringResource(R.string.users_password),
        user.str("password"),
        { onChange(user.with("password" to it)) },
        hint = stringResource(R.string.users_password_hint),
        divider = true,
        visual = PasswordVisualTransformation(),
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Password),
    )

@Composable
private fun HouseholdRow(
    user: JsonObject,
    households: List<JsonObject>,
    divider: Boolean,
    onChange: (JsonObject) -> Unit,
) {
    val tray = LocalTray.current
    val anchor = remember { Anchor() }
    MenuRow(
        null,
        stringResource(R.string.users_household),
        value = user.str("household").ifEmpty { stringResource(R.string.users_choose) },
        modifier = Modifier.anchor(anchor),
        divider = divider,
        chevron = true,
    ) {
        tray.open(anchor.rect) {
            Choose(
                stringResource(R.string.users_household),
                households,
                { it.name == user.str("household") && it.str("group") == user.str("group") },
                { it.name },
                { it.str("group") },
            ) { household ->
                if (household != null)
                    onChange(
                        user.with(
                            "household" to household.name,
                            "householdId" to household.id,
                            "householdSlug" to household.str("slug"),
                            "group" to household.str("group"),
                            "groupId" to household.str("groupId"),
                        )
                    )
                tray.close()
            }
        }
    }
}

@Composable
private fun SignInRow(user: JsonObject, onChange: (JsonObject) -> Unit) {
    val tray = LocalTray.current
    val anchor = remember { Anchor() }
    MenuRow(
        null,
        stringResource(R.string.users_sign_in_by),
        value = user.signIn,
        modifier = Modifier.anchor(anchor),
        chevron = true,
    ) {
        tray.open(anchor.rect) {
            Choose(
                stringResource(R.string.users_sign_in_by),
                listOf("Mealie", "LDAP", "OIDC", "Proxy"),
                { it == user.str("authMethod") },
                { it },
            ) {
                if (it != null) onChange(user.with("authMethod" to it))
                tray.close()
            }
        }
    }
}

@Composable
private fun UserRights(user: JsonObject, isMe: Boolean, onChange: (JsonObject) -> Unit) {
    val isAdmin = user.flag("admin")
    Caption(stringResource(R.string.users_rights), Modifier.padding(top = 14.dp))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Group {
            SwitchRow(
                stringResource(R.string.users_admin),
                isAdmin,
                sub =
                    if (isMe) stringResource(R.string.users_admin_self)
                    else stringResource(R.string.users_admin_sub),
                enabled = !isMe,
            ) {
                onChange(user.with("admin" to it))
            }
        }
        RightsSwitches(user, !isAdmin) { right, on -> onChange(user.with(right to on)) }
    }
}

/** Reset the password or delete the account. Both go by what is [saved], not by the draft. */
@Composable
private fun AccountSection(id: String, user: JsonObject, saved: JsonObject, isMe: Boolean) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val reset = remember { Anchor() }
    val delete = remember { Anchor() }
    val name = saved.str("fullName")
    fun createResetLink() {
        val body = json("email" to saved.str("email"))
        app.scope.launch {
            attempt {
                    app.api.call("POST", "admin/users/password-reset-token", body) as JsonObject
                }
                .onSuccess {
                    val server = app.session.baseUrl.orEmpty().trimEnd('/')
                    val link = "$server/reset-password/?token=${it.str("token")}"
                    tray.open(reset.rect) { ResetLinkTray(name, link) }
                }
                .onFailure(app.store::fail)
        }
    }
    Caption(stringResource(R.string.users_account), Modifier.padding(top = 14.dp))
    Group {
        if (user.signsInByPassword)
            MenuRow(
                Ic.KeyRound,
                stringResource(R.string.users_reset),
                modifier = Modifier.anchor(reset),
                sub = stringResource(R.string.users_reset_sub),
                divider = !isMe,
                onClick = ::createResetLink,
            )
        if (!isMe)
            MenuRow(
                Ic.Trash,
                stringResource(R.string.users_delete),
                MaterialTheme.colorScheme.error,
                modifier = Modifier.anchor(delete),
            ) {
                tray.confirm(
                    delete.rect,
                    txt(R.string.users_delete_title, name),
                    txt(R.string.users_delete_text),
                    txt(R.string.action_delete),
                ) {
                    app.api.call("DELETE", "admin/users/$id")
                    tray.close()
                    nav.back()
                }
            }
    }
}

@Composable
private fun ResetLinkTray(name: String, link: String) =
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.users_reset_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            stringResource(R.string.users_reset_text, name),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinkButtons(link)
    }
