package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.str
import app.mealie.client.data.supports
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.theme.Ic

@Composable
internal fun NameRows(draft: DataDraft) {
    val entry = draft.entry
    TextRow(
        stringResource(R.string.word_name),
        entry.name,
        { draft.set("name" to it) },
        hint = stringResource(draft.kind.hint),
        divider = true,
    )
    TextRow(
        stringResource(R.string.data_plural),
        entry.str("pluralName"),
        { draft.set("pluralName" to it.ifBlank { null }) },
        divider = true,
    )
    if (draft.kind == DataKind.Units)
        Row(Modifier, Arrangement.spacedBy(16.dp), Alignment.Bottom) {
            TextRow(
                stringResource(R.string.data_abbreviation),
                entry.str("abbreviation"),
                { draft.set("abbreviation" to it) },
                Modifier.weight(1f),
                stringResource(R.string.data_abbreviation_hint),
                divider = true,
            )
            TextRow(
                stringResource(R.string.data_abbreviation_plural),
                entry.str("pluralAbbreviation"),
                { draft.set("pluralAbbreviation" to it) },
                Modifier.weight(1f),
                divider = true,
            )
        }
    TextRow(
        stringResource(R.string.word_description),
        entry.str("description"),
        { draft.set("description" to it) },
        singleLine = false,
        divider = true,
    )
}

@Composable
internal fun FoodRows(draft: DataDraft, household: String, open: (DataPage) -> Unit) {
    val label = draft.labels?.firstOrNull { it.id == draft.entry.str("labelId") }
    MenuRow(
        null,
        stringResource(R.string.data_shopping_label),
        value = label?.name ?: stringResource(R.string.data_label_none),
        chevron = true,
        divider = true,
    ) {
        open(DataPage.Label)
    }
    SwitchRow(
        stringResource(R.string.data_on_hand),
        draft.isAt(household),
        sub = stringResource(R.string.data_on_hand_sub),
    ) {
        draft.setAt(household, it)
    }
}

@Composable
internal fun UnitRows(draft: DataDraft, open: (DataPage) -> Unit) {
    val app = LocalApp.current
    SwitchRow(
        stringResource(R.string.data_use_abbreviation),
        draft.entry.flag("useAbbreviation"),
        divider = true,
    ) {
        draft.set("useAbbreviation" to it)
    }
    SwitchRow(
        stringResource(R.string.data_fraction),
        draft.entry.flag("fraction"),
        sub = stringResource(R.string.data_fraction_sub),
        divider = true,
    ) {
        draft.set("fraction" to it)
    }
    if (app.session.server supports Feature.StandardUnits)
        MenuRow(
            null,
            stringResource(R.string.data_standard),
            sub = stringResource(R.string.data_standard_sub),
            value = standardValue(draft.entry),
            chevron = true,
        ) {
            open(DataPage.Standard)
        }
}

@Composable
internal fun Aliases(draft: DataDraft) {
    Label(stringResource(R.string.data_aliases))
    val aliases = draft.entry.list("aliases")
    if (aliases.isNotEmpty())
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            aliases.forEachIndexed { i, alias ->
                key(i, alias.name) {
                    Chip(alias.name, true, icon = Ic.X) {
                        draft.set("aliases" to aliases.filterIndexed { j, _ -> j != i })
                    }
                }
            }
        }
    val add: @Composable RowScope.() -> Unit = {
        Icon(
            Ic.Plus,
            stringResource(R.string.data_alias_add),
            pressIcon { draft.addAlias() }.size(20.dp),
            MaterialTheme.colorScheme.primary,
        )
    }
    Field(
        draft.alias,
        { draft.alias = it },
        stringResource(R.string.data_alias_hint),
        keyboard = KeyboardOptions(imeAction = ImeAction.Done),
        actions = KeyboardActions(onDone = { draft.addAlias() }),
        trailing = add.takeIf { draft.alias.isNotBlank() },
    )
}

/** What can take the place of this food, each with a note. */
@Composable
internal fun Substitutes(draft: DataDraft, open: (DataPage) -> Unit) {
    val c = MaterialTheme.colorScheme
    val substitutes = draft.entry.list("substitutions")
    Label(stringResource(R.string.data_substitutes))
    Group {
        substitutes.forEachIndexed { i, substitute ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextRow(
                    substitute.obj("substituteFood")?.name ?: stringResource(R.string.data_food),
                    substitute.str("note"),
                    { note ->
                        val changed = substitutes.toMutableList()
                        changed[i] = substitute.with("note" to note)
                        draft.set("substitutions" to changed)
                    },
                    Modifier.weight(1f),
                    stringResource(R.string.data_substitute_note),
                    divider = true,
                )
                Icon(
                    Ic.X,
                    stringResource(R.string.action_remove),
                    pressIcon {
                            draft.set(
                                "substitutions" to substitutes.filterIndexed { j, _ -> j != i }
                            )
                        }
                        .size(18.dp),
                    c.onSurfaceVariant,
                )
            }
        }
        MenuRow(Ic.Plus, stringResource(R.string.data_substitute), c.primary) {
            open(DataPage.Substitute)
        }
    }
}
