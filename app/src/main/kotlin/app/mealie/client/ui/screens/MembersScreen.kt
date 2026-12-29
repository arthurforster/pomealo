package app.mealie.client.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.comma
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.joined
import app.mealie.client.data.json
import app.mealie.client.data.str
import app.mealie.client.data.txt
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.components.text
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private class Right(val key: String, @param:StringRes val title: Int, @param:StringRes val sub: Int)

private val Rights =
    listOf(
        Right("canOrganize", R.string.right_organize, R.string.right_organize_sub),
        Right("canInvite", R.string.right_invite, R.string.right_invite_sub),
        Right("canManageHousehold", R.string.right_household, R.string.right_household_sub),
        Right("canManage", R.string.right_group, R.string.right_group_sub),
    )

/** The four rights of a [user] as switches. Admins have them all. */
@Composable
internal fun RightsSwitches(
    user: JsonObject,
    enabled: Boolean,
    onChange: (String, Boolean) -> Unit,
) = Group {
    Rights.forEachIndexed { i, right ->
        SwitchRow(
            stringResource(right.title),
            user.flag(right.key) || user.flag("admin"),
            sub = stringResource(right.sub),
            divider = i < Rights.lastIndex,
            enabled = enabled,
        ) {
            onChange(right.key, it)
        }
    }
}

/** The full name of a user, or the user name while there is none. */
internal val JsonObject.displayName
    get() = str("fullName").ifBlank { str("username") }

@Composable
fun MembersScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val me by app.store.user.collectAsStateWithLifecycle()
    val load = rememberLoad("members") { all("households/members") }
    val invite = remember { Anchor() }
    LoadPage(
        stringResource(R.string.members_title),
        load,
        actions = {
            if (me?.canInvite == true)
                RoundButton(
                    Ic.UserPlus,
                    stringResource(R.string.invite_title),
                    Modifier.anchor(invite),
                ) {
                    tray.open(invite.rect) { InviteTray() }
                }
        },
    ) { members ->
        itemsIndexed(members, key = { _, member -> member.id }) { i, member ->
            val anchor = remember { Anchor() }
            GroupLine(
                i == 0,
                i == members.lastIndex,
                Modifier.anchor(anchor),
                {
                    tray.open(anchor.rect) {
                        MemberTray(member) { changed ->
                            val all = load.value.orEmpty()
                            load.show(all.map { if (it.id == changed.id) changed else it })
                        }
                    }
                },
            ) {
                val name = member.displayName
                Avatar(member.id, name, 42.dp, version = member.str("cacheKey"))
                Lines(
                    if (member.id == me?.id) stringResource(R.string.person_is_you, name) else name,
                    rightsOf(member).text(),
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

private fun rightsOf(member: JsonObject): Txt {
    if (member.flag("admin")) return txt(R.string.members_all_rights)
    val rights = Rights.filter { member.flag(it.key) }.map { txt(it.title) }
    return if (rights.isEmpty()) txt(R.string.members_no_rights) else rights.joined(comma)
}

@Composable
private fun MemberTray(start: JsonObject, onChange: (JsonObject) -> Unit) {
    val app = LocalApp.current
    val me by app.store.user.collectAsStateWithLifecycle()
    var member by remember { mutableStateOf(start) }
    val name = member.displayName
    val isMe = member.id == me?.id
    val canChange = me?.canManage == true && !isMe && !member.flag("admin")
    fun show(now: JsonObject) {
        member = now
        onChange(now)
    }
    fun change(right: String, on: Boolean) {
        val before = member
        val after = before.with(right to on)
        show(after)
        app.scope.launch {
            attempt { app.api.call("PUT", "households/permissions", permissions(after)) }
                .onFailure {
                    show(before)
                    app.store.fail(it)
                }
        }
    }
    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(member.id, name, 52.dp, version = member.str("cacheKey"))
            Lines(name, member.str("email"))
        }
        RightsSwitches(member, canChange, ::change)
        if (!canChange)
            Hint(
                if (isMe) stringResource(R.string.members_self)
                else if (member.flag("admin")) stringResource(R.string.members_admin)
                else stringResource(R.string.members_need_group)
            )
    }
}

private fun permissions(member: JsonObject) =
    json(
        "userId" to member.id,
        "canInvite" to member.flag("canInvite"),
        "canManage" to member.flag("canManage"),
        "canManageHousehold" to member.flag("canManageHousehold"),
        "canOrganize" to member.flag("canOrganize"),
    )
