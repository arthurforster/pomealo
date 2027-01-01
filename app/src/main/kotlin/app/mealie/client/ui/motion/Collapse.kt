package app.mealie.client.ui.motion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize

/**
 * Column in which removed items fold shut on the spot ([fold]) and new ones open up their own space.
 * [content] gets `true` while the item belongs to the list and `false` while it is disappearing.
 */
@Composable
fun <T> CollapsingColumn(
    items: List<T>,
    id: (T) -> Any,
    content: @Composable (T, Boolean) -> Unit,
) {
    var leaving by remember { mutableStateOf<List<Pair<Int, T>>>(emptyList()) }
    // Plain arrays instead of state: writing to them must not cause a recomposition.
    val last = remember { arrayOf(items) }
    val first = remember { booleanArrayOf(true) }
    val ids = items.mapTo(HashSet(), id)
    if (last[0] != items) {
        // Whatever was here a moment ago and is missing now keeps its place until it has collapsed.
        val known = leaving.mapTo(HashSet()) { id(it.second) }
        leaving =
            leaving.filter { id(it.second) !in ids } +
                last[0]
                    .withIndex()
                    .filter { (_, item) -> id(item) !in ids && id(item) !in known }
                    .map { it.index to it.value }
        last[0] = items
    }
    val all =
        items.toMutableList().apply {
            leaving
                .sortedBy { it.first }
                .forEach { (i, item) -> if (id(item) !in ids) add(i.coerceAtMost(size), item) }
        }
    Column {
        all.forEach { item ->
            key(id(item)) {
                val here = id(item) in ids
                val state = remember { MutableTransitionState(first[0]) }
                state.targetState = here
                AnimatedVisibility(
                    state,
                    enter =
                        expandVertically(
                            spring(0.86f, 420f, IntSize(1, 1)),
                            Alignment.CenterVertically,
                        ) + fadeIn(Springs.fade()),
                    // The transition below keeps the item alive until it has folded shut.
                    exit = ExitTransition.None,
                ) {
                    val open =
                        transition.animateFloat({ spring(1f, 300f, 0.002f) }, label = "fold") {
                            if (it == EnterExitState.PostExit) 0f else 1f
                        }
                    Box(Modifier.fold { open.value }) { content(item, here) }
                }
                if (!here && state.isIdle && !state.currentState)
                    LaunchedEffect(Unit) {
                        leaving = leaving.filterNot { id(it.second) == id(item) }
                    }
            }
        }
    }
    LaunchedEffect(Unit) { first[0] = false }
}
