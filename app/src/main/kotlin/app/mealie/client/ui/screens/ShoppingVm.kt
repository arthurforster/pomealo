package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mealie.client.data.ListRecipe
import app.mealie.client.data.MLabel
import app.mealie.client.data.MealieJson
import app.mealie.client.data.ParsedIngredient
import app.mealie.client.data.SessionStore
import app.mealie.client.data.ShoppingChange
import app.mealie.client.data.ShoppingItem
import app.mealie.client.data.ShoppingList
import app.mealie.client.data.ShoppingListSummary
import app.mealie.client.data.Store
import app.mealie.client.data.attempt
import app.mealie.client.data.json
import app.mealie.client.data.shoppingLines
import app.mealie.client.data.with
import java.util.UUID
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Id prefix of rows the server has not confirmed yet. */
private const val DRAFT_PREFIX = "draft-"

internal val ShoppingItem.isDraft
    get() = id.startsWith(DRAFT_PREFIX)

class ShoppingVm(val store: Store, private val session: SessionStore) : ViewModel() {
    var lists by mutableStateOf<List<ShoppingListSummary>>(emptyList())
        private set

    var current by mutableStateOf<String?>(session.lastShoppingList)
        private set

    var items by mutableStateOf<List<ShoppingItem>>(emptyList())
        private set

    var loading by mutableStateOf(true)
        private set

    var error by mutableStateOf<Throwable?>(null)
        private set

    /** Goes up each time the last open item gets ticked; every step sets off confetti. */
    var party by mutableIntStateOf(0)
        private set

    var labels by mutableStateOf<List<MLabel>?>(null)
        private set

    /** Position of each label on this list. */
    var order by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    var recipes by mutableStateOf<List<ListRecipe>>(emptyList())
        private set

    private val write = Mutex()
    private var pending = 0

    /** Counts our own changes so that an older server answer cannot undo them on screen. */
    private var edits = 0

    /** Draft id → item as saved by the server. */
    private val saved = HashMap<String, ShoppingItem>()

    /** Server id → draft id, under which the row lives on. */
    private val keys = HashMap<String, String>()

    /** Drafts that Mealie folded into an item that was already on the list. */
    private val merged = HashSet<String>()

    /** The list whose items are on screen. */
    private var opened: String? = null

    /** Stable row key: survives the switch from draft to server id. */
    fun key(item: ShoppingItem) = keys[item.id] ?: item.id

    init {
        viewModelScope.launch {
            store.shoppingChanged.drop(1).collect {
                current = session.lastShoppingList ?: current
                load()
            }
        }
    }

    suspend fun load() {
        val editsBefore = edits
        attempt {
            showCached(editsBefore)
            lists = store.api.shoppingLists()
            val id = lists.firstOrNull { it.id == current }?.id ?: lists.firstOrNull()?.id
            current = id
            opened = id
            if (id == null) items = emptyList() else fetch(id, editsBefore)
            error = null
        }
            .onFailure { error = it }
        loading = false
    }

    /**
     * Only when a list is opened for the first time: one that was just emptied really is empty and
     * must not come back from the cache.
     */
    private suspend fun showCached(editsBefore: Int) {
        val id = current?.takeIf { it != opened } ?: return
        opened = id
        val cached = store.read("list-$id", ShoppingList.serializer()) ?: return
        if (editsBefore == edits && current == id) show(cached)
    }

    private suspend fun fetch(id: String, editsBefore: Int) {
        val list = store.api.shoppingList(id)
        // Our own changes that are still on their way win over the server state.
        if (pending == 0 && editsBefore == edits && current == id) {
            show(list)
            store.write("list-$id", ShoppingList.serializer(), list)
        }
    }

    private fun show(list: ShoppingList) {
        items = list.listItems
        order = list.labelSettings.associate { it.labelId to it.position }
        recipes = list.recipeReferences.filter { it.recipe != null }
    }

    fun select(id: String) {
        current = id
        opened = null
        session.lastShoppingList = id
        items = emptyList()
        recipes = emptyList()
        viewModelScope.launch { load() }
    }

    /** Sends one change after the other; the list reloads once the last one is through. */
    private fun change(request: suspend () -> Unit) {
        pending++
        edits++
        viewModelScope.launch {
            val result =
                try {
                    attempt { write.withLock { request() } }
                } finally {
                    pending--
                }
            result.onFailure { store.fail(it) }
            if (result.isFailure || pending == 0) load()
        }
    }

    fun toggle(item: ShoppingItem) {
        items = items.map { if (it.id == item.id) it.copy(checked = !item.checked) else it }
        if (!item.checked && items.size > 2 && items.all { it.checked }) party++
        change { store.api.setShoppingChecked(listOf(saved[item.id] ?: item), !item.checked) }
    }

    fun checkAll(on: Boolean) {
        val affected = items.filter { it.checked != on }
        items = items.map { it.copy(checked = on) }
        change { store.api.setShoppingChecked(affected.map { saved[it.id] ?: it }, on) }
    }

    fun edit(item: ShoppingItem, new: ShoppingItem) {
        items = items.map { if (it.id == item.id) new else it }
        change { store.api.saveShoppingItem(new.copy(id = saved[item.id]?.id ?: item.id)) }
    }

    /** Puts a recipe on the list once more, or takes it off once. */
    fun changeRecipe(recipe: ListRecipe, more: Boolean) {
        val id = current ?: return
        val step = if (more) 1 else -1
        recipes =
            recipes
                .map {
                    if (it.recipeId == recipe.recipeId)
                        it.copy(recipeQuantity = it.recipeQuantity + step)
                    else it
                }
                .filter { it.recipeQuantity > 0 }
        change {
            if (more) store.api.addRecipesToShopping(id, listOf(recipe.recipeId to 1.0))
            else
                store.api.call(
                    "POST",
                    "households/shopping/lists/$id/recipe/${recipe.recipeId}/delete",
                    json("recipeDecrementQuantity" to 1),
                )
        }
    }

    fun rename(id: String, name: String) {
        lists = lists.map { if (it.id == id) it.copy(name = name) else it }
        change {
            store.api.call(
                "PUT",
                "households/shopping/lists/$id",
                store.api.one("households/shopping/lists/$id").with("name" to name),
            )
        }
    }

    fun remove(gone: List<ShoppingItem>) {
        val ids = gone.mapTo(HashSet()) { it.id }
        items = items.filterNot { it.id in ids }
        // If a new row was merged into an existing item, that item stays.
        change {
            store.api.deleteShoppingItems(
                ids.filterNot { it in merged }.map { saved[it]?.id ?: it }
            )
        }
    }

    /**
     * Shows up at the top of the list at once. As soon as Mealie has recognised the food, the row
     * takes over its data and moves to its label.
     */
    fun add(text: String) {
        val id = current ?: return
        val lines = shoppingLines(text)
        val drafts = lines.map { line ->
            ShoppingItem(
                "$DRAFT_PREFIX${UUID.randomUUID()}",
                id,
                if (line.any(Char::isDigit)) 0.0 else 1.0,
                note = line,
            )
        }
        items = items + drafts
        change {
            try {
                val parsed = parse(lines)
                lines.forEachIndexed { n, line ->
                    settle(drafts[n], store.api.addShoppingItem(id, parsed?.getOrNull(n), line))
                }
            } catch (e: Throwable) {
                items = items.filterNot { item -> drafts.any { it.id == item.id } }
                throw e
            }
        }
    }

    /** Null when Mealie cannot parse; the lines then go onto the list as plain text. */
    private suspend fun parse(lines: List<String>) = attempt {
        store.api.parseIngredients(lines).map {
            MealieJson.decodeFromJsonElement(ParsedIngredient.serializer(), it).ingredient
        }
    }
        .getOrNull()

    private fun settle(draft: ShoppingItem, answer: ShoppingChange) {
        val created = answer.createdItems.firstOrNull()
        if (created != null) {
            saved[draft.id] = created
            keys[created.id] = draft.id
            items = items.map {
                if (it.id == draft.id) created.copy(checked = it.checked) else it
            }
        } else {
            val updated = answer.updatedItems.associateBy { it.id }
            merged += draft.id
            answer.updatedItems.firstOrNull()?.let { saved[draft.id] = it }
            items =
                items
                    .filterNot { it.id == draft.id }
                    .map { updated[it.id]?.copy(checked = it.checked) ?: it }
        }
    }

    suspend fun loadLabels() {
        attempt { store.api.labels() }.onSuccess { labels = it }.onFailure(store::fail)
    }

    fun saveLabel(label: MLabel) {
        items = items.map {
            if (label.id.isNotEmpty() && it.label?.id == label.id) it.copy(label = label) else it
        }
        labels = labels?.let { all ->
            (all.filterNot { it.id == label.id } + label).sortedBy { it.name.lowercase() }
        }
        change {
            try {
                store.api.saveLabel(label)
            } finally {
                loadLabels()
            }
        }
    }

    fun deleteLabel(label: MLabel) {
        items = items.map {
            if (it.label?.id == label.id) it.copy(label = null, labelId = null) else it
        }
        labels = labels?.filterNot { it.id == label.id }
        change {
            try {
                store.api.deleteLabel(label.id)
            } finally {
                loadLabels()
            }
        }
    }

    fun createList(name: String) {
        viewModelScope.launch {
            attempt { store.api.createShoppingList(name) }
                .onSuccess { select(it.id) }
                .onFailure(store::fail)
        }
    }

    fun deleteList(id: String) {
        viewModelScope.launch {
            attempt { store.api.deleteShoppingList(id) }
                .onSuccess {
                    current = null
                    session.lastShoppingList = null
                    items = emptyList()
                    load()
                }
                .onFailure(store::fail)
        }
    }
}
