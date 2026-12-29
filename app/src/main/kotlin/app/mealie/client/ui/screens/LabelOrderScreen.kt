package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.LabelPlace
import app.mealie.client.data.attempt
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.label
import app.mealie.client.data.toJson
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.components.Dot
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** The order the labels take on this shopping list. */
@Composable
fun LabelOrderScreen(listId: String) {
    val app = LocalApp.current
    val haptics = LocalHapticFeedback.current
    val load =
        rememberLoad("order-$listId") {
            shoppingList(listId).labelSettings.sortedBy { it.position }
        }
    val list = rememberLazyListState()
    val reorder =
        rememberReorderableLazyListState(list) { from, to ->
            val places = load.value.orEmpty().toMutableList()
            val fromIndex = places.indexOfFirst { it.id == from.key }
            val toIndex = places.indexOfFirst { it.id == to.key }
            if (fromIndex >= 0 && toIndex >= 0) {
                places.add(toIndex, places.removeAt(fromIndex))
                load.show(places)
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
        }
    fun save(places: List<LabelPlace>) {
        app.scope.launch {
            attempt {
                app.api.call(
                    "PUT",
                    "households/shopping/lists/$listId/label-settings",
                    places.mapIndexed(::placeJson).toJson(),
                )
            }
                .onSuccess { app.store.touchShopping() }
                .onFailure {
                    app.store.fail(it)
                    load.reload()
                }
        }
    }
    LoadPage(stringResource(R.string.order_title), load, list) { places ->
        if (places.isEmpty())
            item("e") {
                Empty(
                    Ic.Tags,
                    stringResource(R.string.order_empty),
                    stringResource(R.string.order_empty_text),
                )
            }
        else
            item("h") {
                Hint(stringResource(R.string.order_text), Modifier.padding(bottom = 14.dp))
            }
        itemsIndexed(places, key = { _, place -> place.id }) { i, place ->
            ReorderableItem(reorder, place.id) {
                GroupLine(i == 0, i == places.lastIndex, onClick = null) {
                    Dot(place.label.tint(), size = 12.dp)
                    Lines(place.label?.name.orEmpty())
                    Icon(
                        Ic.GripVertical,
                        stringResource(R.string.order_move),
                        Modifier.draggableHandle(
                                onDragStarted = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragStopped = { load.value?.let(::save) },
                            )
                            .size(20.dp),
                        MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}

private fun placeJson(position: Int, place: LabelPlace) =
    json(
        "id" to place.id,
        "shoppingListId" to place.shoppingListId,
        "labelId" to place.labelId,
        "position" to position,
    )
