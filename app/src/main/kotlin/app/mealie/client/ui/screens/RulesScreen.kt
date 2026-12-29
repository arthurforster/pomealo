package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.MealType
import app.mealie.client.data.Rule
import app.mealie.client.data.Rules
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.label
import app.mealie.client.data.plain
import app.mealie.client.data.str
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SaveButton
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.components.text
import app.mealie.client.ui.theme.Ic
import java.time.DayOfWeek
import kotlinx.serialization.json.JsonObject

/** How Mealie writes "any day" and "any meal". */
private const val ANY = "unset"

private fun dayLabel(day: String) =
    DayOfWeek.entries.firstOrNull { it.name.equals(day, true) }?.label()

private fun mealLabel(meal: String) =
    MealType.entries.firstOrNull { it.name.equals(meal, true) }?.label

/** "Monday, dinner" or "Every day, any meal". */
private fun whenLabel(day: String, meal: String) =
    txt(
        R.string.rules_when,
        dayLabel(day) ?: txt(R.string.rule_every_day),
        txt(mealLabel(meal) ?: R.string.rules_any_meal_inline),
    )

/** All conditions as one sentence. */
private fun List<Rule>.sentence(names: Map<String, String>): Txt =
    drop(1).fold(first().part(names)) { before, rule ->
        txt(if (rule.or) R.string.rules_or else R.string.rules_and, before, rule.part(names))
    }

private fun Rule.part(names: Map<String, String>) =
    field?.let { txt(R.string.rules_condition, txt(it.label), words(names)) } ?: words(names)

/** Rules the planner's dice keep to. */
@Composable
fun RulesScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val load = rememberLoad("rules") { all("households/mealplans/rules") }
    // The rules only hold ids, so the names come from wherever each kind is listed.
    val names = remember { mutableStateMapOf<String, String>() }
    val loaded = load.value
    LaunchedEffect(loaded) {
        val sources =
            loaded
                .orEmpty()
                .flatMap { Rules.parse(it.str("queryFilterString")).orEmpty() }
                .mapNotNull { it.field?.source }
                .filter { it.isNotEmpty() }
                .distinct()
        sources.forEach { source ->
            attempt { app.api.all(source) }
                .onSuccess { all -> all.forEach { names[it.id] = it.title } }
        }
    }
    LoadPage(
        stringResource(R.string.rules_title),
        load,
        actions = {
            RoundButton(Ic.Plus, stringResource(R.string.rules_new)) {
                nav.go(Route.Panel(Route.Sub.Rule))
            }
        },
    ) { rules ->
        if (rules.isEmpty())
            item("e") {
                Empty(
                    Ic.Dices,
                    stringResource(R.string.rules_empty),
                    stringResource(R.string.rules_empty_text),
                    action = stringResource(R.string.rules_create),
                ) {
                    nav.go(Route.Panel(Route.Sub.Rule))
                }
            }
        else
            item("h") {
                Hint(stringResource(R.string.rules_hint), Modifier.padding(bottom = 14.dp))
            }
        itemsIndexed(rules, key = { _, rule -> rule.id }) { i, rule ->
            GroupLine(
                i == 0,
                i == rules.lastIndex,
                onClick = { nav.go(Route.Panel(Route.Sub.Rule, rule.id)) },
            ) {
                Lines(
                    whenLabel(rule.str("day"), rule.str("entryType")).text(),
                    conditions(rule.str("queryFilterString"), names).text(),
                    maxSub = 3,
                )
                Icon(
                    Ic.ChevronRight,
                    null,
                    Modifier.size(17.dp),
                    MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

/** A filter in words, or as Mealie writes it if this app cannot read it. */
private fun conditions(filter: String, names: Map<String, String>): Txt {
    if (filter.isBlank()) return txt(R.string.rules_all_recipes)
    val rules = Rules.parse(filter)
    return if (rules.isNullOrEmpty()) plain(filter) else rules.sentence(names)
}

/** Creates a rule, or edits the one with this [id] unless it is empty. */
@Composable
fun RuleScreen(id: String) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val load =
        rememberLoad("rule-$id") {
            if (id.isEmpty()) json("day" to ANY, "entryType" to ANY, "queryFilterString" to "")
            else one("households/mealplans/rules/$id")
        }
    var saved by remember { mutableStateOf<JsonObject?>(null) }
    var day by remember { mutableStateOf(ANY) }
    var meal by remember { mutableStateOf(ANY) }
    var filter by remember { mutableStateOf<FilterState?>(null) }
    var busy by remember { mutableStateOf(false) }
    if (saved == null)
        load.value?.let {
            saved = it
            day = it.str("day").ifEmpty { ANY }
            meal = it.str("entryType").ifEmpty { ANY }
            filter = FilterState(it.str("queryFilterString"))
        }
    val before = saved
    val conditions = filter
    val dirty =
        before != null &&
            conditions != null &&
            (day != before.str("day") ||
                meal != before.str("entryType") ||
                conditions.value != before.str("queryFilterString"))
    val leave = leaveOrAsk(dirty)
    fun save(filterText: String) {
        val body = json("day" to day, "entryType" to meal, "queryFilterString" to filterText)
        app.scope.launchBusy({ busy = it }) {
            attempt {
                    if (id.isEmpty()) app.api.call("POST", "households/mealplans/rules", body)
                    else app.api.call("PUT", "households/mealplans/rules/$id", body)
                }
                .onSuccess { nav.back() }
                .onFailure(app.store::fail)
        }
    }
    LoadPage(
        if (id.isEmpty()) stringResource(R.string.rules_new)
        else stringResource(R.string.rule_title),
        load,
        onBack = leave,
        actions = {
            SaveButton(dirty && !conditions?.value.isNullOrBlank(), busy) {
                save(conditions!!.value)
            }
        },
    ) { _ ->
        if (conditions == null) return@LoadPage
        item("day") { DayChips(day) { day = it } }
        item("type") { MealChips(meal) { meal = it } }
        item("rules") {
            Caption(stringResource(R.string.rule_recipes), Modifier.padding(top = 14.dp))
            FilterEditor(conditions)
        }
        if (id.isNotEmpty()) item("del") { DeleteRule(id, whenLabel(day, meal)) }
    }
}

@Composable
private fun DayChips(day: String, onChange: (String) -> Unit) {
    Caption(stringResource(R.string.rule_day))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Chip(stringResource(R.string.rule_every_day), day == ANY) { onChange(ANY) }
        DayOfWeek.entries.forEach {
            val key = it.name.lowercase()
            Chip(it.label(), day == key) { onChange(key) }
        }
    }
}

@Composable
private fun MealChips(meal: String, onChange: (String) -> Unit) {
    Caption(stringResource(R.string.rule_meal), Modifier.padding(top = 14.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Chip(stringResource(R.string.rule_any_meal), meal == ANY) { onChange(ANY) }
        MealType.entries.forEach {
            val key = it.name.lowercase()
            Chip(stringResource(it.label), meal == key) { onChange(key) }
        }
    }
}

/** Deletes the rule for [occasion], such as "Monday, dinner". */
@Composable
private fun DeleteRule(id: String, occasion: Txt) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val anchor = remember { Anchor() }
    Group(Modifier.padding(top = 24.dp)) {
        MenuRow(
            Ic.Trash,
            stringResource(R.string.rule_delete),
            MaterialTheme.colorScheme.error,
            modifier = Modifier.anchor(anchor),
        ) {
            tray.confirm(
                anchor.rect,
                txt(R.string.rule_delete_title),
                txt(R.string.rule_delete_text, occasion),
                txt(R.string.action_delete),
            ) {
                app.api.call("DELETE", "households/mealplans/rules/$id")
                nav.back()
            }
        }
    }
}
