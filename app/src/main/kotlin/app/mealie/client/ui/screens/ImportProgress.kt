package app.mealie.client.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.ImportState
import app.mealie.client.data.MealieApi
import app.mealie.client.data.Recipe
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.DishImage
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Confetti
import app.mealie.client.ui.motion.LightOrb
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.route
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic

/** How the running import is doing, and what came of it. */
@Composable
internal fun ImportProgress(state: ImportState, again: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterHorizontally,
        ) {
            when (state) {
                is ImportState.Working -> Working(state.message.text())
                is ImportState.Done -> Done(state.recipe, again)
                is ImportState.Failed -> Failed(state.message.text(), again)
                ImportState.Idle -> {}
            }
        }
        if (state is ImportState.Done)
            Confetti(
                1,
                listOf(c.primary, c.secondary, c.tertiary, c.tertiaryContainer),
                Modifier.matchParentSize(),
            )
    }
}

@Composable
private fun ColumnScope.Working(message: String) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    LightOrb(Modifier.padding(vertical = 6.dp).size(210.dp))
    MorphText(message.trimEnd('.', '…'), style = MaterialTheme.typography.titleLarge)
    Text(
        stringResource(R.string.create_wait),
        style = MaterialTheme.typography.bodyMedium,
        color = c.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    PillButton(
        stringResource(R.string.create_background),
        Modifier.fillMaxWidth(),
        container = c.surfaceContainerHigh,
        content = c.onSurface,
    ) {
        tray.close()
    }
}

@Composable
private fun ColumnScope.Done(recipe: Recipe, again: () -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val pop = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, Springs.bouncy()) }
    Box(
        Modifier.graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
                rotationZ = (1f - pop.value) * -12f
            }
            .fillMaxWidth()
            .aspectRatio(1.35f)
            .clip(CardShape)
    ) {
        DishImage(
            recipe.id,
            recipe.image,
            Modifier.matchParentSize(),
            MealieApi.ImageSize.Full,
            recipe.name,
        )
    }
    Text(
        recipe.name,
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
    )
    val ingredients = recipe.recipeIngredient.size
    val steps = recipe.recipeInstructions.size
    Text(
        stringResource(
            R.string.create_done_counts,
            pluralStringResource(R.plurals.create_done_ingredients, ingredients, ingredients),
            pluralStringResource(R.plurals.create_done_steps, steps, steps),
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = c.onSurfaceVariant,
    )
    PillButton(stringResource(R.string.create_view), Modifier.fillMaxWidth()) {
        tray.close()
        app.imports.reset()
        nav.go(recipe.route("new"))
    }
    PillButton(
        stringResource(R.string.create_another),
        Modifier.fillMaxWidth(),
        container = c.surfaceContainerHigh,
        content = c.onSurface,
        onClick = again,
    )
}

@Composable
private fun ColumnScope.Failed(message: String, again: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val shake = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shake.animateTo(0f, spring(0.18f, 900f), 900f) }
    Box(
        Modifier.padding(top = 10.dp)
            .graphicsLayer { translationX = shake.value }
            .size(92.dp)
            .clip(CircleShape)
            .background(c.tertiaryContainer),
        Alignment.Center,
    ) {
        Icon(Ic.TriangleAlert, null, Modifier.size(38.dp), c.onTertiaryContainer)
    }
    Text(stringResource(R.string.create_failed), style = MaterialTheme.typography.headlineSmall)
    Text(
        message,
        style = MaterialTheme.typography.bodyMedium,
        color = c.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    PillButton(
        stringResource(R.string.create_try_again),
        Modifier.fillMaxWidth(),
        onClick = again,
    )
}
