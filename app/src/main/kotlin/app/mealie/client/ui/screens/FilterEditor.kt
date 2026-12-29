package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.ApiException
import app.mealie.client.data.Durations
import app.mealie.client.data.Quantities
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.Rule
import app.mealie.client.data.RuleField.Kind
import app.mealie.client.data.Rules
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.comma
import app.mealie.client.data.id
import app.mealie.client.data.name
import app.mealie.client.data.plain
import app.mealie.client.data.plural
import app.mealie.client.data.str
import app.mealie.client.data.txt
import app.mealie.client.data.written
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.divider
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject

/** A filter being edited: as single conditions or, once it gets tricky, as text. */
class FilterState(start: String) {
    val rules = mutableStateListOf<Rule>()
    var text by mutableStateOf(start)
    var raw by mutableStateOf(false)
    val value
        get() = if (raw) text.trim() else Rules.text(rules)

    init {
        val parsed = Rules.parse(start)
        if (parsed != null) rules += parsed else raw = start.isNotBlank()
    }

    fun asText() {
        text = Rules.text(rules)
        raw = true
    }

    /** Only works if the text can be taken apart. */
    fun asRules(): Boolean {
        val parsed = Rules.parse(text) ?: return false
        rules.clear()
        rules += parsed
        raw = false
        return true
    }
}

internal val JsonObject.title
    get() = str("fullName").ifBlank { name.ifBlank { str("username") } }

/** The number of days in a relative date such as `$NOW-30d`. */
internal fun filterDays(value: String): String? = Regex("""\d+""").find(value)?.value

/** The date at the start of a filter value, which may carry a time as well. */
internal fun filterDate(value: String): LocalDate? = runCatching {
    LocalDate.parse(value.take(10))
}
    .getOrNull()

/** The condition as a short sentence, such as "at least 4 stars". [names] maps ids to names. */
internal fun Rule.words(names: Map<String, String>): Txt {
    val field = field ?: return plain("$attr $op ${values.joinToString()}")
    if (empty) return txt(field.op(op))
    val value = values.firstOrNull().orEmpty()
    return when (field.kind) {
        Kind.Pick -> txt(field.line(op), values.joinToString(comma) { names[it] ?: "…" })
        Kind.Number -> txt(field.line(op), value.toDoubleOrNull()?.let(::stars) ?: value)
        Kind.Duration ->
            txt(
                field.line(op),
                Durations.label(value.toDoubleOrNull()?.toLong(), null) ?: value,
            )
        Kind.Ago -> {
            val days = filterDays(value)?.toIntOrNull()
            when {
                days == null -> plain("$attr $op $value")
                op == ">=" -> plural(R.plurals.filter_line_in_last, days)
                else -> plural(R.plurals.filter_line_longer_ago, days)
            }
        }
        Kind.Date -> txt(field.line(op), filterDate(value)?.written() ?: value)
    }
}

private fun stars(count: Double): Txt =
    Txt.Plural(
        R.plurals.filter_stars,
        Quantities.pluralCount(count),
        listOf(Quantities.number(count, 1)),
    )

/** Conditions for recipes and, live below them, how many recipes match right now. */
@Composable
fun FilterEditor(state: FilterState) {
    val app = LocalApp.current
    // Names of categories, tags and so on; the conditions only hold their ids.
    val names = remember { mutableStateMapOf<String, String>() }
    val sources = state.rules.mapNotNull { it.field?.source }.distinct().sorted()
    LaunchedEffect(sources.joinToString()) {
        sources
            .filter { it.isNotEmpty() }
            .forEach { source ->
                attempt { app.api.all(source) }
                    .onSuccess { all -> all.forEach { names[it.id] = it.title } }
            }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.raw)
            Field(
                state.text,
                { state.text = it },
                "rating >= 4 AND …",
                singleLine = false,
                minLines = 3,
                maxLines = 10,
                keyboard =
                    KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
            )
        else RuleList(state.rules, names)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            MatchCount(state.value, Modifier.weight(1f))
            Text(
                if (state.raw) stringResource(R.string.filter_as_rules)
                else stringResource(R.string.filter_as_text),
                pressIcon {
                        if (!state.raw) state.asText()
                        else if (!state.asRules()) app.store.say(R.string.filter_not_splittable)
                    }
                    .padding(vertical = 6.dp),
                MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun RuleList(rules: MutableList<Rule>, names: Map<String, String>) = Group {
    val tray = LocalTray.current
    rules.forEachIndexed { i, rule ->
        RuleRow(rule, i == 0, names, { rules[i] = it }) { rules.removeAt(i) }
    }
    val anchor = remember { Anchor() }
    MenuRow(
        Ic.Plus,
        stringResource(R.string.filter_add),
        MaterialTheme.colorScheme.primary,
        modifier = Modifier.anchor(anchor),
    ) {
        tray.open(anchor.rect) { RuleTray(null) { rules += it } }
    }
}

@Composable
private fun RuleRow(
    rule: Rule,
    first: Boolean,
    names: Map<String, String>,
    onChange: (Rule) -> Unit,
    onRemove: () -> Unit,
) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val anchor = remember { Anchor() }
    Row(
        Modifier.anchor(anchor)
            .fillMaxWidth()
            .divider(true, 0.dp, 0.dp)
            .pressable(scale = 0.985f) {
                if (rule.field != null)
                    tray.open(anchor.rect) {
                        RuleTray(rule) { new ->
                            // Its place in the filter stays: and/or as well as the brackets.
                            onChange(new.copy(or = rule.or, left = rule.left, right = rule.right))
                        }
                    }
            }
            .padding(vertical = 11.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        if (!first)
            Chip(
                if (rule.or) stringResource(R.string.filter_or)
                else stringResource(R.string.filter_and),
                false,
            ) {
                onChange(rule.copy(or = !rule.or))
            }
        Column(Modifier.weight(1f)) {
            Text(
                rule.left +
                    stringResource(rule.field?.label ?: R.string.filter_custom) +
                    rule.right,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                rule.words(names).text(),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
            )
        }
        Icon(
            Ic.X,
            stringResource(R.string.filter_remove),
            pressIcon(onRemove).size(18.dp),
            c.onSurfaceVariant,
        )
    }
}

/** Asks Mealie how many recipes [filter] matches, or shows that Mealie does not understand it. */
@Composable
private fun MatchCount(filter: String, modifier: Modifier) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    var count by remember { mutableStateOf<Int?>(null) }
    var invalid by remember { mutableStateOf(false) }
    LaunchedEffect(filter) {
        delay(350)
        attempt { app.api.recipes(RecipeQuery(where = filter.ifEmpty { null }), 1, 1).total }
            .onSuccess {
                count = it
                invalid = false
            }
            .onFailure {
                count = null
                invalid = it is ApiException && it.code in 400..499
            }
    }
    Text(
        when (val found = count) {
            null -> if (invalid) stringResource(R.string.filter_bad) else " "
            else ->
                pluralStringResource(
                    if (filter.isEmpty()) R.plurals.filter_matches_all
                    else R.plurals.filter_matches,
                    found,
                    found,
                )
        },
        modifier,
        if (invalid) c.error else c.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}
