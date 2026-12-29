package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.ShoppingListSummary
import app.mealie.client.data.attempt
import app.mealie.client.data.label
import app.mealie.client.data.list
import app.mealie.client.data.obj
import app.mealie.client.data.plural
import app.mealie.client.data.str
import app.mealie.client.data.strings
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.Waiting
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** An ingredient that goes onto the list or stays off it. */
private class Part(val recipeId: String, val ingredient: JsonObject, picked: Boolean) {
    var picked by mutableStateOf(picked)

    @Composable
    fun label(): String =
        ingredient
            .str("display")
            .ifBlank { ingredient.str("note") }
            .ifBlank { stringResource(R.string.to_list_ingredient) }
}

/** Puts recipes, given as id and scale, onto a shopping list. */
@Composable
fun ToShoppingTray(recipes: List<Pair<String, Double>>) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val scope = rememberCoroutineScope()
    var lists by remember { mutableStateOf<List<ShoppingListSummary>?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        attempt { app.api.shoppingLists() }
            .onSuccess { lists = it }
            .onFailure {
                app.store.fail(it)
                tray.close()
            }
    }
    var choosing by remember { mutableStateOf(false) }
    // Stays null until somebody wants to choose; Mealie then adds everything.
    var parts by remember { mutableStateOf<List<Part>?>(null) }
    fun add(listId: String) {
        if (busy != null) return
        busy = listId
        scope.launch {
            val picked =
                parts
                    ?.groupBy { it.recipeId }
                    ?.mapValues { (_, all) -> all.filter { it.picked }.map { it.ingredient } }
            attempt { app.api.addRecipesToShopping(listId, recipes, picked) }
                .onSuccess {
                    app.session.lastShoppingList = listId
                    app.store.touchShopping()
                    app.store.say(
                        if (recipes.size == 1) txt(R.string.to_list_done)
                        else plural(R.plurals.to_list_done_many, recipes.size)
                    )
                    tray.close()
                }
                .onFailure {
                    app.store.fail(it)
                    busy = null
                }
        }
    }
    fun create(name: String) {
        scope.launch {
            attempt { app.api.createShoppingList(name) }
                .onSuccess { add(it.id) }
                .onFailure(app.store::fail)
        }
    }
    TrayPages(choosing, { if (it) 1 else 0 }) { choose ->
        if (choose) PartsPage(recipes, parts, { parts = it }) { choosing = false }
        else ListsPage(lists, busy, parts, ::add, ::create) { choosing = true }
    }
}

/** Which list it should be. */
@Composable
private fun ListsPage(
    lists: List<ShoppingListSummary>?,
    busy: String?,
    parts: List<Part>?,
    onAdd: (listId: String) -> Unit,
    onCreate: (name: String) -> Unit,
    onChoose: () -> Unit,
) {
    Column(Modifier.padding(24.dp)) {
        TrayTitle(stringResource(R.string.to_list_title))
        lists?.forEach { list ->
            MenuRow(
                Ic.ListChecks,
                list.name ?: stringResource(R.string.to_list_unnamed),
                sub = if (busy == list.id) stringResource(R.string.to_list_adding) else null,
            ) {
                onAdd(list.id)
            }
        }
        val defaultName = stringResource(R.string.to_list_default_name)
        if (lists?.isEmpty() == true)
            PillButton(
                stringResource(R.string.to_list_new),
                Modifier.fillMaxWidth(),
                Ic.Plus,
            ) {
                onCreate(defaultName)
            }
        MenuRow(
            Ic.SlidersHorizontal,
            if (parts == null) stringResource(R.string.to_list_choose)
            else
                pluralStringResource(
                    R.plurals.to_list_picked,
                    parts.size,
                    parts.size,
                    parts.count { it.picked },
                ),
            MaterialTheme.colorScheme.primary,
            chevron = true,
            onClick = onChoose,
        )
    }
}

/** Which ingredients are needed. */
@Composable
private fun PartsPage(
    recipes: List<Pair<String, Double>>,
    parts: List<Part>?,
    onLoaded: (List<Part>) -> Unit,
    back: () -> Unit,
) {
    val app = LocalApp.current
    Column(Modifier.padding(24.dp)) {
        BackTitle(stringResource(R.string.to_list_need), back)
        LaunchedEffect(Unit) {
            if (parts == null)
                attempt { app.loadParts(recipes.map { it.first }.distinct()) }
                    .onSuccess(onLoaded)
                    .onFailure {
                        app.store.fail(it)
                        back()
                    }
        }
        if (parts == null) Waiting()
        else {
            LazyColumn(Modifier.heightIn(max = 380.dp)) {
                items(parts) { part ->
                    TickRow(part.label(), part.picked) { part.picked = !part.picked }
                }
            }
            PillButton(
                stringResource(R.string.action_continue),
                Modifier.fillMaxWidth().padding(top = 12.dp),
                enabled = parts.any { it.picked },
                onClick = back,
            )
        }
    }
}

/** All ingredients of the recipes. What the household always has at home starts unpicked. */
private suspend fun MealieApp.loadParts(recipeIds: List<String>): List<Part> {
    val household = store.user.value?.householdSlug
    return recipeIds.flatMap { id ->
        api.one("recipes/$id").list("recipeIngredient").map { ingredient ->
            val stockedBy =
                ingredient.obj("food")?.strings("householdsWithIngredientFood").orEmpty()
            Part(id, ingredient, picked = household == null || household !in stockedBy)
        }
    }
}
