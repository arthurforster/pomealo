package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Organizer
import app.mealie.client.data.Quantities
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.Sort
import app.mealie.client.data.Store
import app.mealie.client.data.attempt
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Sort order and filters for the recipe list. The button says how many recipes will be left. */
@Composable
fun FilterTray(start: RecipeQuery, store: Store, apply: (RecipeQuery) -> Unit) {
    val tray = LocalTray.current
    var query by remember { mutableStateOf(start) }
    var categories by remember { mutableStateOf<List<Organizer>>(emptyList()) }
    var tags by remember { mutableStateOf<List<Organizer>>(emptyList()) }
    val count by
        produceState<Int?>(null, query) {
            delay(180)
            value = attempt { store.api.recipes(query, 1, 1).total }.getOrNull()
        }
    LaunchedEffect(Unit) {
        launch { attempt { store.api.categories() }.onSuccess { categories = it } }
        launch {
            attempt { store.api.tags() }
                .onSuccess { all -> tags = all.sortedByDescending { it.recipeCount }.take(40) }
        }
    }
    Column(Modifier.padding(24.dp)) {
        TrayTitle(stringResource(R.string.filter_title)) {
            if (query.activeFilters > 0)
                Text(
                    stringResource(R.string.filter_reset),
                    pressIcon { query = RecipeQuery(sort = query.sort) },
                    MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
        }
        Column(
            Modifier.weight(1f, false).heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(10.dp),
        ) {
            ChipGroup(stringResource(R.string.filter_sort)) {
                Sort.entries.forEach { sort ->
                    Chip(stringResource(sort.label), query.sort == sort) {
                        query = query.copy(sort = sort, seed = System.nanoTime().toString())
                    }
                }
            }
            ChipGroup(stringResource(R.string.filter_time)) {
                listOf(15, 30, 45, 60).forEach { minutes ->
                    val on = query.maxMinutes == minutes
                    Chip(stringResource(R.string.filter_up_to_minutes, minutes), on) {
                        query = query.copy(maxMinutes = if (on) null else minutes)
                    }
                }
            }
            ChipGroup(stringResource(R.string.filter_rating), lineGap = 0.dp) {
                listOf(3, 4, 5).forEach { stars ->
                    val on = query.minRating == stars
                    Chip(
                        if (stars == 5) Quantities.number(5.0, 0)
                        else stringResource(R.string.filter_stars_from, stars),
                        on,
                        icon = Ic.Star,
                    ) {
                        query = query.copy(minRating = if (on) null else stars)
                    }
                }
            }
            if (categories.isNotEmpty())
                ChipGroup(stringResource(R.string.filter_category)) {
                    OrganizerChips(categories, query.categories) {
                        query = query.copy(categories = it)
                    }
                }
            if (tags.isNotEmpty())
                ChipGroup(stringResource(R.string.filter_tags)) {
                    OrganizerChips(tags, query.tags) { query = query.copy(tags = it) }
                }
        }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp)) {
            PillButton(
                count?.let { pluralStringResource(R.plurals.filter_show, it, it) }
                    ?: stringResource(R.string.filter_show_plain),
                Modifier.weight(1f),
            ) {
                apply(query)
                tray.close()
            }
        }
    }
}

@Composable
private fun ColumnScope.ChipGroup(
    title: String,
    lineGap: Dp = 8.dp,
    chips: @Composable () -> Unit,
) {
    Label(title)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(lineGap),
    ) {
        chips()
    }
}

/** One chip per category or tag; several can be on at once. */
@Composable
private fun OrganizerChips(
    all: List<Organizer>,
    chosen: Set<String>,
    onChange: (Set<String>) -> Unit,
) = all.forEach { organizer ->
    val on = organizer.slug in chosen
    Chip(organizer.name, on) {
        onChange(if (on) chosen - organizer.slug else chosen + organizer.slug)
    }
}
