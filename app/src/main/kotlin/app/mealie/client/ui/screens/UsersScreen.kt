package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.attempt
import app.mealie.client.data.copyText
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.int
import app.mealie.client.data.name
import app.mealie.client.data.plural
import app.mealie.client.data.str
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.Waiting
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

@Composable
fun UsersScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val me by app.store.user.collectAsStateWithLifecycle()
    val load = rememberLoad("users") { all("admin/users").sortedBy { it.displayName.lowercase() } }
    val more = remember { Anchor() }
    var search by rememberSaveable { mutableStateOf("") }
    LoadPage(
        stringResource(R.string.users_title),
        load,
        actions = {
            RoundButton(Ic.Ellipsis, stringResource(R.string.action_more), Modifier.anchor(more)) {
                tray.open(more.rect) { UsersMenu(more) }
            }
            RoundButton(Ic.Plus, stringResource(R.string.users_new)) {
                nav.go(Route.Panel(Sub.User))
            }
        },
    ) { all ->
        if (all.size > 9)
            item("q") {
                Field(
                    search,
                    { search = it },
                    stringResource(R.string.action_search),
                    Modifier.padding(bottom = 12.dp),
                    Ic.Search,
                )
            }
        val shown = all.filter { search.isBlank() || matches(it, search.trim()) }
        itemsIndexed(shown, key = { _, user -> user.id }) { i, user ->
            GroupLine(
                i == 0,
                i == shown.lastIndex,
                Modifier,
                { nav.go(Route.Panel(Sub.User, user.id)) },
            ) {
                val name = user.displayName
                val household = user.str("household")
                Avatar(user.id, name, 42.dp, version = user.str("cacheKey"))
                Lines(
                    if (user.id == me?.id) stringResource(R.string.person_is_you, name) else name,
                    if (user.flag("admin"))
                        stringResource(
                            R.string.two_facts,
                            household,
                            stringResource(R.string.users_admin),
                        )
                    else household,
                )
                Icon(
                    Ic.ChevronRight,
                    null,
                    Modifier.size(17.dp),
                    MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

private fun matches(user: JsonObject, term: String) =
    listOf("fullName", "username", "email", "household").any { user.str(it).contains(term, true) }

/** Invite people, see open invitations, unlock accounts. Opens the next tray from [from]. */
@Composable
private fun UsersMenu(from: Anchor) {
    val app = LocalApp.current
    val tray = LocalTray.current
    fun unlock() {
        app.scope.launch {
            attempt {
                    app.api.call("POST", "admin/users/unlock", null, "force" to "true")
                        as JsonObject
                }
                .onSuccess {
                    val count = it.int("unlocked")
                    app.store.say(
                        if (count == 0) txt(R.string.users_unlocked_none)
                        else plural(R.plurals.users_unlocked, count)
                    )
                }
                .onFailure(app.store::fail)
        }
    }
    Column(Modifier.padding(24.dp)) {
        TrayTitle(stringResource(R.string.users_title))
        MenuRow(Ic.UserPlus, stringResource(R.string.users_invite)) {
            tray.open(from.rect) { InviteTray() }
        }
        MenuRow(Ic.Link, stringResource(R.string.users_invitations)) {
            tray.open(from.rect) { InvitesTray() }
        }
        MenuRow(
            Ic.Lock,
            stringResource(R.string.users_unlock),
            sub = stringResource(R.string.users_unlock_sub),
        ) {
            tray.close()
            unlock()
        }
    }
}

/** Invitations that can still be used. A tap copies the link. */
@Composable
private fun InvitesTray() {
    val app = LocalApp.current
    val tray = LocalTray.current
    var invites by remember { mutableStateOf<List<JsonObject>?>(null) }
    var households by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    LaunchedEffect(Unit) {
        attempt {
            households = app.api.all("admin/households")
            invites = app.api.all("households/invitations").filter { it.int("usesLeft") > 0 }
        }
            .onFailure {
                tray.close()
                app.store.fail(it)
            }
    }
    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.users_invitations),
            style = MaterialTheme.typography.headlineMedium,
        )
        val loaded = invites
        if (loaded == null) Waiting()
        else if (loaded.isEmpty()) Hint(stringResource(R.string.users_no_invitations))
        else
            Group {
                loaded.forEachIndexed { i, invite ->
                    val household = households.firstOrNull { it.id == invite.str("householdId") }
                    InviteRow(invite, household?.name, divider = i < loaded.lastIndex)
                }
            }
    }
}

@Composable
private fun InviteRow(invite: JsonObject, household: String?, divider: Boolean) {
    val app = LocalApp.current
    val context = LocalContext.current
    val left = invite.int("usesLeft")
    MenuRow(
        Ic.Link,
        household ?: stringResource(R.string.users_invitation),
        sub = pluralStringResource(R.plurals.users_invitation_left, left, left),
        divider = divider,
        trailing = {
            Icon(
                Ic.Copy,
                stringResource(R.string.action_copy_link),
                Modifier.size(18.dp),
                MaterialTheme.colorScheme.outline,
            )
        },
    ) {
        copyText(context, app.session.inviteLink(invite.str("token")))
        app.store.say(R.string.message_link_copied)
    }
}
