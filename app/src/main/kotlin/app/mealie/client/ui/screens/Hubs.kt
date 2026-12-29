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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.name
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

/** Seite aus wenigen Karten, die weiterführen. */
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
    fun go(k: DataKind) = nav.go(Route.Panel(Sub.Data, k.name))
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

/** Alles, was euren Haushalt gemeinsam betrifft. */
@Composable
fun HomeHub() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val user by app.store.user.collectAsStateWithLifecycle()
    val u = user
    Hub(u?.household?.takeIf { it.isNotBlank() } ?: stringResource(R.string.hub_household)) {
        if (u?.canManage == true || u?.canInvite == true)
            Caption(stringResource(R.string.hub_people))
        if (u?.canManage == true || u?.canInvite == true)
            Group {
                val a = remember { Anchor() }
                if (u?.canManage == true)
                    MenuRow(
                        Ic.Users,
                        stringResource(R.string.hub_members),
                        duo = Tile.Blue,
                        sub = stringResource(R.string.hub_members_sub),
                        divider = u?.canInvite == true,
                        chevron = true,
                    ) {
                        nav.go(Route.Panel(Sub.Members))
                    }
                if (u?.canInvite == true)
                    MenuRow(
                        Ic.UserPlus,
                        stringResource(R.string.hub_invite),
                        duo = Tile.Leaf,
                        modifier = Modifier.anchor(a),
                        chevron = true,
                    ) {
                        tray.open(a.rect) { InviteTray() }
                    }
            }
        Caption(stringResource(R.string.hub_planner), Modifier.padding(top = 8.dp))
        Group {
            MenuRow(
                Ic.Dices,
                stringResource(R.string.hub_rules),
                duo = Tile.Violet,
                divider = app.session.server supports Feature.CalendarFeed,
                chevron = true,
            ) {
                nav.go(Route.Panel(Sub.Rules))
            }
            if (app.session.server supports Feature.CalendarFeed)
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
        if (u?.canManageHousehold == true || u?.canManage == true) {
            Caption(stringResource(R.string.hub_settings), Modifier.padding(top = 8.dp))
            Group {
                if (u.canManageHousehold)
                    MenuRow(
                        Ic.House,
                        stringResource(R.string.hub_household_settings),
                        duo = Tile.Sand,
                        sub = stringResource(R.string.hub_household_settings_sub),
                        divider = u.canManage,
                        chevron = true,
                    ) {
                        nav.go(Route.Panel(Sub.Household))
                    }
                if (u.canManage)
                    MenuRow(
                        Ic.Globe,
                        stringResource(R.string.hub_group),
                        duo = Tile.Sky,
                        sub = u.group,
                        chevron = true,
                    ) {
                        nav.go(Route.Panel(Sub.GroupPrefs))
                    }
            }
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
            val home = user?.canManageHousehold == true
            val sort = user?.canOrganize == true
            if (home)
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
            if (home)
                MenuRow(
                    Ic.Webhook,
                    stringResource(R.string.hub_webhooks),
                    duo = Tile.Blue,
                    sub = stringResource(R.string.hub_webhooks_sub),
                    divider = sort,
                    chevron = true,
                ) {
                    nav.go(Route.Panel(Sub.Webhooks))
                }
            if (sort)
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

/** Nur für Admins: alles, was den ganzen Server betrifft. */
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
