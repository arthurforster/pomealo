package app.mealie.client.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.Files
import app.mealie.client.data.Ingredient
import app.mealie.client.data.Note
import app.mealie.client.data.Quantities
import app.mealie.client.data.Recipe
import app.mealie.client.data.Step
import app.mealie.client.data.attempt
import app.mealie.client.data.comma
import app.mealie.client.data.friendly
import app.mealie.client.data.id
import app.mealie.client.data.name
import app.mealie.client.data.number
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.CheckMark
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SectionTitle
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.shrink
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.Stretch
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.NumberStyle
import app.mealie.client.ui.theme.divider
import app.mealie.client.ui.theme.groupShape
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Ingredients, steps and everything after them, one lazy item per row. */
internal fun LazyListScope.dishSections(recipe: Recipe, vm: DishVm, motion: DishMotion) {
    val ingredients = recipe.recipeIngredient
    val steps = recipe.recipeInstructions
    val settings = recipe.settings
    if (ingredients.isNotEmpty()) {
        sheetItem("servings", motion) { Servings(recipe, vm) }
        itemsIndexed(ingredients, { i, _ -> "ing$i" }, { _, _ -> "ing" }) { i, ingredient ->
            Sheet(motion) {
                IngredientRow(
                    ingredient,
                    vm.scale,
                    i in vm.ticked,
                    i == 0,
                    i == ingredients.lastIndex,
                ) {
                    if (!vm.ticked.add(i)) vm.ticked.remove(i)
                }
            }
        }
        sheetItem("toList", motion) { ToShoppingButton(recipe, vm) }
    }
    if (recipe.tools.isNotEmpty()) sheetItem("tools", motion) { Tools(recipe) }
    if (steps.isNotEmpty()) {
        sheetItem("stepsTitle", motion) {
            SectionTitle(
                stringResource(R.string.dish_steps),
                Modifier.padding(start = 4.dp, top = 30.dp, bottom = 12.dp),
            )
        }
        itemsIndexed(steps, { i, _ -> "st$i" }, { _, _ -> "step" }) { i, step ->
            Sheet(motion) { StepRow(i, step, recipe, vm.scale) }
        }
    }
    if (recipe.notes.isNotEmpty()) sheetItem("notes", motion) { Notes(recipe.notes) }
    if (settings.showAssets && recipe.assets.isNotEmpty())
        sheetItem("assets", motion) { Assets(recipe) }
    if (settings.showNutrition && recipe.nutrition.values().isNotEmpty())
        sheetItem("nutri", motion) { NutritionBlock(recipe) }
    if (!settings.disableComments) sheetItem("comments", motion) { Comments(recipe, vm) }
    sheetItem("history", motion) { HistoryRow(recipe, vm.lastMade) }
    if (!recipe.orgURL.isNullOrBlank()) sheetItem("src", motion) { Source(recipe.orgURL) }
}

private fun LazyListScope.sheetItem(
    key: String,
    motion: DishMotion,
    content: @Composable () -> Unit,
) = item(key, key) { Sheet(motion, content) }

/** A piece of the opaque sheet the text stands on. It rises on opening and follows [Stretch]. */
@Composable
private fun Sheet(motion: DishMotion, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                val rise = motion.rise.value
                translationY = (1f - rise) * 130.dp.toPx() + motion.stretch.value * 0.9f
                alpha = rise.coerceIn(0f, 1f)
            }
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        content()
    }
}

@Composable
private fun Servings(recipe: Recipe, vm: DishVm) {
    val c = MaterialTheme.colorScheme
    fun change(by: Int) {
        val wanted = vm.servings + by
        if (wanted >= 1 && wanted <= 200) vm.servings = wanted.roundToInt().toDouble()
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, top = 22.dp, bottom = 12.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.dish_ingredients),
            Modifier.weight(1f, false).padding(end = 10.dp).shrink(),
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            Modifier.background(c.surfaceContainerHigh, CircleShape).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(
                Ic.Minus,
                stringResource(R.string.dish_fewer),
                size = 36.dp,
                container = c.surfaceContainerLowest,
            ) {
                change(-1)
            }
            Column(Modifier.width(86.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                MorphText(
                    Quantities.format(vm.servings),
                    style =
                        NumberStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize),
                    mode = MorphMode.Digits,
                )
                Text(
                    recipe.yieldLabel.text(),
                    Modifier.shrink(),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RoundButton(
                Ic.Plus,
                stringResource(R.string.dish_more_servings),
                size = 36.dp,
                container = c.surfaceContainerLowest,
            ) {
                change(1)
            }
        }
    }
}

/** Quantity and unit for [scale] times the recipe, or nothing if there is no quantity. */
fun Ingredient.amount(scale: Double): String {
    val scaled = quantity?.takeIf { it > 0 }?.times(scale) ?: return ""
    return listOf(
            Quantities.format(scaled, unit?.fraction ?: true),
            unit?.labelFor(scaled).orEmpty(),
        )
        .filter { it.isNotBlank() }
        .joinToString(" ")
}

@Composable
private fun IngredientRow(
    ingredient: Ingredient,
    scale: Double,
    ticked: Boolean,
    first: Boolean,
    last: Boolean,
    onTick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val dim by animateFloatAsState(if (ticked) 0.42f else 1f, Springs.fade(), label = "dim")
    Column(
        Modifier.background(c.surfaceContainerLowest, groupShape(first, last)).divider(!last, 53.dp)
    ) {
        if (!ingredient.title.isNullOrBlank())
            Text(
                ingredient.title,
                Modifier.padding(start = 16.dp, top = 16.dp),
                c.primary,
                style = MaterialTheme.typography.titleMedium,
            )
        Row(
            Modifier.fillMaxWidth()
                .pressable(
                    scale = 0.985f,
                    haptic = HapticFeedbackType.SegmentTick,
                    onClick = onTick,
                )
                .padding(horizontal = 16.dp, vertical = 13.dp),
            Arrangement.spacedBy(14.dp),
            Alignment.CenterVertically,
        ) {
            CheckMark(ticked, color = c.primary, tick = c.onPrimary, size = 23.dp)
            // Only the text fades. A layer around the whole row would clip the check mark while it
            // springs past its bounds.
            Column(Modifier.weight(1f).graphicsLayer { alpha = dim }) {
                Text(
                    ingredient.label,
                    style = MaterialTheme.typography.bodyLarge.written,
                    fontWeight = FontWeight.W500,
                )
                val details = ingredient.details()
                if (details.isNotBlank())
                    Text(
                        details,
                        style = MaterialTheme.typography.bodySmall.written,
                        color = c.onSurfaceVariant,
                    )
            }
            val amount = ingredient.amount(scale)
            if (amount.isNotEmpty())
                MorphText(
                    amount,
                    Modifier.graphicsLayer { alpha = dim },
                    style =
                        NumberStyle.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize),
                    color = c.onSurface,
                    mode = MorphMode.Digits,
                )
        }
    }
}

/** Note and possible substitutes, in one line. */
@Composable
private fun Ingredient.details(): String {
    val extraNote = note?.takeIf { it.isNotBlank() && it != label }
    val substitutes = substitutions.mapNotNull { it.substituteFood?.name }
    val instead =
        if (substitutes.isEmpty()) null
        else stringResource(R.string.dish_substitute, substitutes.joinToString(comma))
    return listOfNotNull(extraNote, instead).joinToString(" · ")
}

@Composable
private fun ToShoppingButton(recipe: Recipe, vm: DishVm) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val anchor = remember { Anchor() }
    PillButton(
        stringResource(R.string.dish_to_shopping),
        Modifier.anchor(anchor).fillMaxWidth().padding(top = 14.dp),
        Ic.ShoppingBasket,
        container = c.surfaceContainerLowest,
        content = c.primary,
    ) {
        tray.open(anchor.rect) { ToShoppingTray(listOf(recipe.id to vm.scale)) }
    }
}

/** Kitchen tools to get ready beforehand. */
@Composable
private fun Tools(recipe: Recipe) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .padding(top = 14.dp)
            .background(c.surfaceContainerLowest, CardShape)
            .padding(16.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Icon(Ic.CookingPot, null, Modifier.size(22.dp), c.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.dish_you_need),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
            )
            Text(
                recipe.tools.joinToString(comma) { it.name },
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun StepRow(index: Int, step: Step, recipe: Recipe, scale: Double) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val askNotifications = rememberNotificationAsk()
    Column {
        if (!step.title.isNullOrBlank())
            Text(
                step.title,
                Modifier.padding(top = 18.dp, bottom = 2.dp),
                c.primary,
                style = MaterialTheme.typography.titleMedium,
            )
        Row(
            Modifier.fillMaxWidth()
                .padding(bottom = 10.dp)
                .background(c.surfaceContainerLowest, CardShape)
                .padding(16.dp),
            Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(26.dp).background(c.primaryContainer, CircleShape),
                Alignment.Center,
            ) {
                Text(
                    Quantities.number(index + 1.0, 0),
                    color = c.onPrimaryContainer,
                    style =
                        NumberStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize),
                )
            }
            Column(Modifier.weight(1f).padding(top = 1.dp), Arrangement.spacedBy(6.dp)) {
                if (!step.summary.isNullOrBlank())
                    Text(step.summary, style = MaterialTheme.typography.titleLarge.written)
                val timerLabel =
                    step.summary?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.dish_step, index + 1)
                StepText(step.text, MaterialTheme.typography.bodyLarge.written) { seconds, _ ->
                    askNotifications()
                    app.timers.start(
                        "${recipe.slug}-$index-$seconds",
                        timerLabel,
                        recipe.name,
                        seconds,
                    )
                }
                StepImages(step.text)
                val ingredients = remember(step, recipe) { recipe.ingredientsOf(step) }
                if (ingredients.isNotEmpty())
                    Text(
                        ingredients.joinToString("   ") {
                            listOf(it.amount(scale), it.label)
                                .filter(String::isNotBlank)
                                .joinToString(" ")
                        },
                        style = MaterialTheme.typography.bodySmall.written,
                        color = c.onSurfaceVariant,
                    )
            }
        }
    }
}

@Composable
private fun Notes(notes: List<Note>) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 14.dp), Arrangement.spacedBy(10.dp)) {
        notes.forEach { note ->
            Column(
                Modifier.fillMaxWidth().background(c.tertiaryContainer, CardShape).padding(16.dp),
                Arrangement.spacedBy(4.dp),
            ) {
                if (note.title.isNotBlank())
                    Text(
                        note.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = c.onTertiaryContainer,
                    )
                Text(
                    note.text,
                    color = c.onTertiaryContainer,
                    style = MaterialTheme.typography.bodyLarge.written,
                )
            }
        }
    }
}

/** Files attached to the recipe. Tapping opens them in a matching app. */
@Composable
private fun Assets(recipe: Recipe) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    Column(Modifier.padding(top = 34.dp)) {
        SectionTitle(
            stringResource(R.string.dish_assets),
            Modifier.padding(start = 4.dp, bottom = 12.dp),
        )
        Group {
            recipe.assets.forEachIndexed { i, asset ->
                MenuRow(
                    if (asset.isImage) Ic.Image else Ic.FileText,
                    asset.name,
                    divider = i < recipe.assets.lastIndex,
                ) {
                    asset.fileName?.let { openAsset(app, ctx, recipe.id, it) }
                }
            }
        }
    }
}

/** Downloads an attached file and hands it to an app that can show it. */
internal fun openAsset(app: MealieApp, ctx: Context, recipeId: String, fileName: String) {
    app.scope.launch {
        attempt {
                app.api.download(
                    "media/recipes/$recipeId/assets/$fileName",
                    Files.temp(ctx, fileName),
                )
            }
            .onSuccess { Files.open(ctx, it) }
            .onFailure(app.store::fail)
    }
}

/** When the recipe was last cooked; leads to its timeline. */
@Composable
private fun HistoryRow(recipe: Recipe, lastMade: LocalDate?) {
    val nav = LocalNav.current
    Group(Modifier.padding(top = 26.dp)) {
        MenuRow(
            Ic.History,
            stringResource(R.string.dish_timeline),
            sub =
                if (lastMade == null) stringResource(R.string.dish_never_made)
                else stringResource(R.string.dish_last_made, lastMade.friendly().text()),
            chevron = true,
        ) {
            nav.go(Route.Panel(Route.Sub.Timeline, recipe.id, recipe.name))
        }
    }
}

/** Link to the page the recipe comes from. */
@Composable
private fun Source(url: String) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val site = Uri.parse(url).host?.removePrefix("www.")
    Row(
        Modifier.padding(top = 26.dp)
            .pressable {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            }
            .padding(vertical = 8.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Icon(Ic.ExternalLink, null, Modifier.size(18.dp), c.primary)
        Text(
            if (site == null) stringResource(R.string.dish_source_site)
            else stringResource(R.string.dish_source, site),
            style = MaterialTheme.typography.labelLarge,
            color = c.primary,
        )
    }
}
