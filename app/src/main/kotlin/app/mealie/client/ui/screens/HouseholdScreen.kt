package app.mealie.client.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.Quantities
import app.mealie.client.data.comma
import app.mealie.client.data.copyText
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.int
import app.mealie.client.data.joined
import app.mealie.client.data.json
import app.mealie.client.data.label
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.shareText
import app.mealie.client.data.str
import app.mealie.client.data.supports
import app.mealie.client.data.txt
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.InfoRow
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.theme.Ic
import java.time.DayOfWeek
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

/** Die vier Rechte als Schalter. */
@Composable
internal fun RightsSwitches(u: JsonObject, enabled: Boolean, onChange: (String, Boolean) -> Unit) =
    Group {
        Rights.forEachIndexed { i, r ->
            SwitchRow(
                stringResource(r.title),
                u.flag(r.key) || u.flag("admin"),
                sub = stringResource(r.sub),
                divider = i < Rights.lastIndex,
                enabled = enabled,
            ) {
                onChange(r.key, it)
            }
        }
    }

@Composable
fun MembersScreen() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val me by app.store.user.collectAsStateWithLifecycle()
    val load = rememberLoad("members") { all("households/members") }
    val plus = remember { Anchor() }
    LoadPage(
        stringResource(R.string.members_title),
        load,
        actions = {
            if (me?.canInvite == true)
                RoundButton(
                    Ic.UserPlus,
                    stringResource(R.string.invite_title),
                    Modifier.anchor(plus),
                ) {
                    tray.open(plus.rect) { InviteTray() }
                }
        },
    ) { l ->
        itemsIndexed(l, key = { _, u -> u.id }) { i, u ->
            val a = remember { Anchor() }
            val title = u.str("fullName").ifBlank { u.str("username") }
            GroupLine(
                i == 0,
                i == l.lastIndex,
                Modifier.anchor(a),
                {
                    tray.open(a.rect) {
                        MemberTray(u) { n ->
                            load.show(load.value.orEmpty().map { if (it.id == n.id) n else it })
                        }
                    }
                },
            ) {
                Avatar(u.id, title, 42.dp, version = u.str("cacheKey"))
                Lines(
                    if (u.id == me?.id) stringResource(R.string.person_is_you, title) else title,
                    if (u.flag("admin")) stringResource(R.string.members_all_rights)
                    else
                        Rights.filter { u.flag(it.key) }
                            .map { txt(it.title) }
                            .ifEmpty { listOf(txt(R.string.members_no_rights)) }
                            .joined(comma)
                            .text(),
                )
                Icon(Ic.ChevronRight, null, Modifier.size(17.dp), c.outline)
            }
        }
    }
}

@Composable
private fun MemberTray(start: JsonObject, onChange: (JsonObject) -> Unit) {
    val app = LocalApp.current
    val me by app.store.user.collectAsStateWithLifecycle()
    var u by remember { mutableStateOf(start) }
    val title = u.str("fullName").ifBlank { u.str("username") }
    val self = u.id == me?.id
    val can = me?.canManage == true && !self && !u.flag("admin")
    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(u.id, title, 52.dp, version = u.str("cacheKey"))
            Lines(title, u.str("email"))
        }
        RightsSwitches(u, can) { k, on ->
            val old = u
            u = u.with(k to on)
            val n = u
            onChange(n)
            app.scope.launch {
                runCatching {
                        app.api.call(
                            "PUT",
                            "households/permissions",
                            json(
                                "userId" to n.id,
                                "canInvite" to n.flag("canInvite"),
                                "canManage" to n.flag("canManage"),
                                "canManageHousehold" to n.flag("canManageHousehold"),
                                "canOrganize" to n.flag("canOrganize"),
                            ),
                        )
                    }
                    .onFailure {
                        u = old
                        onChange(old)
                        app.store.fail(it)
                    }
            }
        }
        if (!can)
            Hint(
                if (self) stringResource(R.string.members_self)
                else if (u.flag("admin")) stringResource(R.string.members_admin)
                else stringResource(R.string.members_need_group)
            )
    }
}

/**
 * Einladung als Link: verschicken, kopieren oder von Mealie mailen lassen. Admins wählen auch den
 * Haushalt.
 */
@Composable
internal fun InviteTray(household: JsonObject? = null) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val me by app.store.user.collectAsStateWithLifecycle()
    var uses by remember { mutableIntStateOf(1) }
    var home by remember { mutableStateOf(household) }
    var homes by remember { mutableStateOf<List<JsonObject>?>(null) }
    var page by remember { mutableIntStateOf(0) }
    var token by remember { mutableStateOf<String?>(null) }
    var mail by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    if (me?.admin == true)
        LaunchedEffect(Unit) {
            runCatching { app.api.all("admin/households") }
                .onSuccess {
                    homes = it
                    if (home == null) home = it.firstOrNull { h -> h.id == me?.householdId }
                }
        }
    val link = app.session.baseUrl.orEmpty().trimEnd('/') + "/register?token=$token"
    fun send() {
        if (busy || '@' !in mail) return
        busy = true
        app.scope.launch {
            runCatching {
                    app.api.call(
                        "POST",
                        "households/invitations/email",
                        json("email" to mail.trim(), "token" to token),
                    ) as JsonObject
                }
                .onSuccess {
                    if (it.flag("success")) {
                        tray.close()
                        app.store.say(R.string.invite_sent)
                    } else app.store.say(R.string.invite_no_mail)
                }
                .onFailure(app.store::fail)
            busy = false
        }
    }
    TrayPages(page, { it }) { p ->
        when (p) {
            1 ->
                Choose(
                    stringResource(R.string.invite_household),
                    homes,
                    { it.id == home?.id },
                    { it.name },
                    { it.str("group") },
                    onBack = { page = 0 },
                ) {
                    home = it ?: home
                    page = 0
                }
            else ->
                Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
                    if (token == null) {
                        Text(
                            stringResource(R.string.invite_title),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Group {
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                Arrangement.spacedBy(10.dp),
                                Alignment.CenterVertically,
                            ) {
                                Lines(
                                    stringResource(R.string.invite_valid_for),
                                    pluralStringResource(R.plurals.people_count, uses, uses),
                                )
                                RoundButton(
                                    Ic.Minus,
                                    stringResource(R.string.invite_less),
                                    size = 38.dp,
                                ) {
                                    if (uses > 1) uses--
                                }
                                MorphText(
                                    Quantities.number(uses.toDouble(), 0),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                RoundButton(
                                    Ic.Plus,
                                    stringResource(R.string.invite_more),
                                    size = 38.dp,
                                ) {
                                    if (uses < 50) uses++
                                }
                            }
                            if ((homes?.size ?: 0) > 1)
                                MenuRow(
                                    null,
                                    stringResource(R.string.invite_household),
                                    value = home?.name,
                                    chevron = true,
                                ) {
                                    page = 1
                                }
                        }
                        PillButton(
                            stringResource(R.string.invite_create_link),
                            Modifier.fillMaxWidth(),
                            Ic.Link,
                            loading = busy,
                        ) {
                            busy = true
                            val h = home
                            val body =
                                if (me?.admin == true && h != null)
                                    json(
                                        "uses" to uses,
                                        "groupId" to h.str("groupId"),
                                        "householdId" to h.id,
                                    )
                                else json("uses" to uses)
                            app.scope.launch {
                                runCatching {
                                        app.api.call("POST", "households/invitations", body)
                                            as JsonObject
                                    }
                                    .onSuccess { token = it.str("token") }
                                    .onFailure(app.store::fail)
                                busy = false
                            }
                        }
                    } else {
                        Text(
                            stringResource(R.string.invite_ready),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            stringResource(R.string.invite_text),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        PillButton(
                            stringResource(R.string.action_share_link),
                            Modifier.fillMaxWidth(),
                            Ic.Share,
                        ) {
                            shareText(ctx, link)
                        }
                        PillButton(
                            stringResource(R.string.action_copy_link),
                            Modifier.fillMaxWidth(),
                            Ic.Copy,
                            container = MaterialTheme.colorScheme.surfaceContainer,
                            content = MaterialTheme.colorScheme.onSurface,
                        ) {
                            copyText(ctx, link)
                            app.store.say(R.string.message_link_copied)
                        }
                        Field(
                            mail,
                            { mail = it },
                            stringResource(R.string.invite_mail_hint),
                            icon = Ic.Mail,
                            keyboard =
                                KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Send,
                                ),
                            actions = KeyboardActions(onSend = { send() }),
                            trailing =
                                if ('@' !in mail) null
                                else {
                                    {
                                        Icon(
                                            Ic.Send,
                                            stringResource(R.string.action_send),
                                            pressIcon { send() }.size(20.dp),
                                            MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                },
                        )
                    }
                }
        }
    }
}

private fun weekday(i: Int) = DayOfWeek.of(if (i == 0) 7 else i).label()

/** Schalter für Haushalt oder Gruppe; jede Änderung gilt sofort. */
@Composable
internal fun HouseholdSwitches(p: JsonObject, change: (Pair<String, Any?>) -> Unit) {
    val tray = LocalTray.current
    Column {
        Caption(stringResource(R.string.house_week))
        Group {
            val a = remember { Anchor() }
            MenuRow(
                null,
                stringResource(R.string.house_week_start),
                value = weekday(p.int("firstDayOfWeek").coerceIn(0, 6)),
                modifier = Modifier.anchor(a),
                chevron = true,
            ) {
                tray.open(a.rect) {
                    Choose(
                        stringResource(R.string.house_week_start_title),
                        listOf(1, 2, 3, 4, 5, 6, 0),
                        { it == p.int("firstDayOfWeek") },
                        ::weekday,
                    ) {
                        if (it != null) change("firstDayOfWeek" to it)
                        tray.close()
                    }
                }
            }
        }
        Caption(stringResource(R.string.house_visibility), Modifier.padding(top = 14.dp))
        Group {
            SwitchRow(
                stringResource(R.string.house_private),
                p.flag("privateHousehold"),
                sub = stringResource(R.string.house_private_sub),
                divider = true,
            ) {
                change("privateHousehold" to it)
            }
            SwitchRow(
                stringResource(R.string.house_lock),
                p.flag("lockRecipeEditsFromOtherHouseholds"),
                sub = stringResource(R.string.house_lock_sub),
                divider = true,
            ) {
                change("lockRecipeEditsFromOtherHouseholds" to it)
            }
            if ("showAnnouncements" in p)
                SwitchRow(
                    stringResource(R.string.mealie_news),
                    p.flag("showAnnouncements"),
                    sub = stringResource(R.string.mealie_news_sub),
                ) {
                    change("showAnnouncements" to it)
                }
        }
        Caption(stringResource(R.string.house_new_recipes), Modifier.padding(top = 14.dp))
        Group {
            SwitchRow(
                stringResource(R.string.house_new_public),
                p.flag("recipePublic"),
                divider = true,
            ) {
                change("recipePublic" to it)
            }
            SwitchRow(
                stringResource(R.string.house_new_nutrition),
                p.flag("recipeShowNutrition"),
                divider = true,
            ) {
                change("recipeShowNutrition" to it)
            }
            SwitchRow(
                stringResource(R.string.house_new_assets),
                p.flag("recipeShowAssets"),
                divider = true,
            ) {
                change("recipeShowAssets" to it)
            }
            SwitchRow(
                stringResource(R.string.house_new_landscape),
                p.flag("recipeLandscapeView"),
                sub = stringResource(R.string.house_new_landscape_sub),
                divider = true,
            ) {
                change("recipeLandscapeView" to it)
            }
            SwitchRow(
                stringResource(R.string.house_new_comments),
                p.flag("recipeDisableComments"),
            ) {
                change("recipeDisableComments" to it)
            }
        }
    }
}

@Composable
fun HouseholdScreen() {
    val app = LocalApp.current
    val load = rememberLoad("home-prefs") { one("households/preferences") }
    LoadPage(stringResource(R.string.invite_household), load) { p ->
        item {
            HouseholdSwitches(p) { ch ->
                val n = p.with(ch)
                load.change(n) {
                    app.api.call("PUT", "households/preferences", n)
                    if (ch.first == "firstDayOfWeek") {
                        app.session.weekStart = ch.second as Int
                        app.session.weekChosen = true
                        app.store.touchPlan()
                    }
                    app.store.refreshProfile()
                }
            }
        }
    }
}

@Composable
fun GroupPrefsScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val load =
        rememberLoad("group-prefs") {
            json("p" to one("groups/preferences"), "s" to one("groups/storage"))
        }
    LoadPage(stringResource(R.string.group_page_title), load) { v ->
        val p = v.obj("p") ?: return@LoadPage
        fun set(ch: Pair<String, Any?>) {
            val n = p.with(ch)
            load.change(v.with("p" to n)) { app.api.call("PUT", "groups/preferences", n) }
        }
        item("h") {
            Hint(stringResource(R.string.group_page_text), Modifier.padding(bottom = 14.dp))
        }
        item("p") {
            Group {
                SwitchRow(
                    stringResource(R.string.group_private),
                    p.flag("privateGroup"),
                    sub = stringResource(R.string.group_page_private_sub),
                    divider = true,
                ) {
                    set("privateGroup" to it)
                }
                if ("showAnnouncements" in p)
                    SwitchRow(
                        stringResource(R.string.mealie_news),
                        p.flag("showAnnouncements"),
                        sub = stringResource(R.string.mealie_news_sub),
                    ) {
                        set("showAnnouncements" to it)
                    }
            }
        }
        item("s") {
            val s = v.obj("s")
            Caption(stringResource(R.string.group_page_storage), Modifier.padding(top = 14.dp))
            Group {
                InfoRow(
                    stringResource(R.string.group_page_used),
                    s?.str("usedStorageStr"),
                    app.session.server supports Feature.AiProviders,
                )
                if (app.session.server supports Feature.AiProviders)
                    MenuRow(
                        Ic.Sparkles,
                        stringResource(R.string.group_page_ai),
                        divider = app.session.server supports Feature.AiPrompts,
                        chevron = true,
                    ) {
                        nav.go(Route.Ai)
                    }
                if (app.session.server supports Feature.AiPrompts)
                    MenuRow(
                        Ic.ScrollText,
                        stringResource(R.string.group_page_prompts),
                        sub = stringResource(R.string.group_page_prompts_sub),
                        chevron = true,
                    ) {
                        nav.go(Route.Panel(Sub.Prompts))
                    }
            }
        }
    }
}
