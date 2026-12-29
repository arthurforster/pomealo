package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Quantities
import app.mealie.client.data.SessionStore
import app.mealie.client.data.attempt
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.name
import app.mealie.client.data.str
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.theme.Ic
import kotlinx.serialization.json.JsonObject

/** Creates an invitation and then helps to pass its link on. Admins also pick the household. */
@Composable
internal fun InviteTray(household: JsonObject? = null) {
    val app = LocalApp.current
    val me by app.store.user.collectAsStateWithLifecycle()
    var home by remember { mutableStateOf(household) }
    var homes by remember { mutableStateOf<List<JsonObject>?>(null) }
    var choosing by remember { mutableStateOf(false) }
    var uses by remember { mutableIntStateOf(1) }
    var token by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    if (me?.admin == true)
        LaunchedEffect(Unit) {
            attempt { app.api.all("admin/households") }
                .onSuccess { all ->
                    homes = all
                    if (home == null) home = all.firstOrNull { it.id == me?.householdId }
                }
        }
    fun create() {
        val body = invitation(uses, home.takeIf { me?.admin == true })
        app.scope.launchBusy({ busy = it }) {
            attempt { app.api.call("POST", "households/invitations", body) as JsonObject }
                .onSuccess { token = it.str("token") }
                .onFailure(app.store::fail)
        }
    }
    TrayPages(choosing, { if (it) 1 else 0 }) { atHouseholds ->
        if (atHouseholds)
            Choose(
                stringResource(R.string.invite_household),
                homes,
                { it.id == home?.id },
                { it.name },
                { it.str("group") },
                onBack = { choosing = false },
            ) {
                home = it ?: home
                choosing = false
            }
        else
            Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
                val ready = token
                if (ready != null) SendInvitation(ready)
                else {
                    Text(
                        stringResource(R.string.invite_title),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Group {
                        UsesRow(uses) { uses = it }
                        if ((homes?.size ?: 0) > 1)
                            MenuRow(
                                null,
                                stringResource(R.string.invite_household),
                                value = home?.name,
                                chevron = true,
                            ) {
                                choosing = true
                            }
                    }
                    PillButton(
                        stringResource(R.string.invite_create_link),
                        Modifier.fillMaxWidth(),
                        Ic.Link,
                        loading = busy,
                        onClick = ::create,
                    )
                }
            }
    }
}

/** The link that opens Mealie's sign-up page with an invitation. */
internal fun SessionStore.inviteLink(token: String) =
    baseUrl.orEmpty().trimEnd('/') + "/register?token=$token"

private fun invitation(uses: Int, household: JsonObject?) =
    if (household == null) json("uses" to uses)
    else
        json(
            "uses" to uses,
            "groupId" to household.str("groupId"),
            "householdId" to household.id,
        )

/** How many people can use the link. */
@Composable
private fun UsesRow(uses: Int, onChange: (Int) -> Unit) =
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        Lines(
            stringResource(R.string.invite_valid_for),
            pluralStringResource(R.plurals.people_count, uses, uses),
        )
        RoundButton(Ic.Minus, stringResource(R.string.invite_less), size = 38.dp) {
            if (uses > 1) onChange(uses - 1)
        }
        MorphText(
            Quantities.number(uses.toDouble(), 0),
            style = MaterialTheme.typography.titleLarge,
        )
        RoundButton(Ic.Plus, stringResource(R.string.invite_more), size = 38.dp) {
            if (uses < 50) onChange(uses + 1)
        }
    }

/** Share or copy the finished link, or let Mealie mail it. */
@Composable
private fun SendInvitation(token: String) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var mail by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val complete = '@' in mail
    fun send() {
        if (busy || !complete) return
        val body = json("email" to mail.trim(), "token" to token)
        app.scope.launchBusy({ busy = it }) {
            attempt { app.api.call("POST", "households/invitations/email", body) as JsonObject }
                .onSuccess {
                    if (it.flag("success")) {
                        tray.close()
                        app.store.say(R.string.invite_sent)
                    } else app.store.say(R.string.invite_no_mail)
                }
                .onFailure(app.store::fail)
        }
    }
    Text(stringResource(R.string.invite_ready), style = MaterialTheme.typography.headlineMedium)
    Text(
        stringResource(R.string.invite_text),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    LinkButtons(app.session.inviteLink(token))
    val sendIcon: @Composable RowScope.() -> Unit = {
        Icon(
            Ic.Send,
            stringResource(R.string.action_send),
            pressIcon { send() }.size(20.dp),
            MaterialTheme.colorScheme.primary,
        )
    }
    Field(
        mail,
        { mail = it },
        stringResource(R.string.invite_mail_hint),
        icon = Ic.Mail,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
        actions = KeyboardActions(onSend = { send() }),
        trailing = sendIcon.takeIf { complete },
    )
}
