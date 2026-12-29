package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.id
import app.mealie.client.data.name
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** Auswahl von Kategorien und Tags für mehrere Rezepte auf einmal. */
class Sorting {
    val categories = mutableStateListOf<JsonObject>()
    val tags = mutableStateListOf<JsonObject>()
}

/** Suchfeld und Chips, beides in einem. [kinds] legt fest, was zur Wahl steht. */
@Composable
fun SortingChips(s: Sorting, kinds: List<String> = listOf("categories", "tags")) {
    val app = LocalApp.current
    var text by remember { mutableStateOf("") }
    val all = remember { mutableStateListOf<Pair<String, JsonObject>>() }
    val user = app.store.user.value
    LaunchedEffect(Unit) {
        kinds.forEach { k ->
            launch {
                runCatching { app.api.organizersRaw(k) }
                    .onSuccess { l -> all += l.sortedBy { it.name.lowercase() }.map { k to it } }
            }
        }
    }
    val q = text.trim()
    Field(text, { text = it }, stringResource(R.string.sorting_hint), icon = Ic.Tag)
    kinds.forEach { k ->
        val on = if (k == "tags") s.tags else s.categories
        val own = all.filter { it.first == k }.map { it.second }
        // Ohne Suche reichen die gewählten und ein paar zum Antippen.
        val shown =
            (on +
                    own.filter { o ->
                        on.none { it.id == o.id } && (q.isEmpty() || o.name.contains(q, true))
                    })
                .take(if (q.isEmpty()) on.size + 8 else 24)
        if (shown.isNotEmpty() || q.isNotEmpty()) {
            Label(
                if (k == "tags") stringResource(R.string.word_tags)
                else stringResource(R.string.word_categories)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                shown.forEach { o ->
                    key(o.id) {
                        val sel = on.any { it.id == o.id }
                        Chip(o.name, sel) { if (sel) on.removeAll { it.id == o.id } else on.add(o) }
                    }
                }
                if (
                    user?.canOrganize == true &&
                        q.isNotEmpty() &&
                        own.none { it.name.equals(q, true) }
                )
                    Chip(stringResource(R.string.choose_create, q), false, icon = Ic.Plus) {
                        app.scope.launch {
                            runCatching { app.api.createOrganizer(k, q) }
                                .onSuccess { o ->
                                    all.add(k to o)
                                    on.add(o)
                                    text = ""
                                }
                                .onFailure(app.store::fail)
                        }
                    }
            }
        }
    }
}
