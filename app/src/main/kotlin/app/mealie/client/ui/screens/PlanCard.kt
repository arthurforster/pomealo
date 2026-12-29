package app.mealie.client.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.MealieApi
import app.mealie.client.data.PlanEntry
import app.mealie.client.data.Quantities
import app.mealie.client.ui.components.DishImage
import app.mealie.client.ui.shared
import app.mealie.client.ui.theme.Ic

/**
 * Photo, meal and name. Without [menu] the card is the one in the air: it looks the same, so that
 * it fits its row exactly when it lands. The recipe page grows out of the photo if it is the
 * [source]; only one card per entry may be that at any time.
 */
@Composable
internal fun PlanCard(entry: PlanEntry, menu: Modifier?, source: Boolean = menu != null) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        val recipe = entry.recipe
        if (recipe != null)
            Box(
                (if (source) Modifier.shared("img-plan${entry.id}-${recipe.id}") else Modifier)
                    .size(60.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                DishImage(
                    recipe.id,
                    recipe.image,
                    Modifier.fillMaxSize(),
                    MealieApi.ImageSize.Card,
                    recipe.name,
                )
            }
        else
            Box(
                Modifier.size(60.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.surfaceContainerHigh),
                Alignment.Center,
            ) {
                Icon(Ic.Utensils, null, Modifier.size(24.dp), c.onSurfaceVariant)
            }
        PlanCardText(entry, Modifier.weight(1f))
        Box((menu ?: Modifier).size(40.dp), Alignment.Center) {
            Icon(
                Ic.Ellipsis,
                stringResource(R.string.plan_options),
                Modifier.size(20.dp),
                c.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlanCardText(entry: PlanEntry, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val recipe = entry.recipe
    Column(modifier) {
        Text(
            stringResource(entry.entryType.label),
            style = MaterialTheme.typography.labelMedium,
            color = c.onSurfaceVariant,
        )
        Text(
            recipe?.name ?: entry.title.ifBlank { entry.text },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val more =
            when {
                recipe != null && entry.recipeScale != 1.0 ->
                    stringResource(R.string.plan_scaled, Quantities.format(entry.recipeScale))
                recipe == null && entry.title.isNotBlank() && entry.text.isNotBlank() -> entry.text
                else -> null
            }
        if (more != null)
            Text(
                more,
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
    }
}
