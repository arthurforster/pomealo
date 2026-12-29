package app.mealie.client.ui

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import app.mealie.client.MealieApp
import app.mealie.client.ui.components.TrayState
import app.mealie.client.ui.motion.Springs

val LocalApp = staticCompositionLocalOf<MealieApp> { error("No app provided") }
val LocalShared = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalTray = staticCompositionLocalOf<TrayState> { error("No tray provided") }
val LocalNav = staticCompositionLocalOf<Navigator> { error("No navigator provided") }

class Navigator(private val stack: MutableList<NavKey>) {
    val top
        get() = stack.lastOrNull()

    /** How far the recipe page is open: 0 lies exactly on its card, 1 fills the screen. */
    var flight by mutableFloatStateOf(1f)

    /** Whether another page lies on top of [r] without [r] having been closed. */
    fun covers(r: Route) = stack.lastOrNull() != r && r in stack

    fun go(r: Route) {
        if (stack.lastOrNull() != r) stack.add(r)
    }

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun home() {
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun replace(r: Route) {
        stack[stack.lastIndex] = r
    }
}

/**
 * Photo on a card from which the recipe page grows. On the way only the page is visible
 * ([sharedHero]) and the photo of the card is hidden. Just before landing, when the page covers it
 * exactly, it is already back. That way the handover shows neither a gap nor a jump. With [stay]
 * the card remains visible the whole time.
 */
@Composable
fun Modifier.shared(key: String, stay: Boolean = false): Modifier {
    val scope = LocalShared.current ?: return this
    val nav = LocalNav.current
    val state = scope.rememberSharedContentState(key)
    return flying(scope, state).graphicsLayer {
        alpha = if (!stay && state.isMatchFound && nav.flight > 0.02f) 0f else 1f
    }
}

@Composable
fun rememberHero(key: String): SharedTransitionScope.SharedContentState? =
    LocalShared.current?.rememberSharedContentState(key)

/** Counterpart on the recipe page. [onBounds] reports where the photo currently is. */
@Composable
fun Modifier.sharedHero(
    state: SharedTransitionScope.SharedContentState?,
    onBounds: (Rect) -> Unit,
): Modifier {
    val scope = LocalShared.current ?: return this
    return flying(scope, state ?: return this).onPlaced { onBounds(it.boundsInParent()) }
}

/** Cut-out with rounded corners, placed anywhere on the area. */
data class Frame(val rect: Rect, val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rounded(RoundRect(rect, CornerRadius(radius)))
}

@Composable
private fun Modifier.flying(
    scope: SharedTransitionScope,
    state: SharedTransitionScope.SharedContentState,
): Modifier =
    with(scope) {
        this@flying.sharedBounds(
            state,
            LocalNavAnimatedContentScope.current,
            EnterTransition.None,
            ExitTransition.None,
            Springs.shared,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            renderInOverlayDuringTransition = false,
        )
    }

/** Container that turns into another one with the same [key]; its corners change on the way. */
@Composable
fun Modifier.sharedContainer(key: String, corner: Dp, otherCorner: Dp = corner): Modifier {
    val scope = LocalShared.current ?: return this
    val visibility = LocalNavAnimatedContentScope.current
    val radius by
        visibility.transition.animateDp({ Springs.smooth() }, label = "corner") {
            if (it == EnterExitState.Visible) corner else otherCorner
        }
    return with(scope) {
        this@sharedContainer.sharedBounds(
            rememberSharedContentState(key),
            visibility,
            boundsTransform = Springs.shared,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition =
                OverlayClip(RoundedCornerShape(radius.coerceAtLeast(0.dp))),
        )
    }
}
