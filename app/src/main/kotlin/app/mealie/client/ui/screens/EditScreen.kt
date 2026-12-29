package app.mealie.client.ui.screens

import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.StatusBar
import app.mealie.client.ui.components.travelled
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import dev.chrisbanes.haze.hazeSource
import androidx.compose.runtime.CompositionLocalProvider
import app.mealie.client.ui.theme.LocalGlass
import app.mealie.client.ui.components.statusBarHeight
import app.mealie.client.ui.components.EdgeBlur
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.mealie.client.ui.theme.CardShape
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.data.Durations
import app.mealie.client.data.Ingredient
import app.mealie.client.data.MealieApi
import app.mealie.client.data.MealieJson
import app.mealie.client.data.Quantities
import app.mealie.client.data.Recipe
import app.mealie.client.data.Store
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.DishImage
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SectionTitle
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.route
import app.mealie.client.ui.theme.Ic
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.util.UUID

/** Eine Zeile im Editor. [raw] bleibt erhalten, damit Felder, die die App nicht zeigt, nie verloren gehen. */
class EditLine(val raw: JsonObject?, start: String, head: String = "") {
    val key = UUID.randomUUID().toString()
    val original = start
    var text by mutableStateOf(start)
    val originalHead = head
    var head by mutableStateOf(head)
    val focus = androidx.compose.ui.focus.FocusRequester()
}

class EditVm(private val store: Store, private val slug: String) : ViewModel() {
    var recipe by mutableStateOf<Recipe?>(null); private set
    var error by mutableStateOf<Throwable?>(null); private set
    private var raw = JsonObject(emptyMap())
    var name by mutableStateOf(""); var description by mutableStateOf(""); var servings by mutableStateOf("")
    var prep by mutableStateOf(""); var perform by mutableStateOf(""); var total by mutableStateOf("")
    val ingredients = mutableStateListOf<EditLine>()
    val steps = mutableStateListOf<EditLine>()
    /** Neue Zeile, die gleich den Cursor bekommen soll. */
    var fresh by mutableStateOf<String?>(null)
    fun addLine(l: MutableList<EditLine>, after: EditLine? = null) {
        val n = EditLine(null, ""); val i = after?.let { l.indexOf(it) } ?: -1
        l.add(if (i < 0) l.size else i + 1, n); fresh = n.key
    }
    /** Eingefügte Listen verteilen sich auf eigene Zeilen. */
    fun typed(l: EditLine, v: String) {
        val parts = v.split('\n').map { it.trim().removePrefix("- ").removePrefix("• ") }.filter { it.isNotEmpty() }
        if ('\n' !in v || parts.size < 2) { l.text = v.replace("\n", ""); return }
        l.text = parts[0]
        val at = ingredients.indexOf(l) + 1
        ingredients.addAll(at, parts.drop(1).map { EditLine(null, "").apply { text = it } })
    }
    val categories = mutableStateListOf<JsonObject>()
    val tags = mutableStateListOf<JsonObject>()
    var allCategories by mutableStateOf<List<JsonObject>>(emptyList()); private set
    var allTags by mutableStateOf<List<JsonObject>>(emptyList()); private set
    var photo by mutableStateOf<Uri?>(null)
    var saving by mutableStateOf(false); private set
    private var before = ""

    init { load() }

    private fun state() = listOf(name, description, servings, prep, perform, total, ingredients.joinToString("\n") { it.key + it.text }, steps.joinToString("\n") { it.key + it.head + it.text },
        categories.map { it.name() }.sorted(), tags.map { it.name() }.sorted(), photo).toString()
    val dirty get() = recipe != null && state() != before

    fun load() {
        error = null
        viewModelScope.launch {
            runCatching {
                raw = store.api.recipeRaw(slug)
                withContext(Dispatchers.Default) { MealieJson.decodeFromJsonElement<Recipe>(raw) }
            }.onSuccess { r ->
                name = r.name; description = r.description.orEmpty(); servings = Quantities.format(r.servings, false)
                prep = r.prepTime.orEmpty(); perform = r.performTime.orEmpty(); total = r.totalTime.orEmpty()
                ingredients.clear(); steps.clear(); categories.clear(); tags.clear()
                raw["recipeIngredient"]?.jsonArray?.map { it.jsonObject }?.zip(r.recipeIngredient)?.forEach { (j, i) -> ingredients += EditLine(j, i.line()) }
                raw["recipeInstructions"]?.jsonArray?.map { it.jsonObject }?.zip(r.recipeInstructions)?.forEach { (j, s) -> steps += EditLine(j, s.text, s.summary.orEmpty()) }
                raw["recipeCategory"]?.jsonArray?.forEach { categories += it.jsonObject }
                raw["tags"]?.jsonArray?.forEach { tags += it.jsonObject }
                if (ingredients.isEmpty()) ingredients += EditLine(null, "")
                if (steps.isEmpty()) steps += EditLine(null, "")
                recipe = r; before = state()
            }.onFailure { error = it }
        }
        viewModelScope.launch { runCatching { store.api.organizersRaw("categories") }.onSuccess { l -> allCategories = l.sortedBy { it.name().lowercase() } } }
        viewModelScope.launch { runCatching { store.api.organizersRaw("tags") }.onSuccess { l -> allTags = l.sortedBy { it.name().lowercase() } } }
    }

    fun create(kind: String, name: String) {
        viewModelScope.launch {
            runCatching { store.api.createOrganizer(kind, name) }.onSuccess { o ->
                if (kind == "tags") { tags += o; allTags = allTags + o } else { categories += o; allCategories = allCategories + o }
            }.onFailure(store::fail)
        }
    }

    fun save(photoBytes: suspend (Uri) -> app.mealie.client.data.Upload, done: (Recipe) -> Unit) {
        if (saving) return
        saving = true
        viewModelScope.launch {
            runCatching {
                val saved = store.api.updateRecipe(slug, body())
                photo?.let { store.api.setImage(saved.slug, photoBytes(it)) }
                store.recipe(saved.slug)
            }.onSuccess { r -> if (r.slug != slug) store.forget(slug); before = state(); store.touchRecipes(); done(r) }.onFailure(store::fail)
            saving = false
        }
    }

    private suspend fun body(): JsonObject {
        val lines = ingredients.filter { it.text.isNotBlank() }
        val changed = lines.filter { it.raw == null || it.text != it.original }
        val parsed = if (changed.isEmpty()) emptyList() else store.api.parseIngredients(changed.map { it.text.trim() })
        val byKey = changed.zip(parsed).associate { (l, p) -> l.key to p["ingredient"]?.jsonObject }
        val ing = lines.map { l -> if (l.key in byKey) merge(l, byKey[l.key]) else l.raw!! }
        val ins = steps.filter { it.text.isNotBlank() || it.head.isNotBlank() }.map { s ->
            val r = s.raw ?: buildJsonObject { put("id", UUID.randomUUID().toString()); put("title", ""); put("ingredientReferences", JsonArray(emptyList())) }
            JsonObject(r + mapOf("text" to JsonPrimitive(s.text.trim()), "summary" to JsonPrimitive(s.head.trim())))
        }
        val patch = mutableMapOf(
            "name" to JsonPrimitive(name.trim()), "description" to JsonPrimitive(description.trim()),
            "recipeIngredient" to JsonArray(ing), "recipeInstructions" to JsonArray(ins), "recipeCategory" to JsonArray(categories.toList()), "tags" to JsonArray(tags.toList()),
        )
        servings.replace(',', '.').toDoubleOrNull()?.let { v ->
            patch[if ((recipe?.recipeServings ?: 0.0) <= 0 && (recipe?.recipeYieldQuantity ?: 0.0) > 0) "recipeYieldQuantity" else "recipeServings"] = JsonPrimitive(v)
        }
        fun time(field: String, value: String, old: String?) {
            if (value.trim() == old.orEmpty().trim()) return
            patch[field] = if (value.isBlank()) JsonNull else JsonPrimitive(value.trim())
            if ("${field}Seconds" in raw) patch["${field}Seconds"] = Durations.parse(value)?.let { JsonPrimitive(it) } ?: JsonNull
        }
        time("prepTime", prep, recipe?.prepTime); time("performTime", perform, recipe?.performTime); time("totalTime", total, recipe?.totalTime)
        return JsonObject(raw + patch)
    }

    /** Nur Lebensmittel und Einheiten, die Mealie schon kennt, werden verknüpft; sonst bleibt die Zeile Text. */
    private fun merge(l: EditLine, p: JsonObject?): JsonObject {
        fun known(k: String) = (p?.get(k) as? JsonObject)?.takeIf { it["id"]?.jsonPrimitive?.contentOrNull != null }
        val food = known("food"); val unitNamed = (p?.get("unit") as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull?.isNotBlank() == true; val unit = known("unit")
        val linked = food != null && (unit != null || !unitNamed)
        return buildJsonObject {
            put("referenceId", l.raw?.get("referenceId") ?: JsonPrimitive(UUID.randomUUID().toString()))
            put("title", l.raw?.get("title") ?: JsonNull); put("originalText", l.text.trim())
            put("quantity", if (linked) p?.get("quantity") ?: JsonNull else JsonPrimitive(0))
            put("unit", if (linked) unit ?: JsonNull else JsonNull); put("food", if (linked) food else JsonNull)
            put("note", if (linked) p?.get("note")?.jsonPrimitive?.contentOrNull.orEmpty() else l.text.trim())
        }
    }
}

private fun JsonObject.name() = this["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
private fun JsonObject.id() = this["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
private fun Ingredient.line(): String {
    if (food == null && referencedRecipe == null) return listOf(amount(1.0), note.orEmpty().ifBlank { display }).filter { it.isNotBlank() }.joinToString(" ")
    return listOf(amount(1.0), label).filter { it.isNotBlank() }.joinToString(" ") + note.orEmpty().let { if (it.isBlank()) "" else ", $it" }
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
    val list = rememberLazyListState()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) vm.photo = it }
    fun leave() { if (vm.dirty) tray.open { Discard { nav.back() } } else nav.back() }
    BackHandler(vm.dirty && !tray.isOpen) { leave() }

    val reorder = rememberReorderableLazyListState(list) { from, to ->
        fun move(l: MutableList<EditLine>): Boolean {
            val a = l.indexOfFirst { it.key == from.key }; val b = l.indexOfFirst { it.key == to.key }
            if (a < 0 || b < 0) return false
            l.add(b, l.removeAt(a)); return true
        }
        if (move(vm.ingredients) || move(vm.steps)) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }

    val state = dev.chrisbanes.haze.rememberHazeState()
    Box(Modifier.fillMaxSize().background(c.background)) {
        Box(Modifier.fillMaxSize().hazeSource(state).background(c.background)) {
        val r = vm.recipe
        if (r == null) { vm.error?.let { Empty(Ic.CloudOff, "Rezept nicht geladen", it.readable(), Modifier.statusBarsPadding().padding(top = 60.dp), "Erneut versuchen") { vm.load() } } }
        else LazyColumn(Modifier.fillMaxSize().imePadding(), list, PaddingValues(start = 16.dp, end = 16.dp, top = statusBarHeight + 70.dp, bottom = 130.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item("photo") {
                Box(Modifier.fillMaxWidth().aspectRatio(1.7f).pressable(scale = 0.98f, label = "Foto ändern") { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.clip(CardShape).background(c.surfaceContainerHigh)) {
                    if (vm.photo != null) AsyncImage(vm.photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else DishImage(r.id, r.image, Modifier.fillMaxSize(), MealieApi.ImageSize.Full, r.name)
                    Row(Modifier.align(Alignment.BottomEnd).padding(12.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(horizontal = 14.dp, vertical = 9.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        Icon(Ic.Camera, null, Modifier.size(16.dp), Color.White); Text("Foto ändern", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    }
                }
            }
            item("name") { Field(vm.name, { vm.name = it }, "Name", style = MaterialTheme.typography.headlineSmall, container = c.surfaceContainerLowest, singleLine = false, maxLines = 3) }
            item("desc") { Field(vm.description, { vm.description = it }, "Beschreibung", container = c.surfaceContainerLowest, singleLine = false) }
            item("nums") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(vm.servings, { vm.servings = it }, "Portionen", Modifier.weight(1f), Ic.Users, container = c.surfaceContainerLowest, keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Field(vm.total, { vm.total = it }, "Gesamtzeit", Modifier.weight(1f), Ic.Clock, container = c.surfaceContainerLowest)
                }
            }
            item("times") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(vm.prep, { vm.prep = it }, "Vorbereitung", Modifier.weight(1f), Ic.Utensils, container = c.surfaceContainerLowest)
                    Field(vm.perform, { vm.perform = it }, "Kochzeit", Modifier.weight(1f), Ic.Flame, container = c.surfaceContainerLowest)
                }
            }
            item("org") {
                FlowRow(Modifier.padding(top = 4.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                    val a = remember { Anchor() }
                    vm.categories.forEach { o -> androidx.compose.runtime.key(o.id()) { Chip(o.name(), true, icon = Ic.X) { vm.categories.removeAll { it.id() == o.id() } } } }
                    vm.tags.forEach { o -> androidx.compose.runtime.key(o.id()) { Chip(o.name(), false, icon = Ic.X) { vm.tags.removeAll { it.id() == o.id() } } } }
                    Chip("Kategorien und Tags", false, Modifier.anchor(a), Ic.Plus) { tray.open(a.rect) { OrganizerTray(vm) } }
                }
            }
            item("ti") { SectionTitle("Zutaten", Modifier.padding(top = 18.dp)) }
            itemsIndexed(vm.ingredients, { _, l -> l.key }, { _, _ -> "l" }) { _, l ->
                ReorderableItem(reorder, l.key) { dragging ->
                    LineRow(dragging, Modifier.draggableHandle(onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }), { vm.ingredients.remove(l) }) {
                        Focus(vm, l)
                        Field(l.text, { vm.typed(l, it) }, "250 g Mehl", Modifier.focusRequester(l.focus), keyboard = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next), actions = KeyboardActions(onNext = { vm.addLine(vm.ingredients, l) }), container = c.surfaceContainerLowest, singleLine = false)
                    }
                }
            }
            item("ai") { AddRow("Zutat") { vm.addLine(vm.ingredients) } }
            item("ts") { SectionTitle("Zubereitung", Modifier.padding(top = 18.dp)) }
            itemsIndexed(vm.steps, { _, l -> l.key }, { _, _ -> "s" }) { i, l ->
                ReorderableItem(reorder, l.key) { dragging ->
                    LineRow(dragging, Modifier.draggableHandle(onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }), { vm.steps.remove(l) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (l.head.isNotBlank() || l.originalHead.isNotBlank()) Field(l.head, { l.head = it }, "Kurztitel", container = c.surfaceContainerLowest, style = MaterialTheme.typography.titleMedium)
                            Focus(vm, l)
                            Field(l.text, { l.text = it }, "Schritt ${i + 1}", Modifier.focusRequester(l.focus), keyboard = KeyboardOptions(KeyboardCapitalization.Sentences), container = c.surfaceContainerLowest, singleLine = false, minLines = 2, maxLines = 14)
                        }
                    }
                }
            }
            item("as") { AddRow("Schritt") { vm.addLine(vm.steps) } }
        }
        }
        val slack = with(LocalDensity.current) { 14.dp.toPx() }
        val over by remember(list, slack) { derivedStateOf { list.travelled() > slack } }
        val night = animateFloatAsState(if (over) 1f else 0f, Springs.calm(), label = "night")
        StatusBar(LocalDark.current || over)
        EdgeBlur(state, Modifier.graphicsLayer { alpha = night.value })
        CompositionLocalProvider(LocalGlass provides state) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            RoundButton(Ic.X, "Schließen") { leave() }
            PillButton("Sichern", height = 44.dp, enabled = vm.name.isNotBlank() && vm.dirty, loading = vm.saving) {
                vm.save({ u -> withContext(Dispatchers.IO) { photoUpload(ctx, u) } }) { saved ->
                    nav.back()
                    val top = nav.top
                    if (top !is Route.Dish) nav.go(saved.route("new")) else if (top.slug != saved.slug) nav.replace(saved.route("new"))
                }
            }
        }
        }
    }
}

@Composable
private fun Focus(vm: EditVm, l: EditLine) = LaunchedEffect(vm.fresh) {
    if (vm.fresh == l.key) { androidx.compose.runtime.withFrameNanos {}; runCatching { l.focus.requestFocus() }; vm.fresh = null }
}

@Composable
private fun LineRow(dragging: Boolean, handle: Modifier, onRemove: () -> Unit, content: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    val lift by animateFloatAsState(if (dragging) 1f else 0f, Springs.bouncy(), label = "lift")
    Row(
        Modifier.fillMaxWidth().graphicsLayer { val s = 1f + 0.03f * lift; scaleX = s; scaleY = s }.shadow((14 * lift.coerceIn(0f, 1f)).dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(c.surfaceContainerLowest),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(handle.padding(start = 6.dp).size(36.dp, 48.dp), Alignment.Center) { Icon(Ic.GripVertical, "Verschieben", Modifier.size(20.dp), c.outline) }
        Box(Modifier.weight(1f)) { content() }
        Box(pressIcon(onRemove).size(44.dp, 48.dp), Alignment.Center) { Icon(Ic.X, "Entfernen", Modifier.size(18.dp), c.onSurfaceVariant) }
    }
}

@Composable
private fun AddRow(text: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    PillButton(text, Modifier.fillMaxWidth(), Ic.Plus, container = c.surfaceContainerHigh, content = c.onSurface, height = 50.dp, onClick = onClick)
}

@Composable
private fun Discard(onDiscard: () -> Unit) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text("Änderungen verwerfen?", style = MaterialTheme.typography.headlineMedium)
        PillButton("Verwerfen", Modifier.fillMaxWidth(), container = c.error, content = c.onError) { tray.close(); onDiscard() }
        PillButton("Weiter bearbeiten", Modifier.fillMaxWidth(), container = c.surfaceContainerHigh, content = c.onSurface) { tray.close() }
    }
}

@Composable
private fun OrganizerTray(vm: EditVm) {
    var text by remember { mutableStateOf("") }
    val q = text.trim()
    @Composable fun group(title: String, kind: String, all: List<JsonObject>, on: MutableList<JsonObject>) {
        Label(title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            all.filter { q.isEmpty() || it.name().contains(q, true) }.take(40).forEach { o ->
                val sel = on.any { it.id() == o.id() }
                androidx.compose.runtime.key(o.id()) { Chip(o.name(), sel) { if (sel) on.removeAll { it.id() == o.id() } else on.add(o) } }
            }
            if (q.isNotEmpty() && all.none { it.name().equals(q, true) }) Chip("„$q“ anlegen", false, icon = Ic.Plus) { vm.create(kind, q); text = "" }
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text("Einordnen", style = MaterialTheme.typography.headlineMedium)
        Field(text, { text = it }, "Suchen oder neu anlegen", icon = Ic.Tag)
        Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
            group("Kategorien", "categories", vm.allCategories, vm.categories)
            group("Tags", "tags", vm.allTags, vm.tags)
        }
    }
}
