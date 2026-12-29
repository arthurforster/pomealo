package app.mealie.client.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.data.supports
import app.mealie.client.data.Feature
import app.mealie.client.data.Durations
import app.mealie.client.data.Files
import app.mealie.client.data.PhotoPicker
import app.mealie.client.data.Quantities
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.RecipeSummary
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.number
import app.mealie.client.data.obj
import app.mealie.client.data.str
import app.mealie.client.data.strings
import app.mealie.client.data.with
import app.mealie.client.MealieApp
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.CheckMark
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** Überschrift, mit der ab dieser Zeile ein neuer Abschnitt beginnt. */
@Composable
internal fun SectionField(l: EditLine) = Fold(l.titled) {
    val c = MaterialTheme.colorScheme
    Field(l.title, { l.title = it }, "Name des Abschnitts", Modifier.padding(top = 8.dp, bottom = 6.dp), style = MaterialTheme.typography.titleMedium.copy(color = c.primary), container = androidx.compose.ui.graphics.Color.Transparent,
        keyboard = KeyboardOptions(KeyboardCapitalization.Sentences), trailing = { Icon(Ic.X, "Abschnitt entfernen", pressIcon { l.titled = false }.size(18.dp), c.onSurfaceVariant) })
}

/** Alles, was an einem Schritt hängt: Bilder, Dauer, verknüpfte Zutaten und Notizen. */
@Composable
internal fun StepExtras(vm: EditVm, l: EditLine) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    l.images.forEach { html ->
        key(html) {
            Box(Modifier.padding(vertical = 4.dp)) {
                AsyncImage(imageUrl(app.session.baseUrl, html), null, Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                Box(Modifier.align(Alignment.TopEnd).then(pressIcon { l.images.remove(html) }).padding(8.dp).size(34.dp).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f), androidx.compose.foundation.shape.CircleShape), Alignment.Center) {
                    Icon(Ic.X, "Bild entfernen", Modifier.size(16.dp), androidx.compose.ui.graphics.Color.White)
                }
            }
        }
    }
    val names = vm.ingredients.filter { it.ref in l.links && it.text.isNotBlank() }.map { it.short() }
    val info = listOfNotNull(
        l.seconds?.let { Durations.label(it, null) }, names.takeIf { it.isNotEmpty() }?.joinToString(", "),
        vm.notes.filter { it.ref in l.noteLinks }.map { it.title.ifBlank { "Notiz" } }.takeIf { it.isNotEmpty() }?.joinToString(", "),
    ).joinToString(" · ")
    if (info.isNotEmpty()) Text(info, Modifier.padding(start = 16.dp, end = 12.dp, bottom = 12.dp), c.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
}

private fun EditLine.short(): String = raw?.takeIf { text == original }?.let { it.obj("food")?.name ?: it.obj("referencedRecipe")?.name }?.takeIf { it.isNotBlank() } ?: text

private val Src = Regex("""src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
private val Md = Regex("""!\[[^\]]*]\(\s*([^)\s]+)""")

/** Adresse eines Bildes, das als HTML oder Markdown im Schritt steht. */
internal fun imageUrl(base: String?, html: String): String? {
    val u = (Src.find(html) ?: Md.find(html))?.groupValues?.get(1) ?: return null
    return if (u.startsWith("/")) base.orEmpty() + u else u
}

@Composable
internal fun FoldRow(text: String, sub: String?, open: Boolean, divider: Boolean, onClick: () -> Unit) {
    val turn by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, Springs.smooth(), label = "turn")
    MenuRow(null, text, sub = sub, divider = divider || open, trailing = { Icon(Ic.ChevronDown, null, Modifier.size(19.dp).graphicsLayer { rotationZ = turn }, MaterialTheme.colorScheme.outline) }, onClick = onClick)
}

@Composable
internal fun RecipeSwitches(settings: Map<String, Boolean>, owner: Boolean, onChange: (String, Boolean) -> Unit) {
    listOfNotNull(
        Triple("public", "Öffentlich", "Auch ohne Anmeldung sichtbar, wenn Gruppe und Haushalt öffentlich sind"),
        Triple("showNutrition", "Nährwerte zeigen", null), Triple("showAssets", "Anhänge zeigen", null),
        Triple("landscapeView", "Querformat", "Breite Ansicht im Browser"), Triple("disableComments", "Kommentare aus", null),
        Triple("locked", "Gesperrt", "Nur du und Admins können das Rezept ändern").takeIf { owner },
    ).forEach { (k, text, sub) -> SwitchRow(text, settings[k] == true, sub = sub, divider = true) { onChange(k, it) } }
}

internal fun openAsset(app: MealieApp, ctx: Context, recipeId: String, fileName: String) {
    app.scope.launch {
        runCatching { app.api.download("media/recipes/$recipeId/assets/$fileName", Files.temp(ctx, fileName)) }.onSuccess { Files.open(ctx, it) }.onFailure(app.store::fail)
    }
}

@Composable
internal fun PhotoTray(vm: EditVm, pick: PhotoPicker) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var page by remember { mutableStateOf(0) }
    TrayPages(page, { it }) { p ->
        Column(Modifier.padding(24.dp)) {
            if (p == 0) {
                TrayTitle("Foto")
                MenuRow(Ic.Image, "Aus der Galerie") { tray.close(); pick.gallery() }
                MenuRow(Ic.Camera, "Kamera") { tray.close(); pick.camera() }
                MenuRow(Ic.Link, "Von einem Link holen") { page = 1 }
                if (vm.photo != null) MenuRow(Ic.Undo, "Bisheriges Foto behalten") { vm.photo = null; tray.close() }
                else if (!vm.recipe?.image.isNullOrBlank() && app.session.server supports Feature.DeletePhoto) MenuRow(Ic.Trash, "Foto entfernen", c.error, "Wird mit dem Sichern gelöscht") { vm.photo = PhotoWish.Remove; tray.close() }
            } else {
                var url by remember { mutableStateOf("") }
                val ok = url.trim().let { it.startsWith("http://") || it.startsWith("https://") }
                fun go() { if (ok) { vm.photo = PhotoWish.FromLink(url.trim()); tray.close() } }
                BackTitle("Foto vom Link") { page = 0 }
                Field(url, { url = it }, "https://…/foto.jpg", icon = Ic.Link, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { go() }))
                Hint("Der Link muss direkt zu einem Bild führen.", Modifier.padding(top = 8.dp, bottom = 14.dp))
                PillButton("Übernehmen", Modifier.fillMaxWidth(), enabled = ok) { go() }
            }
        }
    }
}

private enum class IngredientPage { Main, Unit, Food, Recipe, Other }

@Composable
internal fun IngredientTray(vm: EditVm, l: EditLine) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val user by app.store.user.collectAsStateWithLifecycle()
    var page by remember { mutableStateOf(IngredientPage.Main) }
    var amount by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf<JsonObject?>(null) }
    var food by remember { mutableStateOf<JsonObject?>(null) }
    var sub by remember { mutableStateOf<JsonObject?>(null) }
    var note by remember { mutableStateOf("") }
    val others = remember { mutableStateListOf<JsonObject>() }
    var ready by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }

    // Frisch getippte Zeilen zerlegt der Server, damit die Felder schon passend gefüllt sind.
    LaunchedEffect(Unit) {
        val known = l.raw?.takeIf { l.text == l.original }
        val o = known ?: if (l.text.isBlank()) json() else try {
            app.api.parseIngredients(listOf(l.text.trim())).firstOrNull()?.obj("ingredient")
        } catch (e: CancellationException) { throw e } catch (_: Exception) { null } ?: json("note" to l.text)
        amount = Quantities.format(o.number("quantity"), false)
        unit = o.obj("unit")?.takeIf { it.id.isNotEmpty() }; food = o.obj("food")?.takeIf { it.id.isNotEmpty() }; sub = o.obj("referencedRecipe")
        // Was Mealie nicht kennt, geht nicht verloren, sondern landet in der Notiz.
        note = listOfNotNull(o.obj("unit")?.takeIf { it.id.isEmpty() }?.name, o.obj("food")?.takeIf { it.id.isEmpty() }?.name, o.str("note")).filter { it.isNotBlank() }.joinToString(" ")
        others += o.list("substitutions"); ready = true
    }
    fun create(kind: String, name: String, use: (JsonObject) -> Unit): Unit = vm.createPart(kind, name, use)
    val canCreate = user?.canOrganize == true

    TrayPages(page, { if (it == IngredientPage.Main) 0 else 1 }) { p ->
        when (p) {
            IngredientPage.Main -> Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState())) {
                TrayTitle("Zutat")
                Group {
                    if (!ready) Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { Spinner(Modifier.size(24.dp), c.primary) }
                    else {
                        TextRow("Menge", amount, { amount = it; touched = true }, hint = "250", divider = true, keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        if (sub == null) {
                            MenuRow(null, "Einheit", value = unit?.name ?: "Keine", chevron = true, divider = true) { page = IngredientPage.Unit }
                            MenuRow(null, "Lebensmittel", value = food?.name ?: "Keins", chevron = true, divider = true) { page = IngredientPage.Food }
                        }
                        if (food == null) MenuRow(null, "Anderes Rezept", sub = if (sub == null) "Etwa ein Grundteig" else null, value = sub?.name, chevron = true, divider = true) { page = IngredientPage.Recipe }
                        others.forEach { o ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextRow("Oder ${o.obj("substituteFood")?.name ?: "etwas anderes"}", o.str("note"), { t -> others[others.indexOf(o)] = o.with("note" to t); touched = true }, Modifier.weight(1f), "Notiz dazu", divider = true)
                                Icon(Ic.X, "Alternative entfernen", pressIcon { others.remove(o); touched = true }.size(18.dp), c.onSurfaceVariant)
                            }
                        }
                        if (food != null && app.session.server supports Feature.Substitutions) MenuRow(Ic.Plus, "Alternative", c.primary, divider = true) { page = IngredientPage.Other }
                        TextRow("Notiz", note, { note = it; touched = true }, hint = "fein gehackt", singleLine = false, keyboard = KeyboardOptions(KeyboardCapitalization.None))
                    }
                }
                Fold(touched) {
                    PillButton("Übernehmen", Modifier.fillMaxWidth().padding(top = 14.dp), enabled = food != null || sub != null || note.isNotBlank()) { vm.settle(l, amount, unit, food, sub, note, others.toList()); tray.close() }
                }
                l.raw?.str("originalText")?.takeIf { it.isNotBlank() && it != l.text }?.let { Hint("Ursprünglich: $it", Modifier.padding(top = 10.dp)) }
                Column(Modifier.padding(top = 8.dp)) {
                    if (!l.titled) MenuRow(Ic.Type, "Abschnitt davor beginnen") { l.titled = true; tray.close() }
                    MenuRow(Ic.ListPlus, "Zutat darunter") { tray.close(); vm.addLine(vm.ingredients, l) }
                    MenuRow(Ic.Trash, "Zutat entfernen", c.error) { vm.ingredients.remove(l); tray.close() }
                }
            }
            IngredientPage.Unit -> Choose("Einheit", vm.units, { it.id == unit?.id }, { it.name }, { it.str("abbreviation").takeIf { a -> a.isNotBlank() } }, "Keine Einheit", matches = ::partMatches, onBack = { page = IngredientPage.Main },
                create = if (canCreate) { n -> create("units", n) { unit = it; touched = true; page = IngredientPage.Main } } else null) { unit = it; touched = true; page = IngredientPage.Main }
            IngredientPage.Food -> Choose("Lebensmittel", vm.foods, { it.id == food?.id }, { it.name }, { it.obj("label")?.name }, "Keins", matches = ::partMatches, onBack = { page = IngredientPage.Main },
                create = if (canCreate) { n -> create("foods", n) { food = it; touched = true; page = IngredientPage.Main } } else null) { food = it; if (it == null) others.clear(); touched = true; page = IngredientPage.Main }
            IngredientPage.Other -> Choose("Alternative", vm.foods, { o -> others.any { it.str("substituteFoodId") == o.id } }, { it.name }, matches = ::partMatches, onBack = { page = IngredientPage.Main },
                create = if (canCreate) { n -> create("foods", n) { others += substitute(it); touched = true; page = IngredientPage.Main } } else null) { o ->
                if (o != null) { if (others.none { it.str("substituteFoodId") == o.id }) others += substitute(o) else others.removeAll { it.str("substituteFoodId") == o.id }; touched = true }
                page = IngredientPage.Main
            }
            IngredientPage.Recipe -> PickRecipe("Anderes Rezept", except = vm.recipe?.id, none = if (sub != null) "Kein Rezept" else null, onBack = { page = IngredientPage.Main }) {
                sub = it?.let { s -> json("id" to s.id, "slug" to s.slug, "name" to s.name) }; if (it != null) unit = null; touched = true; page = IngredientPage.Main
            }
        }
    }
}

private fun substitute(o: JsonObject) = json("substituteFoodId" to o.id, "substituteFood" to o, "note" to "")

/** Findet Lebensmittel und Einheiten auch über Mehrzahl, Kürzel und andere Namen. */
internal fun partMatches(o: JsonObject, q: String): Boolean =
    o.name.contains(q, true) || o.str("pluralName").contains(q, true) || o.str("abbreviation").equals(q, true) || o.list("aliases").any { it.name.contains(q, true) }

/** Sucht ein Rezept auf dem Server. */
@Composable
fun PickRecipe(title: String, except: String? = null, none: String? = null, onBack: (() -> Unit)? = null, onPick: (RecipeSummary?) -> Unit) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    var text by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<RecipeSummary>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(text) {
        if (text.isNotBlank()) delay(250)
        try { found = app.api.recipes(RecipeQuery(search = text), 1, 30).items.filter { it.id != except }; failed = false } catch (e: CancellationException) { throw e } catch (_: Exception) { failed = true }
    }
    Column(Modifier.padding(24.dp)) {
        if (onBack != null) BackTitle(title, onBack) else TrayTitle(title)
        Field(text, { text = it }, "Rezept suchen", Modifier.padding(bottom = 6.dp), Ic.Search)
        when {
            failed -> Hint("Die Rezepte kamen nicht an. Prüf kurz deine Verbindung.", Modifier.padding(vertical = 14.dp))
            found == null -> Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { Spinner(Modifier.size(24.dp), c.primary) }
            else -> Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                if (none != null && text.isBlank()) MenuRow(null, none, c.onSurfaceVariant) { onPick(null) }
                found!!.forEach { r -> key(r.id) { MenuRow(null, r.name) { onPick(r) } } }
                if (found!!.isEmpty()) Hint("Nichts gefunden.", Modifier.padding(vertical = 14.dp))
            }
        }
    }
}

private enum class StepPage { Main, Links, Notes, Time, Image }

@Composable
internal fun StepTray(vm: EditVm, l: EditLine, onImage: (camera: Boolean) -> Unit) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var page by remember { mutableStateOf(StepPage.Main) }
    val lines = vm.ingredients.filter { it.text.isNotBlank() }
    val notes = vm.notes.filter { it.title.isNotBlank() || it.text.isNotBlank() }
    TrayPages(page, { if (it == StepPage.Main) 0 else 1 }) { p ->
        Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState())) {
            when (p) {
                StepPage.Main -> {
                    val i = vm.steps.indexOf(l)
                    TrayTitle("Schritt ${i + 1}")
                    if (lines.isNotEmpty()) MenuRow(Ic.Link, "Zutaten verknüpfen", value = lines.count { it.ref in l.links }.takeIf { it > 0 }?.toString(), chevron = true) { page = StepPage.Links }
                    if (notes.isNotEmpty()) MenuRow(Ic.StickyNote, "Notizen verknüpfen", value = notes.count { it.ref in l.noteLinks }.takeIf { it > 0 }?.toString(), chevron = true) { page = StepPage.Notes }
                    MenuRow(Ic.Timer, "Dauer", value = l.seconds?.let { Durations.label(it, null) }, chevron = true) { page = StepPage.Time }
                    MenuRow(Ic.Image, "Bild anhängen", chevron = true) { page = StepPage.Image }
                    MenuRow(Ic.Type, if (l.headed) "Kurztitel entfernen" else "Kurztitel") { if (l.headed) l.head = ""; l.headed = !l.headed; tray.close() }
                    if (!l.titled) MenuRow(Ic.Layers, "Abschnitt davor beginnen") { l.titled = true; tray.close() }
                    MenuRow(Ic.ListPlus, "Schritt darunter") { tray.close(); vm.addLine(vm.steps, l) }
                    if (i > 0) {
                        MenuRow(Ic.Merge, "Mit Schritt $i verbinden") { vm.mergeUp(l); tray.close() }
                        MenuRow(Ic.ArrowUp, "Ganz nach oben") { vm.steps.remove(l); vm.steps.add(0, l); tray.close() }
                    }
                    if (i < vm.steps.lastIndex) MenuRow(Ic.ArrowDown, "Ganz nach unten") { vm.steps.remove(l); vm.steps.add(l); tray.close() }
                    MenuRow(Ic.Trash, "Schritt entfernen", c.error) { vm.steps.remove(l); tray.close() }
                }
                StepPage.Links -> {
                    BackTitle("Zutaten") { page = StepPage.Main }
                    if (l.text.isNotBlank()) MenuRow(Ic.WandSparkles, "Aus dem Text erkennen", c.primary) { vm.autoLink(l) }
                    lines.forEach { i -> key(i.key) { TickRow(i.text, i.ref in l.links) { if (!l.links.remove(i.ref)) l.links += i.ref } } }
                }
                StepPage.Notes -> {
                    BackTitle("Notizen") { page = StepPage.Main }
                    notes.forEach { n -> key(n.key) { TickRow(n.title.ifBlank { n.text.take(60) }, n.ref in l.noteLinks) { if (!l.noteLinks.remove(n.ref)) l.noteLinks += n.ref } } }
                }
                StepPage.Time -> {
                    var text by remember { mutableStateOf(l.seconds?.let { Durations.label(it, null) }.orEmpty()) }
                    val sec = Durations.parse(text)
                    fun go() { if (text.isBlank() || sec != null) { l.seconds = if (text.isBlank()) null else sec; tray.close() } }
                    BackTitle("Dauer") { page = StepPage.Main }
                    Field(text, { text = it }, "10 Min", icon = Ic.Timer, keyboard = KeyboardOptions(imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { go() }))
                    Hint("Der Kochmodus bietet dafür einen Timer an. Leer heißt: ohne feste Dauer.", Modifier.padding(top = 8.dp, bottom = 14.dp))
                    PillButton("Übernehmen", Modifier.fillMaxWidth(), enabled = text.isBlank() || sec != null) { go() }
                }
                StepPage.Image -> {
                    BackTitle("Bild anhängen") { page = StepPage.Main }
                    MenuRow(Ic.Image, "Aus der Galerie") { tray.close(); onImage(false) }
                    MenuRow(Ic.Camera, "Kamera") { tray.close(); onImage(true) }
                }
            }
        }
    }
}

/** Zeile zum Abhaken in einer Auswahl. */
@Composable
fun TickRow(text: String, on: Boolean, sub: String? = null, divider: Boolean = false, onClick: () -> Unit) =
    MenuRow(null, text, sub = sub, divider = divider, trailing = { CheckMark(on, color = MaterialTheme.colorScheme.primary, tick = MaterialTheme.colorScheme.onPrimary, size = 23.dp) }, onClick = onClick)

@Composable
internal fun OrganizerTray(vm: EditVm) {
    val app = LocalApp.current
    val user by app.store.user.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    val q = text.trim()
    val create = user?.canOrganize == true
    @Composable fun group(title: String, kind: String, all: List<JsonObject>, on: MutableList<JsonObject>) {
        Label(title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            all.filter { q.isEmpty() || it.name.contains(q, true) }.take(40).forEach { o ->
                val sel = on.any { it.id == o.id }
                key(o.id) { Chip(o.name, sel) { if (sel) on.removeAll { it.id == o.id } else on.add(o) } }
            }
            if (create && q.isNotEmpty() && all.none { it.name.equals(q, true) }) Chip("„$q“ anlegen", false, icon = Ic.Plus) { vm.create(kind, q); text = "" }
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text("Einordnen", style = MaterialTheme.typography.headlineMedium)
        Field(text, { text = it }, if (create) "Suchen oder neu anlegen" else "Suchen", icon = Ic.Tag)
        Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
            group("Kategorien", "categories", vm.allCategories, vm.categories)
            group("Tags", "tags", vm.allTags, vm.tags)
            group("Küchengeräte", "tools", vm.allTools, vm.tools)
        }
    }
}
