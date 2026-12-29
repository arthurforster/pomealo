package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.Food
import app.mealie.client.data.ListRecipe
import app.mealie.client.data.MUnit
import app.mealie.client.data.MealieJson
import app.mealie.client.data.Quantities
import app.mealie.client.data.ShoppingItem
import app.mealie.client.data.ShoppingListSummary
import app.mealie.client.data.attempt
import app.mealie.client.data.id
import app.mealie.client.data.name
import app.mealie.client.data.plural
import app.mealie.client.data.shareText
import app.mealie.client.data.txt
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.route
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.NumberStyle
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

@Composable
internal fun NewListTray(vm: ShoppingVm) {
    val tray = LocalTray.current
    var name by remember { mutableStateOf("") }
    fun create() {
        if (name.isNotBlank()) {
            vm.createList(name.trim())
            tray.close()
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        Text(
            stringResource(R.string.shopping_new_list),
            style = MaterialTheme.typography.headlineMedium,
        )
        ListNameField(name, { name = it }) { create() }
        PillButton(
            stringResource(R.string.shopping_create),
            Modifier.fillMaxWidth(),
            enabled = name.isNotBlank(),
        ) {
            create()
        }
    }
}

@Composable
private fun ListNameField(name: String, onName: (String) -> Unit, onDone: () -> Unit) =
    Field(
        name,
        onName,
        stringResource(R.string.shopping_name_hint),
        actions = KeyboardActions(onDone = { onDone() }),
        keyboard = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
    )

private enum class ListPage {
    Main,
    Name,
    Recipes,
}

/** Everything one can do with a whole list. */
@Composable
internal fun ListTray(list: ShoppingListSummary, vm: ShoppingVm, done: List<ShoppingItem>) {
    val tray = LocalTray.current
    var page by remember { mutableStateOf(ListPage.Main) }
    var name by remember { mutableStateOf(list.name.orEmpty()) }
    fun rename() {
        if (name.isNotBlank()) {
            vm.rename(list.id, name.trim())
            tray.close()
        }
    }
    TrayPages(page, { it.ordinal }) { shown ->
        when (shown) {
            ListPage.Main -> ListMenu(list, vm, done) { page = it }
            ListPage.Name ->
                Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
                    BackTitle(stringResource(R.string.list_rename)) { page = ListPage.Main }
                    ListNameField(name, { name = it }) { rename() }
                    PillButton(
                        stringResource(R.string.action_save),
                        Modifier.fillMaxWidth(),
                        enabled = name.isNotBlank(),
                    ) {
                        rename()
                    }
                }
            ListPage.Recipes ->
                Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState())) {
                    BackTitle(stringResource(R.string.list_recipes)) { page = ListPage.Main }
                    if (vm.recipes.isEmpty()) Hint(stringResource(R.string.list_recipes_empty))
                    vm.recipes.forEach { ListRecipeRow(it, vm) }
                }
        }
    }
}

@Composable
private fun ListMenu(
    list: ShoppingListSummary,
    vm: ShoppingVm,
    done: List<ShoppingItem>,
    onPage: (ListPage) -> Unit,
) {
    val tray = LocalTray.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val open = vm.items.filterNot { it.checked }
    Column(Modifier.padding(24.dp)) {
        TrayTitle(list.name ?: stringResource(R.string.shopping_unnamed))
        if (done.isNotEmpty())
            MenuRow(Ic.ListChecks, stringResource(R.string.list_remove_done)) {
                vm.remove(done)
                tray.close()
            }
        if (open.isNotEmpty())
            MenuRow(Ic.SquareCheck, stringResource(R.string.list_check_all)) {
                vm.checkAll(true)
                tray.close()
            }
        if (done.isNotEmpty())
            MenuRow(Ic.RotateCw, stringResource(R.string.list_uncheck_all)) {
                vm.checkAll(false)
                tray.close()
            }
        if (vm.recipes.isNotEmpty())
            MenuRow(
                Ic.BookOpen,
                stringResource(R.string.list_recipes),
                value = Quantities.number(vm.recipes.size.toDouble(), 0),
                chevron = true,
            ) {
                onPage(ListPage.Recipes)
            }
        if (open.isNotEmpty())
            MenuRow(Ic.Share, stringResource(R.string.list_share)) {
                val title = list.name ?: context.getString(R.string.shopping_title)
                shareText(context, asText(title, open))
                tray.close()
            }
        MenuRow(Ic.Pencil, stringResource(R.string.list_rename), chevron = true) {
            onPage(ListPage.Name)
        }
        MenuRow(Ic.ListOrdered, stringResource(R.string.list_order), chevron = true) {
            tray.close()
            nav.go(Route.Panel(Route.Sub.Order, list.id))
        }
        MenuRow(Ic.Tags, stringResource(R.string.list_labels), chevron = true) {
            tray.open { LabelsTray(vm) }
        }
        MenuRow(
            Ic.Trash,
            stringResource(R.string.list_delete),
            MaterialTheme.colorScheme.error,
        ) {
            tray.confirm(
                null,
                txt(R.string.list_delete_title, list.name ?: txt(R.string.shopping_unnamed)),
                if (open.isEmpty()) null else plural(R.plurals.list_delete_left, open.size),
                txt(R.string.action_delete),
            ) {
                vm.deleteList(list.id)
            }
        }
    }
}

/** The list for sharing: its title, then one line with an empty box per item. */
private fun asText(title: String, items: List<ShoppingItem>): String {
    val lines = items.map { item ->
        "☐ " + listOf(item.detail, item.title).filter { it.isNotBlank() }.joinToString(" ")
    }
    return (listOf(title) + lines).joinToString("\n")
}

/** A recipe on the list, with how many times it is on there. */
@Composable
private fun ListRecipeRow(entry: ListRecipe, vm: ShoppingVm) {
    val tray = LocalTray.current
    val nav = LocalNav.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Text(
            entry.recipe?.name.orEmpty(),
            Modifier.weight(1f).pressable {
                entry.recipe?.let {
                    tray.close()
                    nav.go(it.route("list"))
                }
            },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
        )
        RoundButton(
            if (entry.recipeQuantity <= 1.0) Ic.Trash else Ic.Minus,
            stringResource(R.string.list_recipe_less),
            size = 36.dp,
        ) {
            vm.changeRecipe(entry, false)
        }
        MorphText(
            "${Quantities.format(entry.recipeQuantity, false)}×",
            style = NumberStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
        )
        RoundButton(Ic.Plus, stringResource(R.string.list_recipe_more), size = 36.dp) {
            vm.changeRecipe(entry, true)
        }
    }
}

private enum class ItemPage {
    Main,
    Unit,
    Food,
    Label,
}

/** What the tray for one item has collected so far. */
@Stable
private class ItemForm(private val item: ShoppingItem) {
    var amount by
        mutableStateOf(if (item.quantity == 0.0) "" else Quantities.format(item.quantity, false))
    var unit by mutableStateOf(item.unit)
    var food by mutableStateOf(item.food)
    var label by mutableStateOf(item.label)
    var note by mutableStateOf(item.note.orEmpty())

    /** Also remember the label for this food. */
    var always by mutableStateOf(false)

    fun pickFood(picked: Food?) {
        // The typed name need not stand there twice.
        if (picked != null && food == null && note.trim().equals(picked.name, true)) note = ""
        if (picked?.label != null) label = picked.label
        food = picked
    }

    fun result() =
        item.copy(
            quantity = Quantities.parse(amount) ?: if (amount.isBlank()) 0.0 else item.quantity,
            unit = unit,
            unitId = unit?.id,
            food = food,
            foodId = food?.id,
            label = label,
            labelId = label?.id,
            note = note.trim(),
            display = note.trim(),
        )
}

private fun rememberLabel(app: MealieApp, foodId: String, labelId: String?) {
    app.scope.launch {
        attempt {
                app.api.call(
                    "PUT",
                    "foods/$foodId",
                    app.api.one("foods/$foodId").with("labelId" to labelId),
                )
            }
            .onFailure(app.store::fail)
    }
}

/** One item with all its details. */
@Composable
internal fun ItemTray(item: ShoppingItem, vm: ShoppingVm) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var page by remember { mutableStateOf(ItemPage.Main) }
    val form = remember { ItemForm(item) }
    var units by remember { mutableStateOf<List<JsonObject>?>(null) }
    var foods by remember { mutableStateOf<List<JsonObject>?>(null) }
    LaunchedEffect(Unit) {
        vm.loadLabels()
        attempt { app.api.all("units") }
            .onSuccess { all -> units = all.sortedBy { it.name.lowercase() } }
            .onFailure(app.store::fail)
        attempt { app.api.all("foods") }
            .onSuccess { all -> foods = all.sortedBy { it.name.lowercase() } }
            .onFailure(app.store::fail)
    }
    fun save() {
        vm.edit(item, form.result())
        val foodId = form.food?.id
        if (form.always && foodId != null) rememberLabel(app, foodId, form.label?.id)
        tray.close()
    }
    TrayPages(page, { if (it == ItemPage.Main) 0 else 1 }) { shown ->
        when (shown) {
            ItemPage.Main ->
                ItemMain(item, form, { page = it }, { save() }) {
                    vm.remove(listOf(item))
                    tray.close()
                }
            ItemPage.Unit ->
                Choose(
                    stringResource(R.string.item_unit),
                    units,
                    { it.id == form.unit?.id },
                    { it.name },
                    none = stringResource(R.string.item_unit_clear),
                    matches = ::partMatches,
                    onBack = { page = ItemPage.Main },
                ) { picked ->
                    form.unit = picked?.let {
                        MealieJson.decodeFromJsonElement(MUnit.serializer(), it)
                    }
                    page = ItemPage.Main
                }
            ItemPage.Food ->
                Choose(
                    stringResource(R.string.item_food),
                    foods,
                    { it.id == form.food?.id },
                    { it.name },
                    none = stringResource(R.string.item_food_none),
                    matches = ::partMatches,
                    onBack = { page = ItemPage.Main },
                ) { picked ->
                    form.pickFood(
                        picked?.let { MealieJson.decodeFromJsonElement(Food.serializer(), it) }
                    )
                    page = ItemPage.Main
                }
            ItemPage.Label ->
                Choose(
                    stringResource(R.string.item_label),
                    vm.labels,
                    { it.id == form.label?.id },
                    { it.name },
                    none = stringResource(R.string.shopping_other),
                    onBack = { page = ItemPage.Main },
                ) {
                    form.label = it
                    page = ItemPage.Main
                }
        }
    }
}

@Composable
private fun ItemMain(
    item: ShoppingItem,
    form: ItemForm,
    onPage: (ItemPage) -> Unit,
    onSave: () -> Unit,
    onRemove: () -> Unit,
) =
    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(14.dp),
    ) {
        Text(
            item.title.replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.headlineMedium,
        )
        ItemFields(form, onPage)
        PillButton(
            stringResource(R.string.action_save),
            Modifier.fillMaxWidth(),
            enabled = form.food != null || form.note.isNotBlank(),
        ) {
            onSave()
        }
        MenuRow(
            Ic.Trash,
            stringResource(R.string.item_remove),
            MaterialTheme.colorScheme.error,
        ) {
            onRemove()
        }
    }

@Composable
private fun ItemFields(form: ItemForm, onPage: (ItemPage) -> Unit) {
    val user by LocalApp.current.store.user.collectAsStateWithLifecycle()
    val food = form.food
    val canRemember = food != null && user?.canOrganize == true
    Group {
        TextRow(
            stringResource(R.string.item_amount),
            form.amount,
            { form.amount = it },
            hint = Quantities.number(1.0, 0),
            divider = true,
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        MenuRow(
            null,
            stringResource(R.string.item_unit),
            value =
                form.unit?.name?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.item_unit_none),
            chevron = true,
            divider = true,
        ) {
            onPage(ItemPage.Unit)
        }
        MenuRow(
            null,
            stringResource(R.string.item_food),
            value = food?.name ?: stringResource(R.string.item_food_none),
            chevron = true,
            divider = true,
        ) {
            onPage(ItemPage.Food)
        }
        TextRow(
            if (food == null) stringResource(R.string.item_text)
            else stringResource(R.string.item_note),
            form.note,
            { form.note = it },
            singleLine = false,
            divider = true,
            keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
        MenuRow(
            null,
            stringResource(R.string.item_label),
            value = form.label?.name ?: stringResource(R.string.shopping_other),
            chevron = true,
            divider = canRemember,
        ) {
            onPage(ItemPage.Label)
        }
        if (canRemember)
            SwitchRow(
                stringResource(R.string.item_remember, food?.name.orEmpty()),
                form.always,
                sub = stringResource(R.string.item_remember_sub),
            ) {
                form.always = it
            }
    }
}
