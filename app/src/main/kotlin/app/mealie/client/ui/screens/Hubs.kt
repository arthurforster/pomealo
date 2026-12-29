package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.User
import app.mealie.client.data.supports
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.Tile

/** A page made of a few cards that lead on. */
@Composable
internal fun Hub(title: String, content: @Composable ColumnScope.() -> Unit) {
    val nav = LocalNav.current
    val scroll = rememberScrollState()
    Pinned(title, scroll, onBack = { nav.back() }) { top ->
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = top + 6.dp, bottom = 60.dp),
            content = content,
        )
    }
}

@Composable
fun SortingHub() {
    val nav = LocalNav.current
    fun go(kind: DataKind) = nav.go(Route.Panel(Sub.Data, kind.name))
    Hub(stringResource(R.string.hub_sorting)) {
        Caption(stringResource(R.string.hub_recipes))
        Group {
            MenuRow(
                Ic.FolderOpen,
                stringResource(R.string.hub_categories),
                duo = Tile.Sand,
                divider = true,
                chevron = true,
            ) {
                go(DataKind.Categories)
            }
            MenuRow(
                Ic.Tags,
                stringResource(R.string.hub_tags),
                duo = Tile.Violet,
                divider = true,
                chevron = true,
            ) {
                go(DataKind.Tags)
            }
            MenuRow(
                Ic.Utensils,
                stringResource(R.string.hub_tools),
                duo = Tile.Sky,
                chevron = true,
            ) {
                go(DataKind.Tools)
            }
        }
        Caption(stringResource(R.string.hub_ingredients), Modifier.padding(top = 8.dp))
        Group {
            MenuRow(
                Ic.Apple,
                stringResource(R.string.hub_foods),
                duo = Tile.Leaf,
                divider = true,
                chevron = true,
            ) {
                go(DataKind.Foods)
            }
            MenuRow(
                Ic.Ruler,
                stringResource(R.string.hub_units),
                duo = Tile.Blue,
                divider = true,
                chevron = true,
            ) {
                go(DataKind.Units)
            }
            MenuRow(
                Ic.ShoppingBasket,
                stringResource(R.string.hub_labels),
                duo = Tile.Orange,
                chevron = true,
            ) {
                go(DataKind.Labels)
            }
        }
    }
}

/** Everything the household shares. */
@Composable
fun HomeHub() {
    val app = LocalApp.current
    val user by app.store.user.collectAsStateWithLifecycle()
    val household = user?.household?.takeIf { it.isNotBlank() }
    Hub(household ?: stringResource(R.string.hub_household)) {
        user?.let { PeopleSection(it) }
        PlannerSection()
        user?.let { SettingsSection(it) }
    }
}

@Composable
private fun PeopleSection(user: User) {
    val nav = LocalNav.current
    val tray = LocalTray.current
    if (!user.canManage && !user.canInvite) return
    Caption(stringResource(R.string.hub_people))
    Group {
        val invite = remember { Anchor() }
        if (user.canManage)
            MenuRow(
                Ic.Users,
                stringResource(R.string.hub_members),
                duo = Tile.Blue,
                sub = stringResource(R.string.hub_members_sub),
                divider = user.canInvite,
                chevron = true,
            ) {
                nav.go(Route.Panel(Sub.Members))
            }
        if (user.canInvite)
            MenuRow(
                Ic.UserPlus,
                stringResource(R.string.hub_invite),
                duo = Tile.Leaf,
                modifier = Modifier.anchor(invite),
                chevron = true,
            ) {
                tray.open(invite.rect) { InviteTray() }
            }
    }
}

@Composable
private fun PlannerSection() {
    val nav = LocalNav.current
    val calendarFeed = LocalApp.current.session.server supports Feature.CalendarFeed
    Caption(stringResource(R.string.hub_planner), Modifier.padding(top = 8.dp))
    Group {
        MenuRow(
            Ic.Dices,
            stringResource(R.string.hub_rules),
            duo = Tile.Violet,
            divider = calendarFeed,
            chevron = true,
        ) {
            nav.go(Route.Panel(Sub.Rules))
        }
        if (calendarFeed)
            MenuRow(
                Ic.CalendarPlus,
                stringResource(R.string.hub_calendar),
                duo = Tile.Orange,
                sub = stringResource(R.string.hub_calendar_sub),
                chevron = true,
            ) {
                nav.go(Route.Panel(Sub.Calendar))
            }
    }
}

@Composable
private fun SettingsSection(user: User) {
    val nav = LocalNav.current
    if (!user.canManageHousehold && !user.canManage) return
    Caption(stringResource(R.string.hub_settings), Modifier.padding(top = 8.dp))
    Group {
        if (user.canManageHousehold)
            MenuRow(
                Ic.House,
                stringResource(R.string.hub_household_settings),
                duo = Tile.Sand,
                sub = stringResource(R.string.hub_household_settings_sub),
                divider = user.canManage,
                chevron = true,
            ) {
                nav.go(Route.Panel(Sub.Household))
            }
        if (user.canManage)
            MenuRow(
                Ic.Globe,
                stringResource(R.string.hub_group),
                duo = Tile.Sky,
                sub = user.group,
                chevron = true,
            ) {
                nav.go(Route.Panel(Sub.GroupPrefs))
            }
    }
}

@Composable
fun AutomationHub() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val user by app.store.user.collectAsStateWithLifecycle()
    Hub(stringResource(R.string.hub_automation)) {
        Hint(stringResource(R.string.hub_automation_text), Modifier.padding(bottom = 14.dp))
        Group {
            val household = user?.canManageHousehold == true
            val organize = user?.canOrganize == true
            if (household)
                MenuRow(
                    Ic.Bell,
                    stringResource(R.string.hub_notifiers),
                    duo = Tile.Red,
                    sub = stringResource(R.string.hub_notifiers_sub),
                    divider = true,
                    chevron = true,
                ) {
                    nav.go(Route.Panel(Sub.Notifiers))
                }
            if (household)
                MenuRow(
                    Ic.Webhook,
                    stringResource(R.string.hub_webhooks),
                    duo = Tile.Blue,
                    sub = stringResource(R.string.hub_webhooks_sub),
                    divider = organize,
                    chevron = true,
                ) {
                    nav.go(Route.Panel(Sub.Webhooks))
                }
            if (organize)
                MenuRow(
                    Ic.Zap,
                    stringResource(R.string.hub_actions),
                    duo = Tile.Orange,
                    sub = stringResource(R.string.hub_actions_sub),
                    chevron = true,
                ) {
                    nav.go(Route.Panel(Sub.Actions))
                }
        }
    }
}

/** For admins only: everything about the server as a whole. */
@Composable
fun AdminHub() {
    val nav = LocalNav.current
    Hub(stringResource(R.string.hub_admin)) {
        Caption(stringResource(R.string.hub_people))
        Group {
            MenuRow(
                Ic.Users,
                stringResource(R.string.hub_users),
                duo = Tile.Blue,
                divider = true,
                chevron = true,
            ) {
                nav.go(Route.Panel(Sub.Users))
            }
            MenuRow(
                Ic.House,
                stringResource(R.string.hub_households),
                duo = Tile.Leaf,
                divider = true,
                chevron = true,
            ) {
                nav.go(Route.Panel(Sub.Households))
            }
            MenuRow(Ic.Globe, stringResource(R.string.hub_groups), duo = Tile.Sky, chevron = true) {
                nav.go(Route.Panel(Sub.Groups))
            }
        }
        Caption(stringResource(R.string.hub_server), Modifier.padding(top = 8.dp))
        Group {
            MenuRow(
                Ic.Archive,
                stringResource(R.string.hub_backups),
                duo = Tile.Orange,
                divider = true,
                chevron = true,
            ) {
                nav.go(Route.Panel(Sub.Backups))
            }
            MenuRow(
                Ic.Wrench,
                stringResource(R.string.hub_maintenance),
                duo = Tile.Sand,
                divider = true,
                chevron = true,
            ) {
                nav.go(Route.Panel(Sub.Maintenance))
            }
            MenuRow(
                Ic.Activity,
                stringResource(R.string.hub_status),
                duo = Tile.Violet,
                sub = stringResource(R.string.hub_status_sub),
                chevron = true,
            ) {
                nav.go(Route.Panel(Sub.Server))
            }
        }
    }
}
