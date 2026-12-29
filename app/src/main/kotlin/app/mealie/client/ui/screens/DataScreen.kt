package app.mealie.client.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.MealieApp
import app.mealie.client.data.supports
import app.mealie.client.data.Feature
import app.mealie.client.data.MLabel
import app.mealie.client.data.Quantities
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.number
import app.mealie.client.data.str
import app.mealie.client.data.strOrNull
import app.mealie.client.data.strings
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.CheckMark
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Dot
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.Load
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** Alles, womit Mealie Ordnung hält. Aufbau und Handgriffe sind überall gleich. */
enum class DataKind(
    val path: String, val title: String, val one: String, val article: String, val hint: String, val stays: String, val filter: String?,
    val from: String = "fromId", val to: String = "toId", val mergeBy: String = "POST", val seed: String? = null,
    /** Ab wann sich Einträge zusammenführen und unbenutzte finden lassen; null heißt schon immer. */
    val mergeSince: Feature? = null, val unusedSince: Feature? = null, val unused: Boolean = true,
) {
    Categories("organizers/categories", "Kategorien", "Kategorie", "Neue Kategorie", "Suppen, Desserts …", "Die Rezepte bleiben, nur die Kategorie fehlt ihnen dann.", "recipe_category.id", mergeSince = Feature.MergeTags),
    Tags("organizers/tags", "Tags", "Tag", "Neuer Tag", "schnell, vegetarisch …", "Die Rezepte bleiben, nur der Tag fehlt ihnen dann.", "tags.id", mergeSince = Feature.MergeTags),
    Tools("organizers/tools", "Küchengeräte", "Küchengerät", "Neues Küchengerät", "Backofen, Mixer …", "Die Rezepte bleiben, nur das Gerät fehlt ihnen dann.", "tools.id", mergeSince = Feature.TidyFoods, unusedSince = Feature.TidyFoods),
    Foods("foods", "Lebensmittel", "Lebensmittel", "Neues Lebensmittel", "Mehl, Tomate …", "In Rezepten und Einkaufslisten fehlt es dann.", "recipe_ingredient.food.id", "fromFood", "toFood", "PUT", seed = "foods", unusedSince = Feature.TidyFoods),
    Units("units", "Einheiten", "Einheit", "Neue Einheit", "Gramm, Esslöffel …", "In Rezepten und Einkaufslisten fehlt sie dann.", null, "fromUnit", "toUnit", "PUT", seed = "units", unused = false),
    Labels("groups/labels", "Einkaufskategorien", "Kategorie", "Neue Kategorie", "Backen, Getränke …", "Die Lebensmittel bleiben und stehen dann unter Sonstiges.", "recipe_ingredient.food.label_id", mergeSince = Feature.TidyFoods, unusedSince = Feature.TidyFoods),
}

/** Leiste am unteren Rand, solange etwas ausgewählt ist. */
@Composable
internal fun BoxScope.SelectBar(show: Boolean, text: String, content: @Composable RowScope.() -> Unit) = AnimatedVisibility(
    show, Modifier.align(Alignment.BottomCenter), enter = slideInVertically(Springs.offset) { it * 2 } + fadeIn(Springs.fade()), exit = slideOutVertically(Springs.offset) { it * 2 } + fadeOut(Springs.fade()),
) {
    Row(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f).background(MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape).padding(horizontal = 18.dp, vertical = 14.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1)
        content()
    }
}

@Composable
fun DataScreen(kind: DataKind) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val user by app.store.user.collectAsStateWithLifecycle()
    val can = user?.canOrganize == true
    val load = rememberLoad("data-${kind.name}") { all(kind.path).sortedBy { it.name.lowercase() } }
    var q by rememberSaveable { mutableStateOf("") }
    var selecting by remember { mutableStateOf(false) }
    val picked = remember { mutableStateListOf<String>() }
    fun stop() { selecting = false; picked.clear() }
    androidx.activity.compose.BackHandler(selecting && !tray.isOpen) { stop() }

    val more = remember { Anchor() }
    val plus = remember { Anchor() }
    val bar = remember { Anchor() }
    LoadPage(kind.title, load, actions = {
        if (can) {
            if (selecting) RoundButton(Ic.X, "Auswahl beenden") { stop() }
            else {
                RoundButton(Ic.Ellipsis, "Mehr", Modifier.anchor(more)) { tray.open(more.rect) { DataMenu(kind, load) { selecting = true } } }
                RoundButton(Ic.Plus, kind.article, Modifier.anchor(plus)) { tray.open(plus.rect) { DataTray(kind, null, load) } }
            }
        }
    }, overlay = {
        SelectBar(selecting && picked.isNotEmpty(), "${picked.size} ausgewählt") {
            if (kind == DataKind.Foods) RoundButton(Ic.Tag, "Kategorie zuweisen", size = 50.dp) { tray.open { LabelForAll(picked.toList(), load) { stop() } } }
            RoundButton(Ic.Trash, "Löschen", Modifier.anchor(bar), tint = c.error, size = 50.dp) {
                val names = load.value.orEmpty().filter { it.id in picked }
                tray.confirm(bar.rect, "${names.size} löschen?", preview(names.map { it.name }) + "\n" + kind.stays, "Löschen") {
                    names.forEach { app.api.call("DELETE", "${kind.path}/${it.id}") }; stop(); changed(app, kind, load)
                }
            }
        }
    }, bottom = 110.dp) { all ->
        val term = q.trim()
        val shown = all.filter { term.isEmpty() || partMatches(it, term) }
        item("search") { Field(q, { q = it }, "Suchen", Modifier.padding(bottom = 14.dp), Ic.Search, trailing = if (q.isEmpty()) null else { { Icon(Ic.X, "Leeren", pressIcon { q = "" }.size(18.dp), c.onSurfaceVariant) } }) }
        if (all.isEmpty()) item("empty") { Empty(Ic.Tags, "Noch nichts da", if (can) "Lege oben rechts den ersten Eintrag an." else "Hier hat noch niemand etwas angelegt.") }
        else if (shown.isEmpty()) item("none") { Hint("Nichts gefunden.") }
        itemsIndexed(shown, key = { _, o -> o.id }) { i, o ->
            val a = remember { Anchor() }
            GroupLine(i == 0, i == shown.lastIndex, Modifier.anchor(a), {
                if (selecting) { if (!picked.remove(o.id)) picked += o.id } else tray.open(a.rect) { DataTray(kind, o, load) }
            }) {
                if (selecting) CheckMark(o.id in picked, color = c.primary, tick = c.onPrimary, size = 23.dp)
                if (kind == DataKind.Labels) Dot(MLabel(color = o.str("color")).tint(), size = 12.dp)
                Lines(o.name, subtitle(kind, o))
                if ("recipeCount" in o) Text("${o.int("recipeCount")}", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
        }
    }
}

private fun subtitle(k: DataKind, o: JsonObject): String? = when (k) {
    DataKind.Foods -> listOfNotNull((o["label"] as? JsonObject)?.name, o.list("aliases").joinToString(", ") { it.name }.takeIf { it.isNotEmpty() }).joinToString(" · ")
    DataKind.Units -> listOfNotNull(o.strOrNull("abbreviation"), o.strOrNull("pluralName")).joinToString(" · ")
    else -> null
}

private fun preview(names: List<String>) = names.take(6).joinToString(", ") + if (names.size > 6) " und ${names.size - 6} weitere" else ""

private fun changed(app: MealieApp, kind: DataKind, load: Load<List<JsonObject>>) {
    load.reload()
    if (kind == DataKind.Units || kind == DataKind.Foods || kind == DataKind.Labels) app.store.touchShopping()
    app.store.touchRecipes()
}

@Composable
private fun DataMenu(kind: DataKind, load: Load<List<JsonObject>>, select: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var empty by remember { mutableStateOf<List<JsonObject>?>(null) }
    var seed by remember { mutableStateOf(false) }
    val e = empty
    when {
        e != null && e.isNotEmpty() -> Confirm("${e.size} unbenutzte löschen?", preview(e.map { it.name }) + if (e.size == 1) " kommt in keinem Rezept vor." else " kommen in keinem Rezept vor.", "Löschen", back = { empty = null }) {
            e.forEach { app.api.call("DELETE", "${kind.path}/${it.id}") }; tray.close(); changed(app, kind, load); app.store.say("${e.size} aufgeräumt")
        }
        seed -> Confirm("Grundbestand laden?", "Mealie legt viele übliche ${kind.title} auf Deutsch an. Was es schon gibt, bleibt." + if (load.value.isNullOrEmpty()) "" else " Du hast schon ${load.value!!.size} Einträge, es kann also Doppeltes entstehen.", "Laden", danger = false, back = { seed = false }) {
            app.api.callLong("POST", "groups/seeders/${kind.seed}", json("locale" to "de-DE")); tray.close(); changed(app, kind, load); app.store.say("${kind.title} geladen")
        }
        else -> Column(Modifier.padding(24.dp)) {
            MenuRow(Ic.ListChecks, "Mehrere auswählen") { tray.close(); select() }
            if (kind.unused && (kind.unusedSince == null || app.session.server supports kind.unusedSince)) MenuRow(Ic.Eraser, "Unbenutzte löschen", c.error) {
                app.scope.launch { runCatching { app.api.all("${kind.path}/empty") }.onSuccess { if (it.isEmpty()) { tray.close(); app.store.say("Alles wird benutzt") } else empty = it }.onFailure(app.store::fail) }
            }
            if (kind.seed != null) MenuRow(Ic.Package, "Grundbestand laden", sub = "Übliche ${kind.title} auf Deutsch") { seed = true }
        }
    }
}

@Composable
private fun LabelForAll(ids: List<String>, load: Load<List<JsonObject>>, done: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var labels by remember { mutableStateOf<List<JsonObject>?>(null) }
    LaunchedEffect(Unit) { runCatching { app.api.all("groups/labels") }.onSuccess { labels = it.sortedBy { l -> l.name.lowercase() } }.onFailure(app.store::fail) }
    Choose("Kategorie für ${ids.size}", labels, { false }, { it.name }, none = "Keine Kategorie") { l ->
        tray.close()
        app.scope.launch {
            runCatching { load.value.orEmpty().filter { it.id in ids }.forEach { app.api.call("PUT", "foods/${it.id}", it.with("labelId" to l?.id)) } }
                .onSuccess { app.store.say("${ids.size} geändert"); done() }.onFailure(app.store::fail)
            changed(app, DataKind.Foods, load)
        }
    }
}

private enum class DataPage { Main, Label, Merge, Sure, Other, Standard }

private val Standards = listOf("gram" to "Gramm", "kilogram" to "Kilogramm", "milliliter" to "Milliliter", "liter" to "Liter", "ounce" to "Unze", "pound" to "Pfund", "fluid_ounce" to "Flüssigunze", "cup" to "Tasse")

/** Ein Eintrag mit all seinen Angaben. [o] ist null, wenn er neu ist. */
@Composable
internal fun DataTray(kind: DataKind, o: JsonObject?, load: Load<List<JsonObject>>) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val user by app.store.user.collectAsStateWithLifecycle()
    val can = user?.canOrganize == true
    var d by remember { mutableStateOf(o ?: when (kind) { DataKind.Units -> json("name" to "", "fraction" to true); DataKind.Labels -> json("name" to "", "color" to LabelColors.first()); else -> json("name" to "") }) }
    var page by remember { mutableStateOf(DataPage.Main) }
    var into by remember { mutableStateOf<JsonObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var labels by remember { mutableStateOf<List<JsonObject>?>(null) }
    var alias by remember { mutableStateOf("") }
    if (kind == DataKind.Foods) LaunchedEffect(Unit) { runCatching { app.api.all("groups/labels") }.onSuccess { labels = it.sortedBy { l -> l.name.lowercase() } } }
    val taken = load.value.orEmpty().any { it.id != o?.id && it.name.equals(d.name.trim(), true) }
    val house = user?.householdSlug.orEmpty()
    val homeKey = if (kind == DataKind.Tools) "householdsWithTool" else "householdsWithIngredientFood"
    fun set(vararg p: Pair<String, Any?>) { d = d.with(*p) }
    fun addAlias() { if (alias.isNotBlank()) { set("aliases" to d.list("aliases") + json("name" to alias.trim())); alias = "" } }
    fun save() {
        if (busy || d.name.isBlank() || taken) return
        addAlias(); busy = true
        val body = d.with("name" to d.name.trim())
        app.scope.launch {
            runCatching { if (o == null) app.api.call("POST", kind.path, body) else app.api.call("PUT", "${kind.path}/${o.id}", body) }
                .onSuccess { tray.close(); changed(app, kind, load) }.onFailure(app.store::fail)
            busy = false
        }
    }

    TrayPages(page, { if (it == DataPage.Main) 0 else if (it == DataPage.Sure) 2 else 1 }) { p ->
        when (p) {
            DataPage.Main -> Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(14.dp)) {
                Text(if (o == null) kind.article else kind.one, style = MaterialTheme.typography.headlineMedium)
                if (kind != DataKind.Foods && kind != DataKind.Units) Field(d.name, { set("name" to it) }, kind.hint, keyboard = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { save() }))
                else Group {
                    TextRow("Name", d.name, { set("name" to it) }, hint = kind.hint, divider = true)
                    TextRow("Mehrzahl", d.str("pluralName"), { set("pluralName" to it.ifBlank { null }) }, divider = true)
                    if (kind == DataKind.Units) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        TextRow("Kürzel", d.str("abbreviation"), { set("abbreviation" to it) }, Modifier.weight(1f), "EL", divider = true)
                        TextRow("Kürzel Mehrzahl", d.str("pluralAbbreviation"), { set("pluralAbbreviation" to it) }, Modifier.weight(1f), divider = true)
                    }
                    TextRow("Beschreibung", d.str("description"), { set("description" to it) }, singleLine = false, divider = true)
                    if (kind == DataKind.Foods) {
                        MenuRow(null, "Kategorie im Einkauf", value = labels?.firstOrNull { it.id == d.str("labelId") }?.name ?: "Keine", chevron = true, divider = true) { page = DataPage.Label }
                        SwitchRow("Haben wir immer da", house in d.strings(homeKey), sub = "Landet beim Einkaufen nicht auf der Liste") { on -> set(homeKey to d.strings(homeKey).filter { it != house } + listOfNotNull(house.takeIf { on })) }
                    } else {
                        SwitchRow("Kürzel anzeigen", d.flag("useAbbreviation"), divider = true) { set("useAbbreviation" to it) }
                        SwitchRow("Als Bruch anzeigen", d.flag("fraction"), sub = "½ statt 0,5", divider = true) { set("fraction" to it) }
                        if (app.session.server supports Feature.StandardUnits) MenuRow(null, "Entspricht", sub = "Damit Mealie umrechnen kann", value = if (d.strOrNull("standardUnit") == null) "Nicht festgelegt" else "${Quantities.format(d.number("standardQuantity"), false)} ${Standards.firstOrNull { it.first == d.str("standardUnit") }?.second}", chevron = true) { page = DataPage.Standard }
                    }
                }
                if (taken) Text("Das gibt es schon.", style = MaterialTheme.typography.bodySmall, color = c.error)
                if (kind == DataKind.Labels) ColorDots(o?.str("color").orEmpty(), d.str("color")) { set("color" to it) }
                if (kind == DataKind.Tools) Group { SwitchRow("Haben wir", house in d.strings(homeKey)) { on -> set(homeKey to d.strings(homeKey).filter { it != house } + listOfNotNull(house.takeIf { on })) } }
                if (kind == DataKind.Foods || kind == DataKind.Units) {
                    Label("Andere Namen")
                    val al = d.list("aliases")
                    if (al.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { al.forEachIndexed { i, x -> key(i, x.name) { Chip(x.name, true, icon = Ic.X) { set("aliases" to al.filterIndexed { j, _ -> j != i }) } } } }
                    Field(alias, { alias = it }, "Weiterer Name", keyboard = KeyboardOptions(imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { addAlias() }), trailing = if (alias.isBlank()) null else { { Icon(Ic.Plus, "Hinzufügen", pressIcon { addAlias() }.size(20.dp), c.primary) } })
                }
                if (kind == DataKind.Foods && app.session.server supports Feature.Substitutions) {
                    val subs = d.list("substitutions")
                    Label("Lässt sich ersetzen durch")
                    Group {
                        subs.forEachIndexed { i, x ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextRow((x["substituteFood"] as? JsonObject)?.name ?: "Lebensmittel", x.str("note"), { t -> set("substitutions" to subs.mapIndexed { j, y -> if (i == j) y.with("note" to t) else y }) }, Modifier.weight(1f), "Notiz dazu", divider = true)
                                Icon(Ic.X, "Entfernen", pressIcon { set("substitutions" to subs.filterIndexed { j, _ -> j != i }) }.size(18.dp), c.onSurfaceVariant)
                            }
                        }
                        MenuRow(Ic.Plus, "Ersatz", c.primary) { page = DataPage.Other }
                    }
                }
                if (can) PillButton(if (o == null) "Anlegen" else "Sichern", Modifier.fillMaxWidth(), enabled = d.name.isNotBlank() && !taken && (o == null || d != o || alias.isNotBlank()), loading = busy) { save() }
                if (o != null) Column {
                    if (kind.filter != null && o.int("recipeCount") > 0) MenuRow(Ic.BookOpen, if (o.int("recipeCount") == 1) "1 Rezept ansehen" else "${o.int("recipeCount")} Rezepte ansehen", chevron = true) { tray.close(); nav.go(Route.Panel(Route.Sub.Recipes, "${kind.filter} IN [\"${o.id}\"]", o.name)) }
                    if (can) {
                        if (kind.mergeSince == null || app.session.server supports kind.mergeSince) MenuRow(Ic.Merge, "Zusammenführen mit …", chevron = true) { page = DataPage.Merge }
                        MenuRow(Ic.Trash, "Löschen", c.error) { into = null; page = DataPage.Sure }
                    }
                }
            }
            DataPage.Label -> Choose("Kategorie", labels, { it.id == d.str("labelId") }, { it.name }, none = "Keine", onBack = { page = DataPage.Main }) { set("labelId" to it?.id); page = DataPage.Main }
            DataPage.Other -> Choose("Ersatz", load.value?.filter { it.id != o?.id }, { x -> d.list("substitutions").any { it.str("substituteFoodId") == x.id } }, { it.name }, matches = ::partMatches, onBack = { page = DataPage.Main }) { x ->
                if (x != null && d.list("substitutions").none { it.str("substituteFoodId") == x.id }) set("substitutions" to d.list("substitutions") + json("substituteFoodId" to x.id, "note" to "", "substituteFood" to json("id" to x.id, "name" to x.name)))
                page = DataPage.Main
            }
            DataPage.Merge -> Choose("Zusammenführen", load.value?.filter { it.id != o?.id }, { false }, { it.name }, matches = ::partMatches, onBack = { page = DataPage.Main }) { into = it; if (it != null) page = DataPage.Sure }
            DataPage.Sure -> {
                val t = into
                if (o != null) Confirm(
                    if (t != null) "Zusammenführen?" else "„${o.name}“ löschen?",
                    if (t != null) "Überall, wo „${o.name}“ steht, steht danach „${t.name}“. „${o.name}“ gibt es dann nicht mehr." else kind.stays,
                    if (t != null) "Zusammenführen" else "Löschen", back = { page = DataPage.Main },
                ) {
                    if (t != null) app.api.call(kind.mergeBy, "${kind.path}/merge", json(kind.from to o.id, kind.to to t.id)) else app.api.call("DELETE", "${kind.path}/${o.id}")
                    tray.close(); changed(app, kind, load)
                }
            }
            DataPage.Standard -> Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
                var amount by remember { mutableStateOf(Quantities.format(d.number("standardQuantity"), false)) }
                BackTitle("Entspricht") { page = DataPage.Main }
                Hint("1 ${d.name.ifBlank { "Einheit" }} sind …")
                Field(amount, { amount = it; val n = it.replace(',', '.').toDoubleOrNull(); set("standardQuantity" to n) }, "Menge, zum Beispiel 15", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Standards.forEach { (k, l) -> Chip(l, d.str("standardUnit") == k) { set("standardUnit" to if (d.str("standardUnit") == k) null else k) } } }
                PillButton("Fertig", Modifier.fillMaxWidth()) { page = DataPage.Main }
            }
        }
    }
}
