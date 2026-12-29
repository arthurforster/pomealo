package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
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
import app.mealie.client.data.attempt
import app.mealie.client.data.id
import app.mealie.client.data.name
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** Categories and tags picked for several recipes at once. */
class Sorting {
    val categories = mutableStateListOf<JsonObject>()
    val tags = mutableStateListOf<JsonObject>()
}

/** Search field and chips in one. [kinds] sets what is on offer. */
@Composable
fun SortingChips(sorting: Sorting, kinds: List<String> = listOf("categories", "tags")) {
    val app = LocalApp.current
    var text by remember { mutableStateOf("") }
    // Kind to one category or tag of that kind.
    val all = remember { mutableStateListOf<Pair<String, JsonObject>>() }
    LaunchedEffect(Unit) {
        kinds.forEach { kind ->
            launch {
                attempt { app.api.organizersRaw(kind) }
                    .onSuccess { loaded ->
                        all += loaded.sortedBy { it.name.lowercase() }.map { kind to it }
                    }
            }
        }
    }
    val term = text.trim()
    Field(text, { text = it }, stringResource(R.string.sorting_hint), icon = Ic.Tag)
    kinds.forEach { kind ->
        val picked = if (kind == "tags") sorting.tags else sorting.categories
        val known = all.filter { it.first == kind }.map { it.second }
        val shown = shownFor(term, picked, known)
        if (shown.isNotEmpty() || term.isNotEmpty()) {
            Label(
                if (kind == "tags") stringResource(R.string.word_tags)
                else stringResource(R.string.word_categories)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                shown.forEach { option ->
                    key(option.id) {
                        val on = picked.any { it.id == option.id }
                        Chip(option.name, on) {
                            if (on) picked.removeAll { it.id == option.id } else picked.add(option)
                        }
                    }
                }
                if (
                    app.store.user.value?.canOrganize == true &&
                        term.isNotEmpty() &&
                        known.none { it.name.equals(term, true) }
                )
                    Chip(stringResource(R.string.choose_create, term), false, icon = Ic.Plus) {
                        app.scope.launch {
                            attempt { app.api.createOrganizer(kind, term) }
                                .onSuccess { created ->
                                    all.add(kind to created)
                                    picked.add(created)
                                    text = ""
                                }
                                .onFailure(app.store::fail)
                        }
                    }
            }
        }
    }
}

/** Picked ones first. Without a search term those and a few more to tap are enough. */
private fun shownFor(
    term: String,
    picked: List<JsonObject>,
    known: List<JsonObject>,
): List<JsonObject> {
    val others = known.filter { option ->
        picked.none { it.id == option.id } && (term.isEmpty() || option.name.contains(term, true))
    }
    return (picked + others).take(if (term.isEmpty()) picked.size + 8 else 24)
}
