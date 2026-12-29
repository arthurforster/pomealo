package app.mealie.client.ui

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import app.mealie.client.MealieApp
import app.mealie.client.ui.components.TrayState
import app.mealie.client.ui.motion.Springs

val LocalApp = staticCompositionLocalOf<MealieApp> { error("App fehlt") }
val LocalShared = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalTray = staticCompositionLocalOf<TrayState> { error("Tray fehlt") }
val LocalNav = staticCompositionLocalOf<Navigator> { error("Navigator fehlt") }

class Navigator(private val stack: MutableList<androidx.navigation3.runtime.NavKey>) {
    val top get() = stack.lastOrNull()
    /** Liegt eine andere Seite über [r], ohne dass [r] geschlossen wurde? */
    fun covers(r: Route) = stack.lastOrNull() != r && r in stack
    fun go(r: Route) { if (stack.lastOrNull() != r) stack.add(r) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun home() { while (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun replace(r: Route) { stack[stack.lastIndex] = r }
}

/**
 * Foto auf einer Karte, das beim Öffnen auf die Rezeptseite fliegt. Fliegen tut immer das Foto der Rezeptseite
 * ([sharedHero]); das der Karte macht sich so lange unsichtbar. So bleiben Text und Tasten auf dem Weg darüber.
 * Steht auf der Karte Text im Bild, bleibt sie mit [stay] stehen, und das fliegende Foto blendet weich über sie.
 */
@Composable
fun Modifier.shared(key: String, stay: Boolean = false): Modifier {
    val scope = LocalShared.current ?: return this
    val state = scope.rememberSharedContentState(key)
    return flying(scope, state).graphicsLayer { alpha = if (state.isMatchFound && !stay) 0f else 1f }
}

/** Gegenstück auf der Rezeptseite. [onBounds] meldet, wo das Foto gerade ist, [corner] ist die kleinste Rundung, [layer] erfährt, ob es eine Karte dazu gibt. */
@Composable
fun Modifier.sharedHero(key: String, cardCorner: Dp, onBounds: (Rect) -> Unit, corner: () -> Dp, layer: GraphicsLayerScope.(matched: Boolean) -> Unit): Modifier {
    val scope = LocalShared.current ?: return this
    val state = scope.rememberSharedContentState(key)
    val r by LocalNavAnimatedContentScope.current.transition.animateDp({ Springs.smooth() }, label = "corner") { if (it == EnterExitState.Visible) 0.dp else cardCorner }
    return flying(scope, state).onPlaced { onBounds(it.boundsInParent()) }.graphicsLayer {
        val round = maxOf(r, corner())
        clip = round > 0.5.dp && state.isMatchFound
        shape = RoundedCornerShape(round.coerceAtLeast(0.dp))
        layer(state.isMatchFound)
    }
}

@Composable
private fun Modifier.flying(scope: SharedTransitionScope, state: SharedTransitionScope.SharedContentState): Modifier = with(scope) {
    this@flying.sharedBounds(
        state, LocalNavAnimatedContentScope.current, EnterTransition.None, ExitTransition.None, Springs.shared,
        resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds, renderInOverlayDuringTransition = false,
    )
}

@Composable
fun Modifier.sharedContainer(key: String, corner: Dp, otherCorner: Dp = corner): Modifier {
    val scope = LocalShared.current ?: return this
    val vis = LocalNavAnimatedContentScope.current
    val r by vis.transition.animateDp({ Springs.smooth() }, label = "corner") { if (it == EnterExitState.Visible) corner else otherCorner }
    return with(scope) {
        this@sharedContainer.sharedBounds(
            rememberSharedContentState(key), vis, boundsTransform = Springs.shared,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(r.coerceAtLeast(0.dp))),
        )
    }
}
