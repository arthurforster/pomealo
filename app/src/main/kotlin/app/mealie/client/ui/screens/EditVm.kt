package app.mealie.client.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mealie.client.R
import app.mealie.client.data.Durations
import app.mealie.client.data.Ingredient
import app.mealie.client.data.MealieJson
import app.mealie.client.data.PickedFile
import app.mealie.client.data.Quantities
import app.mealie.client.data.Recipe
import app.mealie.client.data.Step
import app.mealie.client.data.Store
import app.mealie.client.data.Upload
import app.mealie.client.data.attempt
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.readable
import app.mealie.client.data.str
import app.mealie.client.data.strOrNull
import app.mealie.client.data.txt
import app.mealie.client.data.with
import app.mealie.client.ui.components.text
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * Images at the end of a step, the way the web interface appends them. Images in the middle of the
 * text stay where they are.
 */
private val TrailingImages =
    Regex("""(?:\s*(?:<img[^>]*>|!\[[^\]]*]\([^)]+\)))+\s*$""", RegexOption.IGNORE_CASE)

private val BlankLines = Regex("""\n\s*\n""")

class EditVm(private val store: Store, private val slug: String) : ViewModel() {
    var recipe by mutableStateOf<Recipe?>(null)
        private set

    var error by mutableStateOf<Throwable?>(null)
        private set

    /** The recipe as the server sent it. Saving only replaces what the app knows about. */
    private var raw = JsonObject(emptyMap())
    var name by mutableStateOf("")
    var description by mutableStateOf("")
    var servings by mutableStateOf("")
    var yieldAmount by mutableStateOf("")
    var yieldText by mutableStateOf("")
    var prep by mutableStateOf("")
    var perform by mutableStateOf("")
    var total by mutableStateOf("")
    var link by mutableStateOf("")
    val ingredients = mutableStateListOf<EditLine>()
    val steps = mutableStateListOf<EditLine>()
    val notes = mutableStateListOf<EditNote>()
    val extras = mutableStateListOf<EditExtra>()
    val nutrition = mutableStateMapOf<String, String>()
    val settings = mutableStateMapOf<String, Boolean>()
    val assets = mutableStateListOf<JsonObject>()
    val categories = mutableStateListOf<JsonObject>()
    val tags = mutableStateListOf<JsonObject>()
    val tools = mutableStateListOf<JsonObject>()
    var owner by mutableStateOf("")
    var photo by mutableStateOf<PhotoWish?>(null)

    // What there is to choose from
    var members by mutableStateOf<List<JsonObject>>(emptyList())
        private set

    var allCategories by mutableStateOf<List<JsonObject>>(emptyList())
        private set

    var allTags by mutableStateOf<List<JsonObject>>(emptyList())
        private set

    var allTools by mutableStateOf<List<JsonObject>>(emptyList())
        private set

    var foods by mutableStateOf<List<JsonObject>?>(null)
        private set

    var units by mutableStateOf<List<JsonObject>?>(null)
        private set

    /** Key of a new line that is about to receive the cursor. */
    var fresh by mutableStateOf<String?>(null)

    var saving by mutableStateOf(false)
        private set

    var attaching by mutableStateOf(false)
        private set

    /** [state] after loading or saving. */
    private var before = ""

    init {
        load()
    }

    val dirty
        get() = recipe != null && state() != before

    /** Everything that can be edited as one text, to notice changes. */
    private fun state() = buildString {
        listOf(
                name,
                description,
                servings,
                yieldAmount,
                yieldText,
                prep,
                perform,
                total,
                link,
                photo,
                owner,
            )
            .joinTo(this, "|")
        ingredients.joinTo(this, "\n") { it.state() }
        steps.joinTo(this, "\n") { it.state() }
        notes.joinTo(this, "\n") { it.ref + it.title + "|" + it.text }
        extras.joinTo(this, "\n") { it.key + "=" + it.value }
        nutrition.toSortedMap().entries.filter { it.value.isNotBlank() }.joinTo(this)
        settings.toSortedMap().entries.joinTo(this)
        assets.joinTo(this) { it.str("fileName") + it.name }
        listOf(categories, tags, tools).forEach { chosen ->
            chosen.map { it.name }.sorted().joinTo(this)
        }
    }

    fun load() {
        error = null
        viewModelScope.launch {
            attempt {
                raw = store.api.recipeRaw(slug)
                withContext(Dispatchers.Default) {
                    MealieJson.decodeFromJsonElement<Recipe>(raw)
                }
            }
                .onSuccess { fill(it) }
                .onFailure { error = it }
        }
        loadChoices()
    }

    /** Without these the editor still works, there is just less to choose from. */
    private fun loadChoices() {
        fun quiet(work: suspend () -> Unit) {
            viewModelScope.launch { attempt { work() } }
        }
        quiet {
            allCategories = store.api.organizersRaw("categories").sortedBy { it.name.lowercase() }
        }
        quiet { allTags = store.api.organizersRaw("tags").sortedBy { it.name.lowercase() } }
        quiet { allTools = store.api.organizersRaw("tools").sortedBy { it.name.lowercase() } }
        quiet { foods = store.api.all("foods", "orderBy" to "name", "orderDirection" to "asc") }
        quiet { units = store.api.all("units", "orderBy" to "name", "orderDirection" to "asc") }
        quiet {
            members =
                store.api.all("groups/members", "orderBy" to "full_name", "orderDirection" to "asc")
        }
    }

    private fun fill(loaded: Recipe) {
        name = loaded.name
        description = loaded.description.orEmpty()
        servings = Quantities.format(loaded.recipeServings, false)
        yieldAmount = Quantities.format(loaded.recipeYieldQuantity, false)
        yieldText = loaded.recipeYield.orEmpty()
        prep = loaded.prepTime.orEmpty()
        perform = loaded.performTime.orEmpty()
        total = loaded.totalTime.orEmpty()
        link = loaded.orgURL.orEmpty()
        owner = loaded.userId
        listOf(ingredients, steps, categories, tags, tools, notes, extras, assets).forEach {
            it.clear()
        }
        nutrition.clear()
        settings.clear()
        raw.list("recipeIngredient").zip(loaded.recipeIngredient).forEach { (json, ingredient) ->
            ingredients +=
                EditLine(
                    json,
                    ingredient.line(),
                    title = ingredient.title.orEmpty(),
                    ref = ingredient.referenceId ?: UUID.randomUUID().toString(),
                )
        }
        raw.list("recipeInstructions").zip(loaded.recipeInstructions).forEach { (json, step) ->
            steps += stepLine(json, step)
        }
        loaded.notes.forEach {
            notes += EditNote(it.title, it.text, it.referenceId ?: UUID.randomUUID().toString())
        }
        raw.obj("extras")?.forEach { (key, value) ->
            extras += EditExtra(key, (value as? JsonPrimitive)?.contentOrNull ?: value.toString())
        }
        raw.obj("nutrition")?.let { values ->
            NutrientFields.forEach { nutrition[it.key] = values.str(it.key) }
        }
        raw.obj("settings")?.let { flags -> flags.keys.forEach { settings[it] = flags.flag(it) } }
        assets += raw.list("assets")
        categories += raw.list("recipeCategory")
        tags += raw.list("tags")
        tools += raw.list("tools")
        if (ingredients.isEmpty()) ingredients += EditLine(null, "")
        if (steps.isEmpty()) steps += EditLine(null, "")
        recipe = loaded
        before = state()
    }

    private fun stepLine(json: JsonObject, step: Step): EditLine {
        val trailing = TrailingImages.find(step.text)
        val text = if (trailing != null) step.text.removeRange(trailing.range) else step.text
        return EditLine(json, text, step.summary.orEmpty(), step.title.orEmpty()).apply {
            links += step.ingredientReferences.mapNotNull { it.referenceId }
            noteLinks += step.noteReferences.mapNotNull { it.referenceId }
            seconds = step.durationSeconds
            if (trailing != null) images += OneImage.findAll(trailing.value).map { it.value }
        }
    }

    /** Adds an empty line below [after], or at the end. */
    fun addLine(lines: MutableList<EditLine>, after: EditLine? = null) {
        val added = EditLine(null, "")
        val above = after?.let { lines.indexOf(it) } ?: -1
        lines.add(if (above < 0) lines.size else above + 1, added)
        fresh = added.key
    }

    private fun typedLine(content: String) = EditLine(null, "").apply { text = content }

    /** Typing into an ingredient. A pasted list is spread over lines of its own. */
    fun typed(line: EditLine, value: String) {
        val parts =
            value
                .split('\n')
                .map { it.trim().removePrefix("- ").removePrefix("• ") }
                .filter { it.isNotEmpty() }
        if ('\n' !in value || parts.size < 2) {
            line.text = value.replace("\n", "")
            return
        }
        line.text = parts[0]
        ingredients.addAll(ingredients.indexOf(line) + 1, parts.drop(1).map(::typedLine))
    }

    /**
     * Typing into a step. Pasted instructions are spread over steps of their own where there are
     * blank lines between them.
     */
    fun typedStep(line: EditLine, value: String) {
        val parts = value.split(BlankLines).map { it.trim() }.filter { it.isNotEmpty() }
        // Only a paste adds that much at once; somebody typing a blank line wants to keep it.
        if (parts.size < 2 || value.length < line.text.length + 12) {
            line.text = value
            return
        }
        line.text = parts[0]
        steps.addAll(steps.indexOf(line) + 1, parts.drop(1).map(::typedLine))
    }

    /** Creates a category, tag or tool and assigns it. */
    fun create(kind: String, name: String) {
        viewModelScope.launch {
            attempt { store.api.createOrganizer(kind, name) }
                .onSuccess { created ->
                    when (kind) {
                        "tags" -> {
                            tags += created
                            allTags = allTags + created
                        }
                        "tools" -> {
                            tools += created
                            allTools = allTools + created
                        }
                        else -> {
                            categories += created
                            allCategories = allCategories + created
                        }
                    }
                }
                .onFailure(store::fail)
        }
    }

    /** Creates a food or a unit and passes it straight on to [use]. */
    fun createPart(kind: String, name: String, use: (JsonObject) -> Unit) {
        viewModelScope.launch {
            attempt { store.api.call("POST", kind, json("name" to name)) as JsonObject }
                .onSuccess { created ->
                    if (kind == "foods") foods = foods.orEmpty() + created
                    else units = units.orEmpty() + created
                    use(created)
                }
                .onFailure(store::fail)
        }
    }

    /** Attachments are on the server at once, but only show up in the recipe after saving. */
    fun attach(file: PickedFile, done: (JsonObject) -> Unit = {}) {
        // Names of the icons the web interface shows.
        val icon =
            when {
                file.mime.startsWith("image/") -> "mdi-file-image"
                file.extension == "pdf" -> "mdi-file-pdf-box"
                else -> "mdi-file"
            }
        viewModelScope.launchBusy({ attaching = it }) {
            attempt {
                    store.api.upload(
                        "POST",
                        "recipes/$slug/assets",
                        "file",
                        file.name,
                        file.body(),
                        "name" to file.base.ifBlank { file.name },
                        "icon" to icon,
                        "extension" to file.extension,
                    ) as JsonObject
                }
                .onSuccess {
                    assets += it
                    done(it)
                }
                .onFailure(store::fail)
        }
    }

    /** Appends an image to a step, in the same form as the web interface. */
    fun attachImage(line: EditLine, file: PickedFile) =
        attach(file) { asset ->
            val folder = "${store.session.baseUrl}/api/media/recipes/${recipe?.id}/assets"
            line.images +=
                """<img src="$folder/${asset.str("fileName")}" height="100%" width="100%" />"""
        }

    /** Links the ingredients whose name appears in the text of the step. */
    fun autoLink(step: EditLine) {
        val stepText = step.text.lowercase()
        ingredients
            .filter { it.text.isNotBlank() && it.ref !in step.links }
            .forEach { ingredient ->
                val mentioned =
                    namesOf(ingredient).any { it.length > 2 && it.lowercase() in stepText }
                if (mentioned) step.links += ingredient.ref
            }
    }

    /** Names of the food; for free text, the longer capitalised words have to do. */
    private fun namesOf(ingredient: EditLine): List<String> {
        val food = ingredient.raw?.obj("food")
        if (food != null && ingredient.text == ingredient.original)
            return listOf(food.name, food.str("pluralName"))
        return ingredient.text.split(' ', ',').filter { it.length > 3 && it.first().isUpperCase() }
    }

    /** Joins a step with the one above it. */
    fun mergeUp(step: EditLine) {
        val index = steps.indexOf(step)
        if (index < 1) return
        val above = steps[index - 1]
        above.text = (above.text.trim() + " " + step.text.trim()).trim()
        above.links += step.links.filterNot { it in above.links }
        above.noteLinks += step.noteLinks.filterNot { it in above.noteLinks }
        above.images += step.images
        steps.remove(step)
    }

    fun save(photoBytes: suspend (Uri) -> Upload, done: (Recipe) -> Unit) {
        if (saving) return
        viewModelScope.launchBusy({ saving = it }) {
            attempt {
                    val saved = store.api.updateRecipe(slug, body())
                    // The text is saved by now. If the photo fails, say so and carry on.
                    attempt { savePhoto(saved.slug, photoBytes) }
                        .onFailure {
                            store.say(
                                if (photo is PhotoWish.FromLink) txt(R.string.edit_no_photo_at_link)
                                else txt(R.string.edit_photo_failed, it.readable())
                            )
                        }
                    store.recipe(saved.slug)
                }
                .onSuccess { saved ->
                    // A new name also changes the slug.
                    if (saved.slug != slug) store.forget(slug)
                    before = state()
                    store.touchRecipes()
                    done(saved)
                }
                .onFailure(store::fail)
        }
    }

    private suspend fun savePhoto(slug: String, photoBytes: suspend (Uri) -> Upload) {
        val path = "recipes/$slug/image"
        when (val wish = photo) {
            is PhotoWish.New -> store.api.setImage(slug, photoBytes(wish.uri))
            is PhotoWish.FromLink -> store.api.call("POST", path, json("url" to wish.url))
            PhotoWish.Remove -> store.api.call("DELETE", path)
            null -> {}
        }
    }

    /** The recipe as it is sent to the server: [raw] with everything the editor covers. */
    private suspend fun body(): JsonObject {
        val lines = ingredients.filter { it.text.isNotBlank() }
        val ingredientsJson = ingredientsJson(lines)
        val keptNotes = notes.filter { it.title.isNotBlank() || it.text.isNotBlank() }
        fun number(text: String) = Quantities.parse(text) ?: 0.0
        val changes =
            json(
                "name" to name.trim(),
                "description" to description.trim(),
                "recipeServings" to number(servings),
                "recipeYieldQuantity" to number(yieldAmount),
                "recipeYield" to yieldText.trim(),
                "orgURL" to link.trim().ifEmpty { null },
                "recipeIngredient" to ingredientsJson,
                "recipeInstructions" to stepsJson(lines, keptNotes),
                "recipeCategory" to categories.toList(),
                "tags" to tags.toList(),
                "tools" to tools.toList(),
                "notes" to
                    keptNotes.map {
                        json(
                            "title" to it.title.trim(),
                            "text" to it.text.trim(),
                            "referenceId" to it.ref,
                        )
                    },
                "assets" to assets.toList(),
                "nutrition" to nutritionJson(),
                "settings" to
                    (raw.obj("settings") ?: json()).with(*settings.toList().toTypedArray()),
                "extras" to
                    extras.filter { it.key.isNotBlank() }.associate { it.key.trim() to it.value },
            )
        val times =
            time("prepTime", prep, recipe?.prepTime) +
                time("performTime", perform, recipe?.performTime) +
                time("totalTime", total, recipe?.totalTime)
        // The old household no longer applies once the owner changes.
        val ownership =
            if (owner == recipe?.userId) json() else json("userId" to owner, "householdId" to null)
        return JsonObject(raw + changes + ownership + times)
    }

    /** New and changed lines are taken apart by the server, all others stay as they were. */
    private suspend fun ingredientsJson(lines: List<EditLine>): List<JsonObject> {
        val changed = lines.filter { it.raw == null || it.text != it.original }
        val parsed =
            if (changed.isEmpty()) emptyList()
            else store.api.parseIngredients(changed.map { it.text.trim() })
        val parsedByKey =
            changed.zip(parsed).associate { (line, result) -> line.key to result.obj("ingredient") }
        return lines.map { line ->
            val ingredient =
                if (line.key in parsedByKey) merge(line, parsedByKey[line.key]) else line.raw!!
            ingredient.with("title" to line.section(), "referenceId" to line.ref)
        }
    }

    private fun stepsJson(lines: List<EditLine>, keptNotes: List<EditNote>): List<JsonObject> {
        val ingredientRefs = lines.mapTo(HashSet()) { it.ref }
        val noteRefs = keptNotes.mapTo(HashSet()) { it.ref }
        fun references(refs: List<String>, existing: Set<String>) =
            refs.filter { it in existing }.map { json("referenceId" to it) }
        return steps
            .filter { it.text.isNotBlank() || it.head.isNotBlank() || it.images.isNotEmpty() }
            .map { step ->
                val paragraphs = (listOf(step.text.trim()) + step.images).filter { it.isNotEmpty() }
                (step.raw ?: json("id" to UUID.randomUUID().toString())).with(
                    "text" to paragraphs.joinToString("\n\n"),
                    "summary" to step.head.trim(),
                    "title" to step.section(),
                    "durationSeconds" to step.seconds,
                    "ingredientReferences" to references(step.links, ingredientRefs),
                    "noteReferences" to references(step.noteLinks, noteRefs),
                )
            }
    }

    private fun EditLine.section() = if (titled) title.trim() else ""

    private fun nutritionJson(): JsonObject {
        val values = nutrition.map { (key, value) -> key to value.trim().ifEmpty { null } }
        return (raw.obj("nutrition") ?: json()).with(*values.toTypedArray())
    }

    /**
     * A time, if it was changed. Newer versions of Mealie keep the seconds next to the text; both
     * have to match.
     */
    private fun time(field: String, value: String, old: String?): Map<String, JsonElement> {
        if (value.trim() == old.orEmpty().trim()) return emptyMap()
        val text = field to value.trim().ifEmpty { null }
        if ("${field}Seconds" !in raw) return json(text)
        return json(text, "${field}Seconds" to Durations.parse(value))
    }

    /** Only links foods and units Mealie already knows; otherwise the line stays plain text. */
    private fun merge(line: EditLine, parsed: JsonObject?): JsonObject {
        fun known(key: String) = parsed?.obj(key)?.takeIf { it.id.isNotEmpty() }
        val food = known("food")
        val unit = known("unit")
        val unknownUnit = unit == null && parsed?.obj("unit")?.strOrNull("name") != null
        val linked = food != null && !unknownUnit
        val sameFood = linked && line.raw?.obj("food")?.id == food.id
        return json(
            "originalText" to line.text.trim(),
            "quantity" to if (linked) parsed?.get("quantity") else 0,
            "unit" to unit.takeIf { linked },
            "food" to food.takeIf { linked },
            "note" to if (linked) parsed?.str("note") else line.text.trim(),
            "substitutions" to
                (line.raw?.get("substitutions").takeIf { sameFood } ?: emptyList<Any>()),
        )
    }

    /** Fills the line with fixed fields, as the ingredient tray delivers them. */
    fun settle(
        line: EditLine,
        amount: String,
        unit: JsonObject?,
        food: JsonObject?,
        recipe: JsonObject?,
        note: String,
        substitutions: List<JsonObject>,
    ) {
        val ingredient =
            (line.raw ?: json()).with(
                "quantity" to (Quantities.parse(amount) ?: 0.0),
                "unit" to unit,
                "food" to food,
                "referencedRecipe" to recipe,
                "note" to note.trim(),
                "substitutions" to substitutions,
                "display" to "",
                "referenceId" to line.ref,
            )
        line.settle(ingredient, MealieJson.decodeFromJsonElement<Ingredient>(ingredient).line())
    }
}

/** An ingredient as one line of text, the way it is typed. */
private fun Ingredient.line(): String {
    val amount = amount(1.0)
    if (food == null && referencedRecipe == null)
        return listOf(amount, note.orEmpty().ifBlank { display })
            .filter { it.isNotBlank() }
            .joinToString(" ")
    val named = listOf(amount, label).filter { it.isNotBlank() }.joinToString(" ")
    return if (note.isNullOrBlank()) named else "$named, $note"
}
