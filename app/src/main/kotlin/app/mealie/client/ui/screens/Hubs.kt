package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Pinned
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
