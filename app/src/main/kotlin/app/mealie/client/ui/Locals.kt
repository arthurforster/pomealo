package app.mealie.client.ui

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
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
    fun go(r: Route) { if (stack.lastOrNull() != r) stack.add(r) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun home() { while (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun replace(r: Route) { stack[stack.lastIndex] = r }
}

/** Element, das zwischen zwei Screens dasselbe bleibt. Der Eckenradius wandert mit. */
@Composable
fun Modifier.shared(key: String, corner: Dp = 0.dp, otherCorner: Dp = corner, z: Float = 0f): Modifier {
    val scope = LocalShared.current ?: return this
    val vis = LocalNavAnimatedContentScope.current
    val r by vis.transition.animateDp({ Springs.smooth() }, label = "corner") { if (it == EnterExitState.Visible) corner else otherCorner }
    return with(scope) {
        this@shared.sharedElement(
            rememberSharedContentState(key), vis, Springs.shared, zIndexInOverlay = z,
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(r.coerceAtLeast(0.dp))),
        )
    }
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
