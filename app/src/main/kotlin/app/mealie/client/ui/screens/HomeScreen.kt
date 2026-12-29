package app.mealie.client.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import app.mealie.client.ui.Tab
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead

@Composable
fun HomeScreen(tab: Tab) {
    val holder = rememberSaveableStateHolder()
    AnimatedContent(
        tab,
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        label = "tab",
        transitionSpec = {
            // The direction follows the position in the dock.
            val d = if (targetState.ordinal > initialState.ordinal) ahead else -ahead
            (slideInHorizontally(Springs.offset) { d * it / 5 } +
                fadeIn(Springs.fade())) togetherWith
                (slideOutHorizontally(Springs.offset) { -d * it / 5 } + fadeOut(Springs.fade()))
        },
    ) { shown ->
        holder.SaveableStateProvider(shown) {
            when (shown) {
                Tab.Recipes -> RecipesTab()
                Tab.Plan -> PlanTab()
                Tab.Shopping -> ShoppingTab()
                Tab.More -> MoreTab()
            }
        }
    }
}
