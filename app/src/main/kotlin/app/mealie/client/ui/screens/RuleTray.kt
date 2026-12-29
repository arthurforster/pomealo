package app.mealie.client.ui.screens

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Durations
import app.mealie.client.data.Quantities
import app.mealie.client.data.Rule
import app.mealie.client.data.RuleField
import app.mealie.client.data.RuleField.Kind
import app.mealie.client.data.attempt
import app.mealie.client.data.id
import app.mealie.client.data.resolve
import app.mealie.client.data.typed
import app.mealie.client.data.typedDate
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.theme.Ic
import java.time.LocalDate
import kotlinx.serialization.json.JsonObject

/** Builds one condition: first the field, then how to compare it and with what. */
@Composable
internal fun RuleTray(start: Rule?, onDone: (Rule) -> Unit) {
    val tray = LocalTray.current
    var field by remember { mutableStateOf(start?.field) }
    TrayPages(field, { if (it == null) 0 else 1 }) { shown ->
        if (shown == null)
            Column(Modifier.padding(24.dp)) {
                TrayTitle(stringResource(R.string.filter_add))
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                    RuleField.entries.forEach { option ->
                        MenuRow(null, stringResource(option.label), chevron = true) {
                            field = option
                        }
                    }
                }
            }
        else
            Condition(
                shown,
                start?.takeIf { it.field == shown },
                onBack = if (start == null) ({ field = null }) else null,
            ) {
                onDone(it)
                tray.close()
            }
    }
}

@Composable
private fun Condition(
    field: RuleField,
    old: Rule?,
    onBack: (() -> Unit)?,
    onDone: (Rule) -> Unit,
) {
    val kind = field.kind
    var op by
        remember(field) {
            mutableStateOf(old?.op?.takeIf { it in kind.ops } ?: kind.ops[0])
        }
    val picked =
        remember(field) {
            mutableStateListOf<String>().apply {
                if (kind == Kind.Pick) addAll(old?.values.orEmpty())
            }
        }
    val resources = LocalResources.current
    var text by remember(field) { mutableStateOf(startText(kind, old, resources)) }
    // "Is empty" and "is not empty" need nothing to compare with.
    val bare = op == "IS" || op == "IS NOT"
    val values: List<String>? =
        when {
            bare -> emptyList()
            kind == Kind.Pick -> picked.toList().ifEmpty { null }
            else -> typedValue(kind, text)?.let(::listOf)
        }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        if (onBack != null) BackTitle(stringResource(field.label), onBack)
        else TrayTitle(stringResource(field.label))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            kind.ops.forEach { option ->
                Chip(stringResource(field.op(option)), option == op) { op = option }
            }
        }
        if (kind == Kind.Pick) PickMany(field, picked)
        else if (!bare) ValueField(kind, text) { text = it }
        PillButton(
            stringResource(R.string.action_apply),
            Modifier.fillMaxWidth(),
            enabled = values != null,
        ) {
            onDone(
                Rule(
                    field.key,
                    op,
                    values!!,
                    kind == Kind.Pick,
                    quoted = kind == Kind.Pick || kind == Kind.Date,
                )
            )
        }
    }
}

/** What the input shows at first: the old value, or a sensible one to start from. */
private fun startText(kind: Kind, old: Rule?, resources: Resources): String {
    val value = old?.values?.firstOrNull().orEmpty()
    return when (kind) {
        Kind.Duration -> {
            val seconds = value.toDoubleOrNull()?.toLong()
            (Durations.label(seconds, null) ?: Durations.compact(1800)).resolve(resources)
        }
        Kind.Ago -> filterDays(value) ?: "30"
        Kind.Date -> (filterDate(value) ?: LocalDate.now()).typed()
        Kind.Number -> value.ifEmpty { "4" }
        Kind.Pick -> ""
    }
}

/** What was typed, the way Mealie wants it; null when it makes no sense. */
private fun typedValue(kind: Kind, text: String): String? =
    when (kind) {
        Kind.Number ->
            Quantities.parse(text)?.let { if (it % 1.0 == 0.0) "${it.toLong()}" else "$it" }
        Kind.Duration -> Durations.parse(text)?.toString()
        Kind.Ago -> Quantities.parse(text)?.let { "\$NOW-${it.toInt()}d" }
        else -> typedDate(text)?.toString()
    }

@Composable
private fun ColumnScope.ValueField(kind: Kind, text: String, onText: (String) -> Unit) {
    val numeric = kind == Kind.Number || kind == Kind.Ago
    Field(
        text,
        onText,
        "",
        keyboard =
            KeyboardOptions(
                keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text
            ),
    )
    Hint(
        when (kind) {
            Kind.Number -> stringResource(R.string.filter_hint_stars)
            Kind.Duration -> stringResource(R.string.filter_hint_time)
            Kind.Ago -> stringResource(R.string.filter_hint_days)
            else -> stringResource(R.string.filter_hint_date, LocalDate.of(2026, 12, 24).typed())
        }
    )
}

/** Tick list of everything [field] can be; what was picked at the start comes first. */
@Composable
private fun ColumnScope.PickMany(field: RuleField, picked: SnapshotStateList<String>) {
    val app = LocalApp.current
    var options by remember(field) { mutableStateOf<List<JsonObject>?>(null) }
    var search by remember(field) { mutableStateOf("") }
    val pickedAtStart = remember(field) { picked.toSet() }
    LaunchedEffect(field) {
        attempt { app.api.all(field.source) }
            .onSuccess { loaded ->
                options =
                    loaded.sortedWith(
                        compareBy({ it.id !in pickedAtStart }, { it.title.lowercase() })
                    )
            }
            .onFailure {
                app.store.fail(it)
                options = emptyList()
            }
    }
    val all = options
    if (all == null)
        Box(Modifier.fillMaxWidth().padding(20.dp), Alignment.Center) {
            Spinner(Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
        }
    else {
        if (all.size > 9)
            Field(
                search,
                { search = it },
                stringResource(R.string.action_search),
                icon = Ic.Search,
            )
        val shown = all.filter { search.isBlank() || it.title.contains(search.trim(), true) }
        LazyColumn(Modifier.heightIn(max = 300.dp)) {
            items(shown, key = { it.id }) { option ->
                TickRow(option.title, option.id in picked) {
                    if (!picked.remove(option.id)) picked += option.id
                }
            }
        }
        if (all.isEmpty()) Hint(stringResource(R.string.choose_nothing_yet))
    }
}
