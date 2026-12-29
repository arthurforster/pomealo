package app.mealie.client.ui.screens

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.Language
import app.mealie.client.data.MLabel
import app.mealie.client.data.Quantities
import app.mealie.client.data.comma
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.int
import app.mealie.client.data.joined
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.listed
import app.mealie.client.data.name
import app.mealie.client.data.number
import app.mealie.client.data.plural
import app.mealie.client.data.str
import app.mealie.client.data.strOrNull
import app.mealie.client.data.strings
import app.mealie.client.data.supports
import app.mealie.client.data.txt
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
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** Alles, womit Mealie Ordnung hält. Aufbau und Handgriffe sind überall gleich. */
enum class DataKind(
    val path: String,
    @param:StringRes val title: Int,
    @param:StringRes val one: Int,
    @param:StringRes val article: Int,
    @param:StringRes val hint: Int,
    @param:StringRes val stays: Int,
    val filter: String?,
    val from: String = "fromId",
    val to: String = "toId",
    val mergeBy: String = "POST",
    val seed: Seed? = null,
    /**
     * Ab wann sich Einträge zusammenführen und unbenutzte finden lassen; null heißt schon immer.
     */
    val mergeSince: Feature? = null,
    val unusedSince: Feature? = null,
    val unused: Boolean = true,
) {
    Categories(
        "organizers/categories",
        R.string.data_categories,
        R.string.data_category,
        R.string.data_category_new,
        R.string.data_category_hint,
        R.string.data_category_stays,
        "recipe_category.id",
        mergeSince = Feature.MergeTags,
    ),
    Tags(
        "organizers/tags",
        R.string.data_tags,
        R.string.data_tag,
        R.string.data_tag_new,
        R.string.data_tag_hint,
        R.string.data_tag_stays,
        "tags.id",
        mergeSince = Feature.MergeTags,
    ),
    Tools(
        "organizers/tools",
        R.string.data_tools,
        R.string.data_tool,
        R.string.data_tool_new,
        R.string.data_tool_hint,
        R.string.data_tool_stays,
        "tools.id",
        mergeSince = Feature.TidyFoods,
        unusedSince = Feature.TidyFoods,
    ),
    Foods(
        "foods",
        R.string.data_foods,
        R.string.data_food,
        R.string.data_food_new,
        R.string.data_food_hint,
        R.string.data_food_stays,
        "recipe_ingredient.food.id",
        "fromFood",
        "toFood",
        "PUT",
        seed = Seed.Foods,
        unusedSince = Feature.TidyFoods,
    ),
    Units(
        "units",
        R.string.data_units,
        R.string.data_unit,
        R.string.data_unit_new,
        R.string.data_unit_hint,
        R.string.data_unit_stays,
        null,
        "fromUnit",
        "toUnit",
        "PUT",
        seed = Seed.Units,
        unused = false,
    ),
    Labels(
        "groups/labels",
        R.string.data_labels,
        R.string.data_label,
        R.string.data_label_new,
        R.string.data_label_hint,
        R.string.data_label_stays,
        "recipe_ingredient.food.label_id",
        mergeSince = Feature.TidyFoods,
        unusedSince = Feature.TidyFoods,
    ),
}

/** Was Mealie an üblichen Einträgen mitbringt. */
enum class Seed(
    val path: String,
    @param:StringRes val sub: Int,
    @param:StringRes val text: Int,
    @param:StringRes val done: Int,
) {
    Foods("foods", R.string.seed_foods_sub, R.string.seed_foods_text, R.string.seed_foods_done),
    Units("units", R.string.seed_units_sub, R.string.seed_units_text, R.string.seed_units_done),
}

/** Leiste am unteren Rand, solange etwas ausgewählt ist. */
@Composable
internal fun BoxScope.SelectBar(
    show: Boolean,
    text: String,
    content: @Composable RowScope.() -> Unit,
) =
    AnimatedVisibility(
        show,
        Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(Springs.offset) { it * 2 } + fadeIn(Springs.fade()),
        exit = slideOutVertically(Springs.offset) { it * 2 } + fadeOut(Springs.fade()),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            Text(
                text,
                Modifier.weight(1f)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
            )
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
    fun stop() {
        selecting = false
        picked.clear()
    }
    androidx.activity.compose.BackHandler(selecting && !tray.isOpen) { stop() }

    val more = remember { Anchor() }
    val plus = remember { Anchor() }
    val bar = remember { Anchor() }
    LoadPage(
        stringResource(kind.title),
        load,
        actions = {
            if (can) {
                if (selecting)
                    RoundButton(Ic.X, stringResource(R.string.data_select_stop)) { stop() }
                else {
                    RoundButton(
                        Ic.Ellipsis,
                        stringResource(R.string.action_more),
                        Modifier.anchor(more),
                    ) {
                        tray.open(more.rect) { DataMenu(kind, load) { selecting = true } }
                    }
                    RoundButton(Ic.Plus, stringResource(kind.article), Modifier.anchor(plus)) {
                        tray.open(plus.rect) { DataTray(kind, null, load) }
                    }
                }
            }
        },
        overlay = {
            SelectBar(
                selecting && picked.isNotEmpty(),
                pluralStringResource(R.plurals.data_selected, picked.size, picked.size),
            ) {
                if (kind == DataKind.Foods)
                    RoundButton(Ic.Tag, stringResource(R.string.data_assign_label), size = 50.dp) {
                        tray.open { LabelForAll(picked.toList(), load) { stop() } }
                    }
                RoundButton(
                    Ic.Trash,
                    stringResource(R.string.action_delete),
                    Modifier.anchor(bar),
                    tint = c.error,
                    size = 50.dp,
                ) {
                    val names = load.value.orEmpty().filter { it.id in picked }
                    tray.confirm(
                        bar.rect,
                        plural(R.plurals.data_delete_many, names.size),
                        listOf(preview(names.map { it.name }), txt(kind.stays)).joined("\n"),
                        txt(R.string.action_delete),
                    ) {
                        names.forEach { app.api.call("DELETE", "${kind.path}/${it.id}") }
                        stop()
                        changed(app, kind, load)
                    }
                }
            }
        },
        bottom = 110.dp,
    ) { all ->
        val term = q.trim()
        val shown = all.filter { term.isEmpty() || partMatches(it, term) }
        item("search") {
            Field(
                q,
                { q = it },
                stringResource(R.string.action_search),
                Modifier.padding(bottom = 14.dp),
                Ic.Search,
                trailing =
                    if (q.isEmpty()) null
                    else {
                        {
                            Icon(
                                Ic.X,
                                stringResource(R.string.action_clear_input),
                                pressIcon { q = "" }.size(18.dp),
                                c.onSurfaceVariant,
                            )
                        }
                    },
            )
        }
        if (all.isEmpty())
            item("empty") {
                Empty(
                    Ic.Tags,
                    stringResource(R.string.data_empty),
                    if (can) stringResource(R.string.data_empty_can)
                    else stringResource(R.string.data_empty_cannot),
                )
            }
        else if (shown.isEmpty())
            item("none") { Hint(stringResource(R.string.choose_nothing_found)) }
        itemsIndexed(shown, key = { _, o -> o.id }) { i, o ->
            val a = remember { Anchor() }
            GroupLine(
                i == 0,
                i == shown.lastIndex,
                Modifier.anchor(a),
                {
                    if (selecting) {
                        if (!picked.remove(o.id)) picked += o.id
                    } else tray.open(a.rect) { DataTray(kind, o, load) }
                },
            ) {
                if (selecting)
                    CheckMark(o.id in picked, color = c.primary, tick = c.onPrimary, size = 23.dp)
                if (kind == DataKind.Labels)
                    Dot(MLabel(color = o.str("color")).tint(), size = 12.dp)
                Lines(o.name, subtitle(kind, o))
                if ("recipeCount" in o)
                    Text(
                        Quantities.number(o.int("recipeCount").toDouble(), 0),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                    )
            }
        }
    }
}

private fun subtitle(k: DataKind, o: JsonObject): String? =
    when (k) {
        DataKind.Foods ->
            listOfNotNull(
                    (o["label"] as? JsonObject)?.name,
                    o.list("aliases").joinToString(comma) { it.name }.takeIf { it.isNotEmpty() },
                )
                .joinToString(" · ")
        DataKind.Units ->
            listOfNotNull(o.strOrNull("abbreviation"), o.strOrNull("pluralName"))
                .joinToString(" · ")
        else -> null
    }

private fun preview(names: List<String>) = names.listed(6, R.plurals.recipe_list_and_more)

private fun changed(app: MealieApp, kind: DataKind, load: Load<List<JsonObject>>) {
    load.reload()
    if (kind == DataKind.Units || kind == DataKind.Foods || kind == DataKind.Labels)
        app.store.touchShopping()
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
    val s = kind.seed.takeIf { seed }
    when {
        e != null && e.isNotEmpty() ->
            Confirm(
                pluralStringResource(R.plurals.data_unused_title, e.size, e.size),
                pluralStringResource(
                    R.plurals.data_unused_text,
                    e.size,
                    e.size,
                    preview(e.map { it.name }).text(),
                ),
                stringResource(R.string.action_delete),
                back = { empty = null },
            ) {
                e.forEach { app.api.call("DELETE", "${kind.path}/${it.id}") }
                tray.close()
                changed(app, kind, load)
                app.store.say(plural(R.plurals.data_unused_done, e.size))
            }
        s != null ->
            Confirm(
                stringResource(R.string.seed_title),
                load.value
                    ?.size
                    ?.takeIf { it > 0 }
                    ?.let { pluralStringResource(R.plurals.seed_doubles, it, it) }
                    ?.let { stringResource(R.string.join_sentences, stringResource(s.text), it) }
                    ?: stringResource(s.text),
                stringResource(R.string.seed_action),
                danger = false,
                back = { seed = false },
            ) {
                app.api.callLong(
                    "POST",
                    "groups/seeders/${s.path}",
                    json("locale" to Language.forServer()),
                )
                tray.close()
                changed(app, kind, load)
                app.store.say(s.done)
            }
        else ->
            Column(Modifier.padding(24.dp)) {
                MenuRow(Ic.ListChecks, stringResource(R.string.data_select_many)) {
                    tray.close()
                    select()
                }
                if (
                    kind.unused &&
                        (kind.unusedSince == null || app.session.server supports kind.unusedSince)
                )
                    MenuRow(Ic.Eraser, stringResource(R.string.data_unused_delete), c.error) {
                        app.scope.launch {
                            runCatching { app.api.all("${kind.path}/empty") }
                                .onSuccess {
                                    if (it.isEmpty()) {
                                        tray.close()
                                        app.store.say(R.string.data_unused_none)
                                    } else empty = it
                                }
                                .onFailure(app.store::fail)
                        }
                    }
                if (kind.seed != null)
                    MenuRow(
                        Ic.Package,
                        stringResource(R.string.seed_row),
                        sub = stringResource(kind.seed.sub),
                    ) {
                        seed = true
                    }
            }
    }
}

@Composable
private fun LabelForAll(ids: List<String>, load: Load<List<JsonObject>>, done: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var labels by remember { mutableStateOf<List<JsonObject>?>(null) }
    LaunchedEffect(Unit) {
        runCatching { app.api.all("groups/labels") }
            .onSuccess { labels = it.sortedBy { l -> l.name.lowercase() } }
            .onFailure(app.store::fail)
    }
    Choose(
        pluralStringResource(R.plurals.data_label_for, ids.size, ids.size),
        labels,
        { false },
        { it.name },
        none = stringResource(R.string.data_label_clear),
    ) { l ->
        tray.close()
        app.scope.launch {
            runCatching {
                    load.value
                        .orEmpty()
                        .filter { it.id in ids }
                        .forEach {
                            app.api.call("PUT", "foods/${it.id}", it.with("labelId" to l?.id))
                        }
                }
                .onSuccess {
                    app.store.say(plural(R.plurals.data_changed, ids.size))
                    done()
                }
                .onFailure(app.store::fail)
            changed(app, DataKind.Foods, load)
        }
    }
}

private enum class DataPage {
    Main,
    Label,
    Merge,
    Sure,
    Other,
    Standard,
}

private val Standards =
    listOf(
        "gram" to R.string.unit_gram,
        "kilogram" to R.string.unit_kilogram,
        "milliliter" to R.string.unit_milliliter,
        "liter" to R.string.unit_liter,
        "ounce" to R.string.unit_ounce,
        "pound" to R.string.unit_pound,
        "fluid_ounce" to R.string.unit_fluid_ounce,
        "cup" to R.string.unit_cup,
    )

/** Ein Eintrag mit all seinen Angaben. [o] ist null, wenn er neu ist. */
@Composable
internal fun DataTray(kind: DataKind, o: JsonObject?, load: Load<List<JsonObject>>) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val user by app.store.user.collectAsStateWithLifecycle()
    val can = user?.canOrganize == true
    var d by remember {
        mutableStateOf(
            o
                ?: when (kind) {
                    DataKind.Units -> json("name" to "", "fraction" to true)
                    DataKind.Labels -> json("name" to "", "color" to LabelColors.first())
                    else -> json("name" to "")
                }
        )
    }
    var page by remember { mutableStateOf(DataPage.Main) }
    var into by remember { mutableStateOf<JsonObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var labels by remember { mutableStateOf<List<JsonObject>?>(null) }
    var alias by remember { mutableStateOf("") }
    if (kind == DataKind.Foods)
        LaunchedEffect(Unit) {
            runCatching { app.api.all("groups/labels") }
                .onSuccess { labels = it.sortedBy { l -> l.name.lowercase() } }
        }
    val taken = load.value.orEmpty().any { it.id != o?.id && it.name.equals(d.name.trim(), true) }
    val house = user?.householdSlug.orEmpty()
    val homeKey =
        if (kind == DataKind.Tools) "householdsWithTool" else "householdsWithIngredientFood"
    fun set(vararg p: Pair<String, Any?>) {
        d = d.with(*p)
    }
    fun addAlias() {
        if (alias.isNotBlank()) {
            set("aliases" to d.list("aliases") + json("name" to alias.trim()))
            alias = ""
        }
    }
    fun save() {
        if (busy || d.name.isBlank() || taken) return
        addAlias()
        busy = true
        val body = d.with("name" to d.name.trim())
        app.scope.launch {
            runCatching {
                    if (o == null) app.api.call("POST", kind.path, body)
                    else app.api.call("PUT", "${kind.path}/${o.id}", body)
                }
                .onSuccess {
                    tray.close()
                    changed(app, kind, load)
                }
                .onFailure(app.store::fail)
            busy = false
        }
    }

    TrayPages(page, { if (it == DataPage.Main) 0 else if (it == DataPage.Sure) 2 else 1 }) { p ->
        when (p) {
            DataPage.Main ->
                Column(
                    Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
                    Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        stringResource(if (o == null) kind.article else kind.one),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    if (kind != DataKind.Foods && kind != DataKind.Units)
                        Field(
                            d.name,
                            { set("name" to it) },
                            stringResource(kind.hint),
                            keyboard =
                                KeyboardOptions(
                                    KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Done,
                                ),
                            actions = KeyboardActions(onDone = { save() }),
                        )
                    else
                        Group {
                            TextRow(
                                stringResource(R.string.word_name),
                                d.name,
                                { set("name" to it) },
                                hint = stringResource(kind.hint),
                                divider = true,
                            )
                            TextRow(
                                stringResource(R.string.data_plural),
                                d.str("pluralName"),
                                { set("pluralName" to it.ifBlank { null }) },
                                divider = true,
                            )
                            if (kind == DataKind.Units)
                                Row(Modifier, Arrangement.spacedBy(16.dp), Alignment.Bottom) {
                                    TextRow(
                                        stringResource(R.string.data_abbreviation),
                                        d.str("abbreviation"),
                                        { set("abbreviation" to it) },
                                        Modifier.weight(1f),
                                        stringResource(R.string.data_abbreviation_hint),
                                        divider = true,
                                    )
                                    TextRow(
                                        stringResource(R.string.data_abbreviation_plural),
                                        d.str("pluralAbbreviation"),
                                        { set("pluralAbbreviation" to it) },
                                        Modifier.weight(1f),
                                        divider = true,
                                    )
                                }
                            TextRow(
                                stringResource(R.string.word_description),
                                d.str("description"),
                                { set("description" to it) },
                                singleLine = false,
                                divider = true,
                            )
                            if (kind == DataKind.Foods) {
                                MenuRow(
                                    null,
                                    stringResource(R.string.data_shopping_label),
                                    value =
                                        labels?.firstOrNull { it.id == d.str("labelId") }?.name
                                            ?: stringResource(R.string.data_label_none),
                                    chevron = true,
                                    divider = true,
                                ) {
                                    page = DataPage.Label
                                }
                                SwitchRow(
                                    stringResource(R.string.data_on_hand),
                                    house in d.strings(homeKey),
                                    sub = stringResource(R.string.data_on_hand_sub),
                                ) { on ->
                                    set(
                                        homeKey to
                                            d.strings(homeKey).filter { it != house } +
                                                listOfNotNull(house.takeIf { on })
                                    )
                                }
                            } else {
                                SwitchRow(
                                    stringResource(R.string.data_use_abbreviation),
                                    d.flag("useAbbreviation"),
                                    divider = true,
                                ) {
                                    set("useAbbreviation" to it)
                                }
                                SwitchRow(
                                    stringResource(R.string.data_fraction),
                                    d.flag("fraction"),
                                    sub = stringResource(R.string.data_fraction_sub),
                                    divider = true,
                                ) {
                                    set("fraction" to it)
                                }
                                if (app.session.server supports Feature.StandardUnits)
                                    MenuRow(
                                        null,
                                        stringResource(R.string.data_standard),
                                        sub = stringResource(R.string.data_standard_sub),
                                        value =
                                            if (d.strOrNull("standardUnit") == null)
                                                stringResource(R.string.data_standard_unset)
                                            else
                                                stringResource(
                                                    R.string.data_standard_value,
                                                    Quantities.format(
                                                        d.number("standardQuantity"),
                                                        false,
                                                    ),
                                                    Standards.firstOrNull {
                                                            it.first == d.str("standardUnit")
                                                        }
                                                        ?.let { stringResource(it.second) }
                                                        ?: d.str("standardUnit"),
                                                ),
                                        chevron = true,
                                    ) {
                                        page = DataPage.Standard
                                    }
                            }
                        }
                    if (taken)
                        Text(
                            stringResource(R.string.data_taken),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.error,
                        )
                    if (kind == DataKind.Labels)
                        ColorDots(o?.str("color").orEmpty(), d.str("color")) { set("color" to it) }
                    if (kind == DataKind.Tools)
                        Group {
                            SwitchRow(
                                stringResource(R.string.data_have_tool),
                                house in d.strings(homeKey),
                            ) { on ->
                                set(
                                    homeKey to
                                        d.strings(homeKey).filter { it != house } +
                                            listOfNotNull(house.takeIf { on })
                                )
                            }
                        }
                    if (kind == DataKind.Foods || kind == DataKind.Units) {
                        Label(stringResource(R.string.data_aliases))
                        val al = d.list("aliases")
                        if (al.isNotEmpty())
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                al.forEachIndexed { i, x ->
                                    key(i, x.name) {
                                        Chip(x.name, true, icon = Ic.X) {
                                            set("aliases" to al.filterIndexed { j, _ -> j != i })
                                        }
                                    }
                                }
                            }
                        Field(
                            alias,
                            { alias = it },
                            stringResource(R.string.data_alias_hint),
                            keyboard = KeyboardOptions(imeAction = ImeAction.Done),
                            actions = KeyboardActions(onDone = { addAlias() }),
                            trailing =
                                if (alias.isBlank()) null
                                else {
                                    {
                                        Icon(
                                            Ic.Plus,
                                            stringResource(R.string.data_alias_add),
                                            pressIcon { addAlias() }.size(20.dp),
                                            c.primary,
                                        )
                                    }
                                },
                        )
                    }
                    if (
                        kind == DataKind.Foods && app.session.server supports Feature.Substitutions
                    ) {
                        val subs = d.list("substitutions")
                        Label(stringResource(R.string.data_substitutes))
                        Group {
                            subs.forEachIndexed { i, x ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextRow(
                                        (x["substituteFood"] as? JsonObject)?.name
                                            ?: stringResource(R.string.data_food),
                                        x.str("note"),
                                        { t ->
                                            set(
                                                "substitutions" to
                                                    subs.mapIndexed { j, y ->
                                                        if (i == j) y.with("note" to t) else y
                                                    }
                                            )
                                        },
                                        Modifier.weight(1f),
                                        stringResource(R.string.data_substitute_note),
                                        divider = true,
                                    )
                                    Icon(
                                        Ic.X,
                                        stringResource(R.string.action_remove),
                                        pressIcon {
                                                set(
                                                    "substitutions" to
                                                        subs.filterIndexed { j, _ -> j != i }
                                                )
                                            }
                                            .size(18.dp),
                                        c.onSurfaceVariant,
                                    )
                                }
                            }
                            MenuRow(Ic.Plus, stringResource(R.string.data_substitute), c.primary) {
                                page = DataPage.Other
                            }
                        }
                    }
                    if (can)
                        PillButton(
                            if (o == null) stringResource(R.string.data_create)
                            else stringResource(R.string.action_save),
                            Modifier.fillMaxWidth(),
                            enabled =
                                d.name.isNotBlank() &&
                                    !taken &&
                                    (o == null || d != o || alias.isNotBlank()),
                            loading = busy,
                        ) {
                            save()
                        }
                    if (o != null)
                        Column {
                            if (kind.filter != null && o.int("recipeCount") > 0)
                                MenuRow(
                                    Ic.BookOpen,
                                    pluralStringResource(
                                        R.plurals.data_see_recipes,
                                        o.int("recipeCount"),
                                        o.int("recipeCount"),
                                    ),
                                    chevron = true,
                                ) {
                                    tray.close()
                                    nav.go(
                                        Route.Panel(
                                            Route.Sub.Recipes,
                                            "${kind.filter} IN [\"${o.id}\"]",
                                            o.name,
                                        )
                                    )
                                }
                            if (can) {
                                if (
                                    kind.mergeSince == null ||
                                        app.session.server supports kind.mergeSince
                                )
                                    MenuRow(
                                        Ic.Merge,
                                        stringResource(R.string.data_merge_with),
                                        chevron = true,
                                    ) {
                                        page = DataPage.Merge
                                    }
                                MenuRow(Ic.Trash, stringResource(R.string.action_delete), c.error) {
                                    into = null
                                    page = DataPage.Sure
                                }
                            }
                        }
                }
            DataPage.Label ->
                Choose(
                    stringResource(R.string.data_assign_title),
                    labels,
                    { it.id == d.str("labelId") },
                    { it.name },
                    none = stringResource(R.string.data_label_none),
                    onBack = { page = DataPage.Main },
                ) {
                    set("labelId" to it?.id)
                    page = DataPage.Main
                }
            DataPage.Other ->
                Choose(
                    stringResource(R.string.data_substitute),
                    load.value?.filter { it.id != o?.id },
                    { x -> d.list("substitutions").any { it.str("substituteFoodId") == x.id } },
                    { it.name },
                    matches = ::partMatches,
                    onBack = { page = DataPage.Main },
                ) { x ->
                    if (
                        x != null &&
                            d.list("substitutions").none { it.str("substituteFoodId") == x.id }
                    )
                        set(
                            "substitutions" to
                                d.list("substitutions") +
                                    json(
                                        "substituteFoodId" to x.id,
                                        "note" to "",
                                        "substituteFood" to json("id" to x.id, "name" to x.name),
                                    )
                        )
                    page = DataPage.Main
                }
            DataPage.Merge ->
                Choose(
                    stringResource(R.string.data_merge),
                    load.value?.filter { it.id != o?.id },
                    { false },
                    { it.name },
                    matches = ::partMatches,
                    onBack = { page = DataPage.Main },
                ) {
                    into = it
                    if (it != null) page = DataPage.Sure
                }
            DataPage.Sure -> {
                val t = into
                if (o != null)
                    Confirm(
                        if (t != null) stringResource(R.string.data_merge_title)
                        else stringResource(R.string.data_delete_title, o.name),
                        if (t != null) stringResource(R.string.data_merge_text, o.name, t.name)
                        else stringResource(kind.stays),
                        if (t != null) stringResource(R.string.data_merge)
                        else stringResource(R.string.action_delete),
                        back = { page = DataPage.Main },
                    ) {
                        if (t != null)
                            app.api.call(
                                kind.mergeBy,
                                "${kind.path}/merge",
                                json(kind.from to o.id, kind.to to t.id),
                            )
                        else app.api.call("DELETE", "${kind.path}/${o.id}")
                        tray.close()
                        changed(app, kind, load)
                    }
            }
            DataPage.Standard ->
                Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
                    var amount by remember {
                        mutableStateOf(Quantities.format(d.number("standardQuantity"), false))
                    }
                    BackTitle(stringResource(R.string.data_standard)) { page = DataPage.Main }
                    Hint(
                        stringResource(
                            R.string.data_standard_of,
                            d.name.ifBlank { stringResource(R.string.data_unit) },
                        )
                    )
                    Field(
                        amount,
                        {
                            amount = it
                            val n = Quantities.parse(it)
                            set("standardQuantity" to n)
                        },
                        stringResource(R.string.data_standard_hint),
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Standards.forEach { (k, l) ->
                            Chip(stringResource(l), d.str("standardUnit") == k) {
                                set("standardUnit" to if (d.str("standardUnit") == k) null else k)
                            }
                        }
                    }
                    PillButton(stringResource(R.string.data_done), Modifier.fillMaxWidth()) {
                        page = DataPage.Main
                    }
                }
        }
    }
}
