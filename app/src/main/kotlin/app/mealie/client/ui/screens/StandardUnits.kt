package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Quantities
import app.mealie.client.data.name
import app.mealie.client.data.number
import app.mealie.client.data.str
import app.mealie.client.data.strOrNull
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import kotlinx.serialization.json.JsonObject

/** The units Mealie can convert between, by the names it uses for them. */
private val StandardUnits =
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

/** What one of this unit is in a standard unit, such as "250 millilitres". */
@Composable
internal fun standardValue(unit: JsonObject): String {
    val standard =
        unit.strOrNull("standardUnit") ?: return stringResource(R.string.data_standard_unset)
    val name = StandardUnits.firstOrNull { (key, _) -> key == standard }?.second
    return stringResource(
        R.string.data_standard_value,
        Quantities.format(unit.number("standardQuantity"), false),
        if (name != null) stringResource(name) else standard,
    )
}

/** How much of a standard unit one of this unit is. */
@Composable
internal fun StandardPage(draft: DataDraft, back: () -> Unit) {
    val unit = draft.entry
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        var amount by remember {
            mutableStateOf(Quantities.format(unit.number("standardQuantity"), false))
        }
        BackTitle(stringResource(R.string.data_standard), back)
        Hint(
            stringResource(
                R.string.data_standard_of,
                unit.name.ifBlank { stringResource(R.string.data_unit) },
            )
        )
        Field(
            amount,
            {
                amount = it
                draft.set("standardQuantity" to Quantities.parse(it))
            },
            stringResource(R.string.data_standard_hint),
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StandardUnits.forEach { (key, name) ->
                val chosen = unit.str("standardUnit") == key
                Chip(stringResource(name), chosen) {
                    draft.set("standardUnit" to if (chosen) null else key)
                }
            }
        }
        PillButton(stringResource(R.string.data_done), Modifier.fillMaxWidth(), onClick = back)
    }
}
