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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = top + 6.dp, bottom = 60.dp), content = content)
    }
}

@Composable
fun SortingHub() {
    val nav = LocalNav.current
    fun go(k: DataKind) = nav.go(Route.Panel(Sub.Data, k.name))
    Hub("Kategorien und Zutaten") {
        Caption("Rezepte")
        Group {
            MenuRow(Ic.FolderOpen, "Kategorien", duo = Tile.Sand, divider = true, chevron = true) { go(DataKind.Categories) }
            MenuRow(Ic.Tags, "Tags", duo = Tile.Violet, divider = true, chevron = true) { go(DataKind.Tags) }
            MenuRow(Ic.Utensils, "Küchengeräte", duo = Tile.Sky, chevron = true) { go(DataKind.Tools) }
        }
        Caption("Zutaten", Modifier.padding(top = 8.dp))
        Group {
            MenuRow(Ic.Apple, "Lebensmittel", duo = Tile.Leaf, divider = true, chevron = true) { go(DataKind.Foods) }
            MenuRow(Ic.Ruler, "Einheiten", duo = Tile.Blue, divider = true, chevron = true) { go(DataKind.Units) }
            MenuRow(Ic.ShoppingBasket, "Einkaufskategorien", duo = Tile.Orange, chevron = true) { go(DataKind.Labels) }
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
    Hub(u?.household?.takeIf { it.isNotBlank() } ?: "Haushalt") {
        if (u?.canManage == true || u?.canInvite == true) Caption("Menschen")
        if (u?.canManage == true || u?.canInvite == true) Group {
            val a = remember { Anchor() }
            if (u?.canManage == true) MenuRow(Ic.Users, "Mitglieder", duo = Tile.Blue, sub = "Wer was darf", divider = u?.canInvite == true, chevron = true) { nav.go(Route.Panel(Sub.Members)) }
            if (u?.canInvite == true) MenuRow(Ic.UserPlus, "Jemanden einladen", duo = Tile.Leaf, modifier = Modifier.anchor(a), chevron = true) { tray.open(a.rect) { InviteTray() } }
        }
        Caption("Planer", Modifier.padding(top = 8.dp))
        Group {
            MenuRow(Ic.Dices, "Würfelregeln", duo = Tile.Violet, divider = app.session.server supports Feature.CalendarFeed, chevron = true) { nav.go(Route.Panel(Sub.Rules)) }
            if (app.session.server supports Feature.CalendarFeed) MenuRow(Ic.CalendarPlus, "Kalender-Abo", duo = Tile.Orange, sub = "Der Essensplan in deinem Kalender", chevron = true) { nav.go(Route.Panel(Sub.Calendar)) }
        }
        if (u?.canManageHousehold == true || u?.canManage == true) {
            Caption("Einstellungen", Modifier.padding(top = 8.dp))
            Group {
                if (u.canManageHousehold) MenuRow(Ic.House, "Haushalt", duo = Tile.Sand, sub = "Wochenbeginn, Sichtbarkeit, neue Rezepte", divider = u.canManage, chevron = true) { nav.go(Route.Panel(Sub.Household)) }
                if (u.canManage) MenuRow(Ic.Globe, "Gruppe", duo = Tile.Sky, sub = u.group, chevron = true) { nav.go(Route.Panel(Sub.GroupPrefs)) }
            }
        }
    }
}

@Composable
fun AutomationHub() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val user by app.store.user.collectAsStateWithLifecycle()
    Hub("Automatik") {
        Hint("Mealie sagt anderen Programmen Bescheid, sobald etwas passiert.", Modifier.padding(bottom = 14.dp))
        Group {
            val home = user?.canManageHousehold == true; val sort = user?.canOrganize == true
            if (home) MenuRow(Ic.Bell, "Benachrichtigungen", duo = Tile.Red, sub = "Aufs Handy, in den Chat oder per Mail", divider = true, chevron = true) { nav.go(Route.Panel(Sub.Notifiers)) }
            if (home) MenuRow(Ic.Webhook, "Webhooks", duo = Tile.Blue, sub = "Schickt täglich den Essensplan weiter", divider = sort, chevron = true) { nav.go(Route.Panel(Sub.Webhooks)) }
            if (sort) MenuRow(Ic.Zap, "Rezept-Aktionen", duo = Tile.Orange, sub = "Eigene Einträge im Menü jedes Rezepts", chevron = true) { nav.go(Route.Panel(Sub.Actions)) }
        }
    }
}

/** Nur für Admins: alles, was den ganzen Server betrifft. */
@Composable
fun AdminHub() {
    val nav = LocalNav.current
    Hub("Verwaltung") {
        Caption("Menschen")
        Group {
            MenuRow(Ic.Users, "Nutzer", duo = Tile.Blue, divider = true, chevron = true) { nav.go(Route.Panel(Sub.Users)) }
            MenuRow(Ic.House, "Haushalte", duo = Tile.Leaf, divider = true, chevron = true) { nav.go(Route.Panel(Sub.Households)) }
            MenuRow(Ic.Globe, "Gruppen", duo = Tile.Sky, chevron = true) { nav.go(Route.Panel(Sub.Groups)) }
        }
        Caption("Server", Modifier.padding(top = 8.dp))
        Group {
            MenuRow(Ic.Archive, "Sicherungen", duo = Tile.Orange, divider = true, chevron = true) { nav.go(Route.Panel(Sub.Backups)) }
            MenuRow(Ic.Wrench, "Wartung", duo = Tile.Sand, divider = true, chevron = true) { nav.go(Route.Panel(Sub.Maintenance)) }
            MenuRow(Ic.Activity, "Zustand", duo = Tile.Violet, sub = "Version, Prüfung und E-Mail", chevron = true) { nav.go(Route.Panel(Sub.Server)) }
        }
    }
}
