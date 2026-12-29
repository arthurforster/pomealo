package app.mealie.client.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.Durations
import app.mealie.client.data.Ingredient
import app.mealie.client.data.MealieApi
import app.mealie.client.data.MealieJson
import app.mealie.client.data.PickedFile
import app.mealie.client.data.Quantities
import app.mealie.client.data.Recipe
import app.mealie.client.data.Store
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.readable
import app.mealie.client.data.rememberPhotoPicker
import app.mealie.client.data.rememberPickFile
import app.mealie.client.data.str
import app.mealie.client.data.strOrNull
import app.mealie.client.data.txt
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.DishImage
import app.mealie.client.ui.components.EdgeBlur
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SectionTitle
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.statusBarHeight
import app.mealie.client.ui.components.text
import app.mealie.client.ui.components.travelled
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.route
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.LocalGlass
import app.mealie.client.ui.theme.StatusBar
import app.mealie.client.ui.theme.divider
import coil3.compose.AsyncImage
import dev.chrisbanes.haze.hazeSource
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Eine Zeile im Editor. [raw] bleibt erhalten, damit Felder, die die App nicht zeigt, nie verloren
 * gehen.
 */
class EditLine(
    raw: JsonObject?,
    start: String,
    head: String = "",
    title: String = "",
    val ref: String = UUID.randomUUID().toString(),
) {
    val key = UUID.randomUUID().toString()
    var raw by mutableStateOf(raw)
        private set

    var original by mutableStateOf(start)
        private set

    var text by mutableStateOf(start)
    /** Kurztitel eines Schritts. */
    var head by mutableStateOf(head)
    var headed by mutableStateOf(head.isNotBlank())
    /** Überschrift des Abschnitts, der mit dieser Zeile beginnt. */
    var title by mutableStateOf(title)
    var titled by mutableStateOf(title.isNotBlank())
    // Nur bei Schritten: verknüpfte Zutaten und Notizen, Dauer und angehängte Bilder
    val links = mutableStateListOf<String>()
    val noteLinks = mutableStateListOf<String>()
    var seconds by mutableStateOf<Long?>(null)
    val images = mutableStateListOf<String>()
    val focus = androidx.compose.ui.focus.FocusRequester()

    /** Menge, Einheit und Lebensmittel stehen jetzt fest; der Text dient nur noch der Anzeige. */
    fun settle(o: JsonObject, line: String) {
        raw = o
        original = line
        text = line
    }

    fun state() =
        "$key|$text|$head|${title.takeIf { titled }}|${links.joinToString()}|${noteLinks.joinToString()}|$seconds|${images.joinToString()}|${System.identityHashCode(raw)}"
}

class EditNote(title: String, text: String, val ref: String) {
    var title by mutableStateOf(title)
    var text by mutableStateOf(text)
    val key = UUID.randomUUID().toString()
}

class EditExtra(key: String, value: String) {
    var key by mutableStateOf(key)
    var value by mutableStateOf(value)
    val id = UUID.randomUUID().toString()
}

/** Was mit dem Foto passieren soll, sobald gesichert wird. */
sealed interface PhotoWish {
    data class New(val uri: Uri) : PhotoWish

    data class FromLink(val url: String) : PhotoWish

    data object Remove : PhotoWish
}

/** Ein Nährwert: Name des Felds bei Mealie, Beschriftung und Einheit. */
class Nutrient(val key: String, @param:StringRes val label: Int, @param:StringRes val unit: Int)

val NutrientFields =
    listOf(
        Nutrient("calories", R.string.nutrient_calories, R.string.nutrient_kcal),
        Nutrient("carbohydrateContent", R.string.nutrient_carbohydrates, R.string.nutrient_gram),
        Nutrient("sugarContent", R.string.nutrient_sugar, R.string.nutrient_gram),
        Nutrient("proteinContent", R.string.nutrient_protein, R.string.nutrient_gram),
        Nutrient("fatContent", R.string.nutrient_fat, R.string.nutrient_gram),
        Nutrient("saturatedFatContent", R.string.nutrient_saturated_fat, R.string.nutrient_gram),
        Nutrient(
            "unsaturatedFatContent",
            R.string.nutrient_unsaturated_fat,
            R.string.nutrient_gram,
        ),
        Nutrient("transFatContent", R.string.nutrient_trans_fat, R.string.nutrient_gram),
        Nutrient("fiberContent", R.string.nutrient_fiber, R.string.nutrient_gram),
        Nutrient("cholesterolContent", R.string.nutrient_cholesterol, R.string.nutrient_milligram),
        Nutrient("sodiumContent", R.string.nutrient_sodium, R.string.nutrient_milligram),
    )

/**
 * Bilder am Ende eines Schritts, wie sie die Weboberfläche anhängt. Mitten im Text bleiben sie
 * stehen, wo sie sind.
 */
private val TrailingImages =
    Regex("""(?:\s*(?:<img[^>]*>|!\[[^\]]*]\([^)]+\)))+\s*$""", RegexOption.IGNORE_CASE)
internal val OneImage = Regex("""<img[^>]*>|!\[[^\]]*]\([^)]+\)""", RegexOption.IGNORE_CASE)

class EditVm(private val store: Store, private val slug: String) : ViewModel() {
    var recipe by mutableStateOf<Recipe?>(null)
        private set

    var error by mutableStateOf<Throwable?>(null)
        private set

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
    val nutrition = androidx.compose.runtime.mutableStateMapOf<String, String>()
    val settings = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    val assets = mutableStateListOf<JsonObject>()
    var owner by mutableStateOf("")
    var members by mutableStateOf<List<JsonObject>>(emptyList())
        private set

    /** Neue Zeile, die gleich den Cursor bekommen soll. */
    var fresh by mutableStateOf<String?>(null)

    fun addLine(l: MutableList<EditLine>, after: EditLine? = null) {
        val n = EditLine(null, "")
        val i = after?.let { l.indexOf(it) } ?: -1
        l.add(if (i < 0) l.size else i + 1, n)
        fresh = n.key
    }

    /** Eingefügte Listen verteilen sich auf eigene Zeilen. */
    fun typed(l: EditLine, v: String) {
        val parts =
            v.split('\n')
                .map { it.trim().removePrefix("- ").removePrefix("• ") }
                .filter { it.isNotEmpty() }
        if ('\n' !in v || parts.size < 2) {
            l.text = v.replace("\n", "")
            return
        }
        l.text = parts[0]
        val at = ingredients.indexOf(l) + 1
        ingredients.addAll(at, parts.drop(1).map { EditLine(null, "").apply { text = it } })
    }

    /**
     * Ganze Kochanleitungen verteilen sich auf eigene Schritte, sobald Leerzeilen dazwischen
     * stehen.
     */
    fun typedStep(l: EditLine, v: String) {
        val parts = v.split(Regex("""\n\s*\n""")).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size < 2 || v.length < l.text.length + 12) {
            l.text = v
            return
        }
        l.text = parts[0]
        steps.addAll(
            steps.indexOf(l) + 1,
            parts.drop(1).map { EditLine(null, "").apply { text = it } },
        )
    }

    val categories = mutableStateListOf<JsonObject>()
    val tags = mutableStateListOf<JsonObject>()
    val tools = mutableStateListOf<JsonObject>()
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

    var photo by mutableStateOf<PhotoWish?>(null)
    var saving by mutableStateOf(false)
        private set

    var attaching by mutableStateOf(false)
        private set

    private var before = ""

    init {
        load()
    }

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
        listOf(categories, tags, tools).forEach { l -> l.map { it.name }.sorted().joinTo(this) }
    }

    val dirty
        get() = recipe != null && state() != before

    fun load() {
        error = null
        viewModelScope.launch {
            runCatching {
                raw = store.api.recipeRaw(slug)
                withContext(Dispatchers.Default) { MealieJson.decodeFromJsonElement<Recipe>(raw) }
            }
                .onSuccess { r ->
                    name = r.name
                    description = r.description.orEmpty()
                    servings = Quantities.format(r.recipeServings, false)
                    yieldAmount = Quantities.format(r.recipeYieldQuantity, false)
                    yieldText = r.recipeYield.orEmpty()
                    prep = r.prepTime.orEmpty()
                    perform = r.performTime.orEmpty()
                    total = r.totalTime.orEmpty()
                    link = r.orgURL.orEmpty()
                    owner = r.userId
                    listOf(ingredients, steps, categories, tags, tools, notes, extras, assets)
                        .forEach { it.clear() }
                    nutrition.clear()
                    settings.clear()
                    raw.list("recipeIngredient").zip(r.recipeIngredient).forEach { (j, i) ->
                        ingredients +=
                            EditLine(
                                j,
                                i.line(),
                                title = i.title.orEmpty(),
                                ref = i.referenceId ?: UUID.randomUUID().toString(),
                            )
                    }
                    raw.list("recipeInstructions").zip(r.recipeInstructions).forEach { (j, s) ->
                        val end = TrailingImages.find(s.text)
                        steps +=
                            EditLine(
                                    j,
                                    if (end != null) s.text.removeRange(end.range) else s.text,
                                    s.summary.orEmpty(),
                                    s.title.orEmpty(),
                                )
                                .apply {
                                    links += s.ingredientReferences.mapNotNull { it.referenceId }
                                    noteLinks += s.noteReferences.mapNotNull { it.referenceId }
                                    seconds = s.durationSeconds
                                    if (end != null)
                                        images += OneImage.findAll(end.value).map { it.value }
                                }
                    }
                    r.notes.forEach {
                        notes +=
                            EditNote(
                                it.title,
                                it.text,
                                it.referenceId ?: UUID.randomUUID().toString(),
                            )
                    }
                    raw.obj("extras")?.forEach { (k, v) ->
                        extras += EditExtra(k, (v as? JsonPrimitive)?.contentOrNull ?: v.toString())
                    }
                    raw.obj("nutrition")?.let { n ->
                        NutrientFields.forEach { nutrition[it.key] = n.str(it.key) }
                    }
                    raw.obj("settings")?.forEach { (k, _) ->
                        settings[k] = raw.obj("settings")!!.flag(k)
                    }
                    assets += raw.list("assets")
                    categories += raw.list("recipeCategory")
                    tags += raw.list("tags")
                    tools += raw.list("tools")
                    if (ingredients.isEmpty()) ingredients += EditLine(null, "")
                    if (steps.isEmpty()) steps += EditLine(null, "")
                    recipe = r
                    before = state()
                }
                .onFailure { error = it }
        }
        fun quiet(work: suspend () -> Unit) {
            viewModelScope.launch { runCatching { work() } }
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

    fun create(kind: String, name: String) {
        viewModelScope.launch {
            runCatching { store.api.createOrganizer(kind, name) }
                .onSuccess { o ->
                    when (kind) {
                        "tags" -> {
                            tags += o
                            allTags = allTags + o
                        }
                        "tools" -> {
                            tools += o
                            allTools = allTools + o
                        }
                        else -> {
                            categories += o
                            allCategories = allCategories + o
                        }
                    }
                }
                .onFailure(store::fail)
        }
    }

    /** Legt ein Lebensmittel oder eine Einheit an und reicht sie gleich weiter. */
    fun createPart(kind: String, name: String, use: (JsonObject) -> Unit) {
        viewModelScope.launch {
            runCatching { store.api.call("POST", kind, json("name" to name)) as JsonObject }
                .onSuccess { o ->
                    if (kind == "foods") foods = foods.orEmpty() + o
                    else units = units.orEmpty() + o
                    use(o)
                }
                .onFailure(store::fail)
        }
    }

    /** Anhänge liegen sofort auf dem Server, sichtbar werden sie mit dem Sichern. */
    fun attach(file: PickedFile, done: (JsonObject) -> Unit = {}) {
        attaching = true
        viewModelScope.launch {
            runCatching {
                    val icon =
                        when {
                            file.mime.startsWith("image/") -> "mdi-file-image"
                            file.extension == "pdf" -> "mdi-file-pdf-box"
                            else -> "mdi-file"
                        }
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
            attaching = false
        }
    }

    fun attachImage(l: EditLine, file: PickedFile) =
        attach(file) { a ->
            l.images +=
                """<img src="${store.session.baseUrl}/api/media/recipes/${recipe?.id}/assets/${a.str("fileName")}" height="100%" width="100%" />"""
        }

    /** Verknüpft Zutaten, deren Name im Text des Schritts vorkommt. */
    fun autoLink(l: EditLine) {
        val words = l.text.lowercase()
        ingredients
            .filter { it.text.isNotBlank() && it.ref !in l.links }
            .forEach { i ->
                val food = i.raw?.obj("food")
                val names =
                    if (food != null && i.text == i.original)
                        listOf(food.name, food.str("pluralName"))
                    else
                        i.text.split(' ', ',').filter { w ->
                            w.length > 3 && w.first().isUpperCase()
                        }
                if (names.any { it.length > 2 && it.lowercase() in words }) l.links += i.ref
            }
    }

    fun mergeUp(l: EditLine) {
        val i = steps.indexOf(l)
        if (i < 1) return
        val up = steps[i - 1]
        up.text = (up.text.trim() + " " + l.text.trim()).trim()
        up.links += l.links.filterNot { it in up.links }
        up.noteLinks += l.noteLinks.filterNot { it in up.noteLinks }
        up.images += l.images
        steps.remove(l)
    }

    fun save(photoBytes: suspend (Uri) -> app.mealie.client.data.Upload, done: (Recipe) -> Unit) {
        if (saving) return
        saving = true
        viewModelScope.launch {
            runCatching {
                    val saved = store.api.updateRecipe(slug, body())
                    runCatching {
                        when (val p = photo) {
                            is PhotoWish.New -> store.api.setImage(saved.slug, photoBytes(p.uri))
                            is PhotoWish.FromLink ->
                                store.api.call(
                                    "POST",
                                    "recipes/${saved.slug}/image",
                                    json("url" to p.url),
                                )
                            PhotoWish.Remove ->
                                store.api.call("DELETE", "recipes/${saved.slug}/image")
                            null -> {}
                        }
                    }
                        .onFailure {
                            store.say(
                                if (photo is PhotoWish.FromLink) txt(R.string.edit_no_photo_at_link)
                                else txt(R.string.edit_photo_failed, it.readable())
                            )
                        }
                    store.recipe(saved.slug)
                }
                .onSuccess { r ->
                    if (r.slug != slug) store.forget(slug)
                    before = state()
                    store.touchRecipes()
                    done(r)
                }
                .onFailure(store::fail)
            saving = false
        }
    }

    private suspend fun body(): JsonObject {
        val lines = ingredients.filter { it.text.isNotBlank() }
        val changed = lines.filter { it.raw == null || it.text != it.original }
        val parsed =
            if (changed.isEmpty()) emptyList()
            else store.api.parseIngredients(changed.map { it.text.trim() })
        val byKey = changed.zip(parsed).associate { (l, p) -> l.key to p.obj("ingredient") }
        fun EditLine.section() = if (titled) title.trim() else ""
        val ing = lines.map { l ->
            (if (l.key in byKey) merge(l, byKey[l.key]) else l.raw!!).with(
                "title" to l.section(),
                "referenceId" to l.ref,
            )
        }
        val refs = lines.mapTo(HashSet()) { it.ref }
        val kept = notes.filter { it.title.isNotBlank() || it.text.isNotBlank() }
        val noteRefs = kept.mapTo(HashSet()) { it.ref }
        val ins =
            steps
                .filter { it.text.isNotBlank() || it.head.isNotBlank() || it.images.isNotEmpty() }
                .map { s ->
                    (s.raw ?: json("id" to UUID.randomUUID().toString())).with(
                        "text" to
                            (listOf(s.text.trim()) + s.images)
                                .filter { it.isNotEmpty() }
                                .joinToString("\n\n"),
                        "summary" to s.head.trim(),
                        "title" to s.section(),
                        "durationSeconds" to s.seconds,
                        "ingredientReferences" to
                            s.links.filter { it in refs }.map { json("referenceId" to it) },
                        "noteReferences" to
                            s.noteLinks.filter { it in noteRefs }.map { json("referenceId" to it) },
                    )
                }
        fun num(s: String) = Quantities.parse(s) ?: 0.0
        val patch =
            json(
                    "name" to name.trim(),
                    "description" to description.trim(),
                    "recipeServings" to num(servings),
                    "recipeYieldQuantity" to num(yieldAmount),
                    "recipeYield" to yieldText.trim(),
                    "orgURL" to link.trim().ifEmpty { null },
                    "recipeIngredient" to ing,
                    "recipeInstructions" to ins,
                    "recipeCategory" to categories.toList(),
                    "tags" to tags.toList(),
                    "tools" to tools.toList(),
                    "notes" to
                        kept.map {
                            json(
                                "title" to it.title.trim(),
                                "text" to it.text.trim(),
                                "referenceId" to it.ref,
                            )
                        },
                    "assets" to assets.toList(),
                    "nutrition" to
                        (raw.obj("nutrition") ?: json()).with(
                            *nutrition
                                .map { (k, v) -> k to v.trim().ifEmpty { null } }
                                .toTypedArray()
                        ),
                    "settings" to
                        (raw.obj("settings") ?: json()).with(*settings.toList().toTypedArray()),
                    "extras" to
                        extras
                            .filter { it.key.isNotBlank() }
                            .associate { it.key.trim() to it.value },
                )
                .toMutableMap()
        if (owner != recipe?.userId) {
            patch["userId"] = JsonPrimitive(owner)
            patch["householdId"] = JsonNull
        }
        fun time(field: String, value: String, old: String?) {
            if (value.trim() == old.orEmpty().trim()) return
            patch[field] = if (value.isBlank()) JsonNull else JsonPrimitive(value.trim())
            if ("${field}Seconds" in raw)
                patch["${field}Seconds"] =
                    Durations.parse(value)?.let { JsonPrimitive(it) } ?: JsonNull
        }
        time("prepTime", prep, recipe?.prepTime)
        time("performTime", perform, recipe?.performTime)
        time("totalTime", total, recipe?.totalTime)
        return JsonObject(raw + patch)
    }

    /**
     * Nur Lebensmittel und Einheiten, die Mealie schon kennt, werden verknüpft; sonst bleibt die
     * Zeile Text.
     */
    private fun merge(l: EditLine, p: JsonObject?): JsonObject {
        fun known(k: String) = p?.obj(k)?.takeIf { it.id.isNotEmpty() }
        val food = known("food")
        val unitNamed = p?.obj("unit")?.strOrNull("name") != null
        val unit = known("unit")
        val linked = food != null && (unit != null || !unitNamed)
        return json(
            "originalText" to l.text.trim(),
            "quantity" to if (linked) p?.get("quantity") else 0,
            "unit" to unit.takeIf { linked },
            "food" to food.takeIf { linked },
            "note" to if (linked) p?.str("note") else l.text.trim(),
            "substitutions" to
                l.raw
                    ?.get("substitutions")
                    .takeIf { linked && l.raw?.obj("food")?.id == food.id }
                    .let { it ?: emptyList<Any>() },
        )
    }

    /** Die Zeile mit festen Feldern, wie sie der Zutaten-Tray liefert. */
    fun settle(
        l: EditLine,
        amount: String,
        unit: JsonObject?,
        food: JsonObject?,
        sub: JsonObject?,
        note: String,
        others: List<JsonObject>,
    ) {
        val o =
            (l.raw ?: json()).with(
                "quantity" to (Quantities.parse(amount) ?: 0.0),
                "unit" to unit,
                "food" to food,
                "referencedRecipe" to sub,
                "note" to note.trim(),
                "substitutions" to others,
                "display" to "",
                "referenceId" to l.ref,
            )
        l.settle(o, MealieJson.decodeFromJsonElement<Ingredient>(o).line())
    }
}

private fun Ingredient.line(): String {
    if (food == null && referencedRecipe == null)
        return listOf(amount(1.0), note.orEmpty().ifBlank { display })
            .filter { it.isNotBlank() }
            .joinToString(" ")
    return listOf(amount(1.0), label).filter { it.isNotBlank() }.joinToString(" ") +
        note.orEmpty().let { if (it.isBlank()) "" else ", $it" }
}

@Composable
fun EditScreen(route: Route.Edit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val vm = viewModel(key = "edit-${route.slug}") { EditVm(app.store, route.slug) }
    val user by app.store.user.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val pick = rememberPhotoPicker { vm.photo = PhotoWish.New(it) }
    val file = rememberPickFile { vm.attach(it) }
    // Der Schritt, der gerade auf sein Bild wartet
    var target by remember { mutableStateOf<EditLine?>(null) }
    val stepPhoto = rememberPhotoPicker { u ->
        target?.let { vm.attachImage(it, PickedFile(ctx.applicationContext, u)) }
    }
    var showNutrition by
        androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showSettings by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    fun leave() {
        if (vm.dirty) tray.open { Discard { nav.back() } } else nav.back()
    }
    BackHandler(vm.dirty && !tray.isOpen) { leave() }

    val reorder =
        rememberReorderableLazyListState(list) { from, to ->
            fun move(l: MutableList<EditLine>): Boolean {
                val a = l.indexOfFirst { it.key == from.key }
                val b = l.indexOfFirst { it.key == to.key }
                if (a < 0 || b < 0) return false
                l.add(b, l.removeAt(a))
                return true
            }
            if (move(vm.ingredients) || move(vm.steps))
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }

    val state = dev.chrisbanes.haze.rememberHazeState()
    Box(Modifier.fillMaxSize().background(c.background)) {
        Box(Modifier.fillMaxSize().hazeSource(state).background(c.background)) {
            val r = vm.recipe
            if (r == null) {
                vm.error?.let {
                    Empty(
                        Ic.CloudOff,
                        stringResource(R.string.edit_not_loaded),
                        it.readable().text(),
                        Modifier.statusBarsPadding().padding(top = 60.dp),
                        stringResource(R.string.action_retry),
                    ) {
                        vm.load()
                    }
                }
            } else
                LazyColumn(
                    Modifier.fillMaxSize().imePadding(),
                    list,
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = statusBarHeight + 70.dp,
                        bottom = 130.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item("photo") {
                        val a = remember { Anchor() }
                        Box(
                            Modifier.anchor(a)
                                .fillMaxWidth()
                                .aspectRatio(1.7f)
                                .pressable(
                                    scale = 0.98f,
                                    label = stringResource(R.string.edit_change_photo),
                                ) {
                                    tray.open(a.rect) { PhotoTray(vm, pick) }
                                }
                                .clip(CardShape)
                                .background(c.surfaceContainerHigh)
                        ) {
                            when (val p = vm.photo) {
                                is PhotoWish.New ->
                                    AsyncImage(
                                        p.uri,
                                        null,
                                        Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                is PhotoWish.FromLink ->
                                    AsyncImage(
                                        p.url,
                                        null,
                                        Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                PhotoWish.Remove ->
                                    DishImage(
                                        r.id,
                                        null,
                                        Modifier.fillMaxSize(),
                                        MealieApi.ImageSize.Full,
                                        r.name,
                                    )
                                null ->
                                    DishImage(
                                        r.id,
                                        r.image,
                                        Modifier.fillMaxSize(),
                                        MealieApi.ImageSize.Full,
                                        r.name,
                                    )
                            }
                            Row(
                                Modifier.align(Alignment.BottomEnd)
                                    .padding(12.dp)
                                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                Arrangement.spacedBy(8.dp),
                                Alignment.CenterVertically,
                            ) {
                                Icon(Ic.Camera, null, Modifier.size(16.dp), Color.White)
                                Text(
                                    stringResource(R.string.edit_change_photo),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                    item("name") {
                        Field(
                            vm.name,
                            { vm.name = it },
                            stringResource(R.string.edit_name),
                            style = MaterialTheme.typography.headlineSmall,
                            container = c.surfaceContainerLowest,
                            singleLine = false,
                            maxLines = 3,
                        )
                    }
                    item("desc") {
                        Field(
                            vm.description,
                            { vm.description = it },
                            stringResource(R.string.word_description),
                            container = c.surfaceContainerLowest,
                            singleLine = false,
                        )
                    }
                    item("nums") {
                        val number = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        Group {
                            Row(
                                Modifier.divider(true, 0.dp, 0.dp),
                                Arrangement.spacedBy(16.dp),
                                Alignment.Bottom,
                            ) {
                                TextRow(
                                    stringResource(R.string.edit_servings),
                                    vm.servings,
                                    { vm.servings = it },
                                    Modifier.weight(1f),
                                    "4",
                                    keyboard = number,
                                )
                                TextRow(
                                    stringResource(R.string.edit_total_time),
                                    vm.total,
                                    { vm.total = it },
                                    Modifier.weight(1f),
                                    stringResource(R.string.edit_total_time_hint),
                                )
                            }
                            Row(
                                Modifier.divider(true, 0.dp, 0.dp),
                                Arrangement.spacedBy(16.dp),
                                Alignment.Bottom,
                            ) {
                                TextRow(
                                    stringResource(R.string.edit_prep_time),
                                    vm.prep,
                                    { vm.prep = it },
                                    Modifier.weight(1f),
                                    stringResource(R.string.edit_prep_time_hint),
                                )
                                TextRow(
                                    stringResource(R.string.edit_cook_time),
                                    vm.perform,
                                    { vm.perform = it },
                                    Modifier.weight(1f),
                                    stringResource(R.string.edit_cook_time_hint),
                                )
                            }
                            Row(Modifier, Arrangement.spacedBy(16.dp), Alignment.Bottom) {
                                TextRow(
                                    stringResource(R.string.edit_yield_amount),
                                    vm.yieldAmount,
                                    { vm.yieldAmount = it },
                                    Modifier.weight(1f),
                                    "2",
                                    keyboard = number,
                                )
                                TextRow(
                                    stringResource(R.string.edit_yield_what),
                                    vm.yieldText,
                                    { vm.yieldText = it },
                                    Modifier.weight(1f),
                                    stringResource(R.string.edit_yield_what_hint),
                                )
                            }
                        }
                    }
                    item("org") {
                        FlowRow(
                            Modifier.padding(top = 4.dp),
                            Arrangement.spacedBy(8.dp),
                            Arrangement.spacedBy(8.dp),
                        ) {
                            val a = remember { Anchor() }
                            vm.categories.forEach { o ->
                                androidx.compose.runtime.key(o.id) {
                                    Chip(o.name, true, icon = Ic.X) {
                                        vm.categories.removeAll { it.id == o.id }
                                    }
                                }
                            }
                            vm.tags.forEach { o ->
                                androidx.compose.runtime.key(o.id) {
                                    Chip(o.name, false, icon = Ic.X) {
                                        vm.tags.removeAll { it.id == o.id }
                                    }
                                }
                            }
                            vm.tools.forEach { o ->
                                androidx.compose.runtime.key(o.id) {
                                    Chip(o.name, false, icon = Ic.CookingPot) {
                                        vm.tools.removeAll { it.id == o.id }
                                    }
                                }
                            }
                            Chip(
                                stringResource(R.string.edit_organize),
                                false,
                                Modifier.anchor(a),
                                Ic.Plus,
                            ) {
                                tray.open(a.rect) { OrganizerTray(vm) }
                            }
                        }
                    }
                    item("ti") {
                        SectionTitle(
                            stringResource(R.string.edit_ingredients),
                            Modifier.padding(top = 18.dp),
                        )
                    }
                    itemsIndexed(vm.ingredients, { _, l -> l.key }, { _, _ -> "l" }) { _, l ->
                        ReorderableItem(reorder, l.key) { dragging ->
                            Column {
                                SectionField(l)
                                LineRow(
                                    dragging,
                                    Modifier.draggableHandle(
                                        onDragStarted = {
                                            haptics.performHapticFeedback(
                                                HapticFeedbackType.LongPress
                                            )
                                        }
                                    ),
                                    { a -> tray.open(a) { IngredientTray(vm, l) } },
                                ) {
                                    Focus(vm, l)
                                    Field(
                                        l.text,
                                        { vm.typed(l, it) },
                                        stringResource(R.string.edit_ingredient_hint),
                                        Modifier.focusRequester(l.focus),
                                        keyboard =
                                            KeyboardOptions(
                                                KeyboardCapitalization.Sentences,
                                                imeAction = ImeAction.Next,
                                            ),
                                        actions =
                                            KeyboardActions(
                                                onNext = { vm.addLine(vm.ingredients, l) }
                                            ),
                                        container = c.surfaceContainerLowest,
                                        singleLine = false,
                                    )
                                }
                            }
                        }
                    }
                    item("ai") {
                        AddRow(stringResource(R.string.edit_add_ingredient)) {
                            vm.addLine(vm.ingredients)
                        }
                    }
                    item("ts") {
                        SectionTitle(
                            stringResource(R.string.edit_steps),
                            Modifier.padding(top = 18.dp),
                        )
                    }
                    itemsIndexed(vm.steps, { _, l -> l.key }, { _, _ -> "s" }) { i, l ->
                        ReorderableItem(reorder, l.key) { dragging ->
                            Column {
                                SectionField(l)
                                LineRow(
                                    dragging,
                                    Modifier.draggableHandle(
                                        onDragStarted = {
                                            haptics.performHapticFeedback(
                                                HapticFeedbackType.LongPress
                                            )
                                        }
                                    ),
                                    { a ->
                                        tray.open(a) {
                                            StepTray(vm, l) {
                                                target = l
                                                if (it) stepPhoto.camera() else stepPhoto.gallery()
                                            }
                                        }
                                    },
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (l.headed)
                                            Field(
                                                l.head,
                                                { l.head = it },
                                                stringResource(R.string.edit_step_title),
                                                container = c.surfaceContainerLowest,
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                        Focus(vm, l)
                                        Field(
                                            l.text,
                                            { vm.typedStep(l, it) },
                                            stringResource(R.string.edit_step, i + 1),
                                            Modifier.focusRequester(l.focus),
                                            keyboard =
                                                KeyboardOptions(KeyboardCapitalization.Sentences),
                                            container = c.surfaceContainerLowest,
                                            singleLine = false,
                                            minLines = 2,
                                            maxLines = 14,
                                        )
                                        StepExtras(vm, l)
                                    }
                                }
                            }
                        }
                    }
                    item("as") {
                        AddRow(stringResource(R.string.edit_add_step)) { vm.addLine(vm.steps) }
                    }

                    item("tn") {
                        SectionTitle(
                            stringResource(R.string.edit_notes),
                            Modifier.padding(top = 18.dp),
                        )
                    }
                    items(vm.notes, key = { it.key }) { n ->
                        Row(
                            Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade())
                                .fillMaxWidth()
                                .background(c.surfaceContainerLowest, CardShape)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Field(
                                    n.title,
                                    { n.title = it },
                                    stringResource(R.string.word_title),
                                    container = Color.Transparent,
                                    style = MaterialTheme.typography.titleMedium,
                                    keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
                                )
                                Field(
                                    n.text,
                                    { n.text = it },
                                    stringResource(R.string.edit_note_hint),
                                    Modifier.padding(bottom = 4.dp),
                                    container = Color.Transparent,
                                    singleLine = false,
                                    maxLines = 14,
                                    keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
                                )
                            }
                            Box(
                                pressIcon { vm.notes.remove(n) }.size(44.dp, 52.dp),
                                Alignment.Center,
                            ) {
                                Icon(
                                    Ic.X,
                                    stringResource(R.string.edit_note_remove),
                                    Modifier.size(18.dp),
                                    c.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    item("an") {
                        AddRow(stringResource(R.string.edit_add_note)) {
                            vm.notes += EditNote("", "", UUID.randomUUID().toString())
                        }
                    }

                    item("tf") {
                        SectionTitle(
                            stringResource(R.string.edit_assets),
                            Modifier.padding(top = 18.dp),
                        )
                    }
                    if (vm.assets.isNotEmpty())
                        item("files") {
                            Group {
                                vm.assets.forEachIndexed { i, f ->
                                    val a = remember(f) { Anchor() }
                                    MenuRow(
                                        if (f.str("icon") == "mdi-file-image") Ic.Image
                                        else Ic.FileText,
                                        f.name,
                                        modifier = Modifier.anchor(a),
                                        divider = i < vm.assets.lastIndex,
                                        trailing = {
                                            Icon(
                                                Ic.X,
                                                stringResource(R.string.action_remove),
                                                pressIcon { vm.assets.remove(f) }.size(18.dp),
                                                c.onSurfaceVariant,
                                            )
                                        },
                                    ) {
                                        openAsset(app, ctx, r.id, f.str("fileName"))
                                    }
                                }
                            }
                        }
                    item("af") {
                        PillButton(
                            if (vm.attaching) stringResource(R.string.edit_uploading)
                            else stringResource(R.string.edit_add_file),
                            Modifier.fillMaxWidth(),
                            Ic.Plus,
                            loading = vm.attaching,
                            container = c.surfaceContainerHigh,
                            content = c.onSurface,
                            height = 50.dp,
                        ) {
                            file(arrayOf("*/*"))
                        }
                    }

                    item("more") {
                        Column(Modifier.padding(top = 18.dp), Arrangement.spacedBy(10.dp)) {
                            SectionTitle(stringResource(R.string.edit_more_details))
                            Group {
                                TextRow(
                                    stringResource(R.string.edit_link),
                                    vm.link,
                                    { vm.link = it },
                                    hint = "https://…",
                                    divider = true,
                                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                )
                                FoldRow(
                                    stringResource(R.string.edit_nutrition),
                                    vm.nutrition.values
                                        .count { it.isNotBlank() }
                                        .let {
                                            if (it == 0) null
                                            else
                                                pluralStringResource(
                                                    R.plurals.edit_nutrition_count,
                                                    it,
                                                    it,
                                                )
                                        },
                                    showNutrition,
                                    true,
                                ) {
                                    showNutrition = !showNutrition
                                }
                                Fold(showNutrition) {
                                    NutrientFields.forEachIndexed { i, f ->
                                        TextRow(
                                            stringResource(
                                                R.string.nutrient_field,
                                                stringResource(f.label),
                                                stringResource(f.unit),
                                            ),
                                            vm.nutrition[f.key].orEmpty(),
                                            { vm.nutrition[f.key] = it },
                                            divider = true,
                                            hint = if (i == 0) "350" else "",
                                            keyboard =
                                                KeyboardOptions(
                                                    keyboardType = KeyboardType.Decimal,
                                                    imeAction = ImeAction.Next,
                                                ),
                                        )
                                    }
                                    Hint(
                                        stringResource(R.string.edit_nutrition_hint),
                                        Modifier.padding(vertical = 10.dp),
                                    )
                                }
                                FoldRow(
                                    stringResource(R.string.edit_settings),
                                    null,
                                    showSettings,
                                    vm.members.size > 1 || user?.advanced == true,
                                ) {
                                    showSettings = !showSettings
                                }
                                Fold(showSettings) {
                                    val mine = user?.id == r.userId
                                    RecipeSwitches(vm.settings, mine) { k, on ->
                                        vm.settings[k] = on
                                    }
                                }
                                if (
                                    vm.members.size > 1 &&
                                        (user?.admin == true || user?.id == r.userId)
                                ) {
                                    val a = remember { Anchor() }
                                    MenuRow(
                                        null,
                                        stringResource(R.string.edit_owner),
                                        value =
                                            vm.members
                                                .firstOrNull { it.id == vm.owner }
                                                ?.str("fullName"),
                                        modifier = Modifier.anchor(a),
                                        chevron = true,
                                        divider = user?.advanced == true,
                                    ) {
                                        tray.open(a.rect) {
                                            Choose(
                                                stringResource(R.string.edit_owner_title),
                                                vm.members,
                                                { it.id == vm.owner },
                                                {
                                                    it.str("fullName").ifBlank {
                                                        it.str("username")
                                                    }
                                                },
                                            ) {
                                                if (it != null) vm.owner = it.id
                                                tray.close()
                                            }
                                        }
                                    }
                                }
                                if (user?.advanced == true || vm.extras.isNotEmpty()) {
                                    vm.extras.forEach { e ->
                                        androidx.compose.runtime.key(e.id) {
                                            Row(
                                                Modifier.divider(true, 0.dp, 0.dp),
                                                Arrangement.spacedBy(12.dp),
                                                Alignment.CenterVertically,
                                            ) {
                                                TextRow(
                                                    stringResource(R.string.edit_extra_key),
                                                    e.key,
                                                    { e.key = it },
                                                    Modifier.weight(1f),
                                                )
                                                TextRow(
                                                    stringResource(R.string.edit_extra_value),
                                                    e.value,
                                                    { e.value = it },
                                                    Modifier.weight(1.4f),
                                                )
                                                Icon(
                                                    Ic.X,
                                                    stringResource(R.string.edit_extra_remove),
                                                    pressIcon { vm.extras.remove(e) }.size(18.dp),
                                                    c.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                    MenuRow(
                                        Ic.Plus,
                                        stringResource(R.string.edit_extra_add),
                                        c.primary,
                                    ) {
                                        vm.extras += EditExtra("", "")
                                    }
                                }
                            }
                        }
                    }
                }
        }
        val slack = with(LocalDensity.current) { 14.dp.toPx() }
        val over by remember(list, slack) { derivedStateOf { list.travelled() > slack } }
        val night = animateFloatAsState(if (over) 1f else 0f, Springs.calm(), label = "night")
        StatusBar(LocalDark.current || over)
        EdgeBlur(state, Modifier.graphicsLayer { alpha = night.value })
        CompositionLocalProvider(LocalGlass provides state) {
            Row(
                Modifier.fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                Arrangement.SpaceBetween,
                Alignment.CenterVertically,
            ) {
                RoundButton(Ic.X, stringResource(R.string.edit_close)) { leave() }
                PillButton(
                    stringResource(R.string.action_save),
                    height = 44.dp,
                    enabled = vm.name.isNotBlank() && vm.dirty && !vm.attaching,
                    loading = vm.saving,
                ) {
                    vm.save({ u -> withContext(Dispatchers.IO) { photoUpload(ctx, u) } }) { saved ->
                        nav.back()
                        val top = nav.top
                        if (top !is Route.Dish) nav.go(saved.route("new"))
                        else if (top.slug != saved.slug) nav.replace(saved.route("new"))
                    }
                }
            }
        }
    }
}

@Composable
private fun Focus(vm: EditVm, l: EditLine) =
    LaunchedEffect(vm.fresh) {
        if (vm.fresh == l.key) {
            androidx.compose.runtime.withFrameNanos {}
            runCatching { l.focus.requestFocus() }
            vm.fresh = null
        }
    }

@Composable
private fun LineRow(
    dragging: Boolean,
    handle: Modifier,
    onMenu: (androidx.compose.ui.geometry.Rect) -> Unit,
    content: @Composable () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val lift by animateFloatAsState(if (dragging) 1f else 0f, Springs.bouncy(), label = "lift")
    Row(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                val s = 1f + 0.03f * lift
                scaleX = s
                scaleY = s
            }
            .shadow((14 * lift.coerceIn(0f, 1f)).dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(c.surfaceContainerLowest),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(handle.padding(start = 6.dp).size(36.dp, 48.dp), Alignment.Center) {
            Icon(
                Ic.GripVertical,
                stringResource(R.string.edit_move),
                Modifier.size(20.dp),
                c.outline,
            )
        }
        Box(Modifier.weight(1f)) { content() }
        val a = remember { Anchor() }
        Box(
            Modifier.anchor(a).then(pressIcon { onMenu(a.rect) }).size(44.dp, 48.dp),
            Alignment.Center,
        ) {
            Icon(
                Ic.Ellipsis,
                stringResource(R.string.edit_line_more),
                Modifier.size(20.dp),
                c.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AddRow(text: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    PillButton(
        text,
        Modifier.fillMaxWidth(),
        Ic.Plus,
        container = c.surfaceContainerHigh,
        content = c.onSurface,
        height = 50.dp,
        onClick = onClick,
    )
}

@Composable
private fun Discard(onDiscard: () -> Unit) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.discard_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        PillButton(
            stringResource(R.string.discard_action),
            Modifier.fillMaxWidth(),
            container = c.error,
            content = c.onError,
        ) {
            tray.close()
            onDiscard()
        }
        PillButton(
            stringResource(R.string.edit_keep_editing),
            Modifier.fillMaxWidth(),
            container = c.surfaceContainerHigh,
            content = c.onSurface,
        ) {
            tray.close()
        }
    }
}
