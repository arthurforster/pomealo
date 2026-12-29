package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.Quantities
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.RecipeSummary
import app.mealie.client.data.attempt
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.number
import app.mealie.client.data.obj
import app.mealie.client.data.str
import app.mealie.client.data.supports
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject

private enum class IngredientPage {
    Main,
    Unit,
    Food,
    Recipe,
    Other,
}

/** An ingredient while its fields are being edited. */
private class IngredientDraft {
    var amount by mutableStateOf("")
    var unit by mutableStateOf<JsonObject?>(null)
    var food by mutableStateOf<JsonObject?>(null)

    /** A recipe used as an ingredient, instead of a food. */
    var recipe by mutableStateOf<JsonObject?>(null)
    var note by mutableStateOf("")
    val substitutes = mutableStateListOf<JsonObject>()

    /** False until the fields are filled. */
    var ready by mutableStateOf(false)
        private set

    /** Whether somebody has changed anything. */
    var touched by mutableStateOf(false)
        private set

    val complete
        get() = food != null || recipe != null || note.isNotBlank()

    fun edit(change: IngredientDraft.() -> Unit) {
        change()
        touched = true
    }

    fun fill(ingredient: JsonObject) {
        val parsedUnit = ingredient.obj("unit")
        val parsedFood = ingredient.obj("food")
        amount = Quantities.format(ingredient.number("quantity"), false)
        unit = parsedUnit?.takeIf { it.id.isNotEmpty() }
        food = parsedFood?.takeIf { it.id.isNotEmpty() }
        recipe = ingredient.obj("referencedRecipe")
        // What Mealie does not know is not lost but ends up in the note.
        val unknown = listOfNotNull(parsedUnit, parsedFood).filter { it.id.isEmpty() }
        note =
            (unknown.map { it.name } + ingredient.str("note"))
                .filter { it.isNotBlank() }
                .joinToString(" ")
        substitutes += ingredient.list("substitutions")
        ready = true
    }

    fun isSubstitute(food: JsonObject) = substitutes.any { it.str("substituteFoodId") == food.id }

    fun addSubstitute(food: JsonObject) {
        substitutes += json("substituteFoodId" to food.id, "substituteFood" to food, "note" to "")
    }

    fun removeSubstitute(food: JsonObject) {
        substitutes.removeAll { it.str("substituteFoodId") == food.id }
    }
}

/** Quantity, unit, food and everything else about one ingredient of the editor. */
@Composable
internal fun IngredientTray(vm: EditVm, line: EditLine) {
    val app = LocalApp.current
    val user by app.store.user.collectAsStateWithLifecycle()
    var page by remember { mutableStateOf(IngredientPage.Main) }
    val draft = remember { IngredientDraft() }

    // The server takes freshly typed lines apart so that the fields are already filled in.
    LaunchedEffect(Unit) {
        val known = line.raw?.takeIf { line.text == line.original }
        draft.fill(known ?: if (line.text.isBlank()) json() else app.parsed(line.text))
    }

    fun toMain() {
        page = IngredientPage.Main
    }
    /** Offers to create what is missing, for those who may. */
    fun creator(kind: String, use: (JsonObject) -> Unit): ((String) -> Unit)? =
        if (user?.canOrganize == true) { name -> vm.createPart(kind, name, use) } else null

    TrayPages(page, { if (it == IngredientPage.Main) 0 else 1 }) { current ->
        when (current) {
            IngredientPage.Main -> IngredientMain(vm, line, draft) { page = it }
            IngredientPage.Unit -> {
                fun use(unit: JsonObject?) {
                    draft.edit { this.unit = unit }
                    toMain()
                }
                Choose(
                    stringResource(R.string.ingredient_unit),
                    vm.units,
                    { it.id == draft.unit?.id },
                    { it.name },
                    { it.str("abbreviation").takeIf { short -> short.isNotBlank() } },
                    stringResource(R.string.ingredient_unit_clear),
                    matches = ::partMatches,
                    onBack = ::toMain,
                    create = creator("units", ::use),
                    onPick = ::use,
                )
            }
            IngredientPage.Food -> {
                fun use(food: JsonObject?) {
                    draft.edit {
                        this.food = food
                        if (food == null) substitutes.clear()
                    }
                    toMain()
                }
                Choose(
                    stringResource(R.string.ingredient_food),
                    vm.foods,
                    { it.id == draft.food?.id },
                    { it.name },
                    { it.obj("label")?.name },
                    stringResource(R.string.ingredient_food_none),
                    matches = ::partMatches,
                    onBack = ::toMain,
                    create = creator("foods", ::use),
                    onPick = ::use,
                )
            }
            IngredientPage.Other ->
                Choose(
                    stringResource(R.string.ingredient_alternative),
                    vm.foods,
                    draft::isSubstitute,
                    { it.name },
                    matches = ::partMatches,
                    onBack = ::toMain,
                    create =
                        creator("foods") { food ->
                            draft.edit { addSubstitute(food) }
                            toMain()
                        },
                ) { food ->
                    if (food != null)
                        draft.edit {
                            if (isSubstitute(food)) removeSubstitute(food) else addSubstitute(food)
                        }
                    toMain()
                }
            IngredientPage.Recipe ->
                PickRecipe(
                    stringResource(R.string.ingredient_recipe),
                    except = vm.recipe?.id,
                    none =
                        if (draft.recipe != null) stringResource(R.string.ingredient_recipe_none)
                        else null,
                    onBack = ::toMain,
                ) { picked ->
                    draft.edit {
                        recipe = picked?.let {
                            json("id" to it.id, "slug" to it.slug, "name" to it.name)
                        }
                        if (picked != null) unit = null
                    }
                    toMain()
                }
        }
    }
}

/** The line as separate fields. If the server cannot say, all of it becomes the note. */
private suspend fun MealieApp.parsed(text: String): JsonObject =
    attempt { api.parseIngredients(listOf(text.trim())).firstOrNull()?.obj("ingredient") }
        .getOrNull() ?: json("note" to text)

@Composable
private fun IngredientMain(
    vm: EditVm,
    line: EditLine,
    draft: IngredientDraft,
    onPage: (IngredientPage) -> Unit,
) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState())) {
        TrayTitle(stringResource(R.string.ingredient_title))
        Group {
            if (draft.ready) IngredientFields(draft, onPage)
            else
                Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                    Spinner(Modifier.size(24.dp), c.primary)
                }
        }
        Fold(draft.touched) {
            PillButton(
                stringResource(R.string.action_apply),
                Modifier.fillMaxWidth().padding(top = 14.dp),
                enabled = draft.complete,
            ) {
                vm.settle(
                    line,
                    draft.amount,
                    draft.unit,
                    draft.food,
                    draft.recipe,
                    draft.note,
                    draft.substitutes.toList(),
                )
                tray.close()
            }
        }
        val original = line.raw?.str("originalText").orEmpty()
        if (original.isNotBlank() && original != line.text)
            Hint(
                stringResource(R.string.ingredient_original, original),
                Modifier.padding(top = 10.dp),
            )
        Column(Modifier.padding(top = 8.dp)) {
            if (!line.titled)
                MenuRow(Ic.Type, stringResource(R.string.section_before)) {
                    line.titled = true
                    tray.close()
                }
            MenuRow(Ic.ListPlus, stringResource(R.string.ingredient_below)) {
                tray.close()
                vm.addLine(vm.ingredients, line)
            }
            MenuRow(Ic.Trash, stringResource(R.string.ingredient_remove), c.error) {
                vm.ingredients.remove(line)
                tray.drop()
            }
        }
    }
}

@Composable
private fun IngredientFields(draft: IngredientDraft, onPage: (IngredientPage) -> Unit) {
    val app = LocalApp.current
    val food = draft.food
    val recipe = draft.recipe
    TextRow(
        stringResource(R.string.ingredient_amount),
        draft.amount,
        { draft.edit { amount = it } },
        hint = "250",
        divider = true,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
    if (recipe == null) {
        MenuRow(
            null,
            stringResource(R.string.ingredient_unit),
            value = draft.unit?.name ?: stringResource(R.string.ingredient_unit_none),
            chevron = true,
            divider = true,
        ) {
            onPage(IngredientPage.Unit)
        }
        MenuRow(
            null,
            stringResource(R.string.ingredient_food),
            value = food?.name ?: stringResource(R.string.ingredient_food_none),
            chevron = true,
            divider = true,
        ) {
            onPage(IngredientPage.Food)
        }
    }
    if (food == null)
        MenuRow(
            null,
            stringResource(R.string.ingredient_recipe),
            sub = if (recipe == null) stringResource(R.string.ingredient_recipe_sub) else null,
            value = recipe?.name,
            chevron = true,
            divider = true,
        ) {
            onPage(IngredientPage.Recipe)
        }
    draft.substitutes.forEach { SubstituteRow(draft, it) }
    if (food != null && app.session.server supports Feature.Substitutions)
        MenuRow(
            Ic.Plus,
            stringResource(R.string.ingredient_alternative),
            MaterialTheme.colorScheme.primary,
            divider = true,
        ) {
            onPage(IngredientPage.Other)
        }
    TextRow(
        stringResource(R.string.word_note),
        draft.note,
        { draft.edit { note = it } },
        hint = stringResource(R.string.ingredient_note_hint),
        singleLine = false,
        keyboard = KeyboardOptions(KeyboardCapitalization.None),
    )
}

/** A food that can replace the ingredient, with a note of its own. */
@Composable
private fun SubstituteRow(draft: IngredientDraft, substitute: JsonObject) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextRow(
            stringResource(
                R.string.ingredient_or,
                substitute.obj("substituteFood")?.name
                    ?: stringResource(R.string.ingredient_or_other),
            ),
            substitute.str("note"),
            { note ->
                draft.edit {
                    substitutes[substitutes.indexOf(substitute)] = substitute.with("note" to note)
                }
            },
            Modifier.weight(1f),
            stringResource(R.string.ingredient_or_note),
            divider = true,
        )
        Icon(
            Ic.X,
            stringResource(R.string.ingredient_or_remove),
            pressIcon { draft.edit { substitutes.remove(substitute) } }.size(18.dp),
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Finds foods and units by plural, abbreviation and other names, too. */
internal fun partMatches(part: JsonObject, query: String): Boolean =
    part.name.contains(query, true) ||
        part.str("pluralName").contains(query, true) ||
        part.str("abbreviation").equals(query, true) ||
        part.list("aliases").any { it.name.contains(query, true) }

/** Searches for a recipe on the server. [none] offers picking nothing. */
@Composable
private fun PickRecipe(
    title: String,
    except: String?,
    none: String?,
    onBack: () -> Unit,
    onPick: (RecipeSummary?) -> Unit,
) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    var text by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<RecipeSummary>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(text) {
        if (text.isNotBlank()) delay(250)
        attempt { app.api.recipes(RecipeQuery(search = text), 1, 30).items }
            .onSuccess { items ->
                results = items.filter { it.id != except }
                failed = false
            }
            .onFailure { failed = true }
    }
    Column(Modifier.padding(24.dp)) {
        BackTitle(title, onBack)
        Field(
            text,
            { text = it },
            stringResource(R.string.pick_recipe_hint),
            Modifier.padding(bottom = 6.dp),
            Ic.Search,
        )
        val found = results
        when {
            failed ->
                Hint(
                    stringResource(R.string.pick_recipe_failed),
                    Modifier.padding(vertical = 14.dp),
                )
            found == null ->
                Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                    Spinner(Modifier.size(24.dp), c.primary)
                }
            else ->
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    if (none != null && text.isBlank())
                        MenuRow(null, none, c.onSurfaceVariant) { onPick(null) }
                    found.forEach { recipe ->
                        key(recipe.id) { MenuRow(null, recipe.name) { onPick(recipe) } }
                    }
                    if (found.isEmpty())
                        Hint(
                            stringResource(R.string.choose_nothing_found),
                            Modifier.padding(vertical = 14.dp),
                        )
                }
        }
    }
}
