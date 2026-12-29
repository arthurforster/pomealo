package app.mealie.client.ui.screens

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Quantities
import app.mealie.client.data.Recipe
import app.mealie.client.ui.components.SectionTitle
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.NumberStyle
import app.mealie.client.ui.theme.divider

/** A nutrition value: the name of Mealie's field, its label and its unit. */
class Nutrient(val key: String, @param:StringRes val label: Int, @param:StringRes val unit: Int)

val NutrientFields =
    listOf(
        Nutrient("calories", R.string.nutrient_calories, R.string.nutrient_kcal),
        Nutrient("carbohydrateContent", R.string.nutrient_carbohydrates, R.string.nutrient_gram),
        Nutrient("sugarContent", R.string.nutrient_sugar, R.string.nutrient_gram),
        Nutrient("proteinContent", R.string.nutrient_protein, R.string.nutrient_gram),
        Nutrient("fatContent", R.string.nutrient_fat, R.string.nutrient_gram),
        Nutrient("saturatedFatContent", R.string.nutrient_saturated_fat, R.string.nutrient_gram),
        Nutrient(
            "unsaturatedFatContent",
            R.string.nutrient_unsaturated_fat,
            R.string.nutrient_gram,
        ),
        Nutrient("transFatContent", R.string.nutrient_trans_fat, R.string.nutrient_gram),
        Nutrient("fiberContent", R.string.nutrient_fiber, R.string.nutrient_gram),
        Nutrient("cholesterolContent", R.string.nutrient_cholesterol, R.string.nutrient_milligram),
        Nutrient("sodiumContent", R.string.nutrient_sodium, R.string.nutrient_milligram),
    )

/** The leading number without its decimals: "1,200 kcal" gives 1200, "340.5" gives 340. */
internal fun kcal(s: String?): String =
    Regex("""\p{Nd}[\p{Nd}.,٬٫]*""")
        .find(s.orEmpty())
        ?.value
        ?.replace(Regex("""[.,٫]\p{Nd}{1,2}$"""), "")
        ?.filter(Char::isDigit)
        ?.let(Quantities::parse)
        ?.let { Quantities.number(it, 0) }
        .orEmpty()

/** Grams as a number. Mealie stores nutrition values as free text, often with the unit. */
private fun grams(value: String?): Float =
    value?.filter { it.isDigit() || it in ".,٫" }?.let(Quantities::parse)?.toFloat() ?: 0f

/** One of the three nutrients that make up the ring. */
private class Macro(
    val key: String,
    @param:StringRes val label: Int,
    val grams: Float,
    val color: Color,
)

@Composable
internal fun NutritionBlock(recipe: Recipe) {
    val c = MaterialTheme.colorScheme
    val nutrition = recipe.nutrition
    val macros =
        listOf(
            Macro(
                "carbohydrateContent",
                R.string.nutrition_carbs_short,
                grams(nutrition.carbohydrateContent),
                c.primary,
            ),
            Macro(
                "proteinContent",
                R.string.nutrition_protein_short,
                grams(nutrition.proteinContent),
                c.secondary,
            ),
            Macro(
                "fatContent",
                R.string.nutrition_fat_short,
                grams(nutrition.fatContent),
                c.tertiary,
            ),
        )
    val hasMacros = macros.any { it.grams > 0f }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, Springs.calm()) }
    // What the ring already shows is not listed again.
    val inRing = if (hasMacros) macros.map { it.key } + "calories" else emptyList()
    val listed = nutrition.values().filterNot { (key, _) -> key in inRing }

    Column(Modifier.padding(top = 34.dp)) {
        SectionTitle(
            stringResource(R.string.nutrition_per_serving),
            Modifier.padding(start = 4.dp, bottom = 12.dp),
        )
        Column(Modifier.fillMaxWidth().background(c.surfaceContainerLowest, CardShape)) {
            if (hasMacros)
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    Arrangement.spacedBy(24.dp),
                    Alignment.CenterVertically,
                ) {
                    MacroRing(macros, nutrition.calories, progress)
                    MacroLegend(macros)
                }
            if (listed.isNotEmpty())
                NutrientList(listed, Modifier.padding(top = if (hasMacros) 0.dp else 10.dp))
        }
    }
}

/** Shares of the three macronutrients, with the calories in the middle. */
@Composable
private fun MacroRing(macros: List<Macro>, calories: String?, progress: Animatable<Float, *>) {
    val c = MaterialTheme.colorScheme
    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(112.dp)) {
            val total = macros.fold(0f) { sum, macro -> sum + macro.grams }.coerceAtLeast(1f)
            val width = 10.dp.toPx()
            drawCircle(
                c.surfaceContainerHigh,
                size.minDimension / 2 - width / 2,
                style = Stroke(width),
            )
            var start = -90f
            macros.forEach {
                val sweep = 360f * it.grams / total * progress.value
                // The round caps reach beyond the arc, so it is drawn a bit shorter.
                if (sweep > 3f)
                    drawArc(
                        it.color,
                        start + 9f.coerceAtMost(sweep / 2 - 0.5f),
                        (sweep - 18f).coerceAtLeast(1f),
                        false,
                        Offset(width / 2, width / 2),
                        Size(size.width - width, size.height - width),
                        style = Stroke(width, cap = StrokeCap.Round),
                    )
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                kcal(calories),
                style =
                    NumberStyle.copy(fontSize = MaterialTheme.typography.headlineMedium.fontSize),
            )
            Text(
                stringResource(R.string.nutrition_kcal),
                style = MaterialTheme.typography.labelSmall,
                color = c.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MacroLegend(macros: List<Macro>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        macros.forEach {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(it.color))
                Text(
                    stringResource(it.label),
                    Modifier.widthIn(min = 116.dp).weight(1f, false),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(
                        R.string.nutrition_grams,
                        Quantities.number(it.grams.toDouble(), 1),
                    ),
                    style =
                        NumberStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                )
            }
        }
    }
}

/** Nutrition values as rows; [values] holds Mealie's field names and the text entered there. */
@Composable
private fun NutrientList(values: List<Pair<String, String>>, modifier: Modifier) {
    Column(modifier.padding(horizontal = 18.dp).padding(bottom = 10.dp)) {
        values.forEachIndexed { i, (key, value) ->
            val nutrient = NutrientFields.first { it.key == key }
            Row(
                Modifier.fillMaxWidth()
                    .divider(i < values.lastIndex, 0.dp, 0.dp)
                    .padding(vertical = 9.dp),
                Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(nutrient.label),
                    Modifier.weight(1f).padding(end = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    // Some values already come with their unit.
                    if (value.any { it.isLetter() }) value
                    else "$value ${stringResource(nutrient.unit)}",
                    style =
                        NumberStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                )
            }
        }
    }
}
