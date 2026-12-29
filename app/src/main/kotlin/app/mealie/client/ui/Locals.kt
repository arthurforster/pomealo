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
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import app.mealie.client.MealieApp
import app.mealie.client.ui.components.TrayState
import app.mealie.client.ui.motion.Springs

val LocalApp = staticCompositionLocalOf<MealieApp> { error("App fehlt") }
val LocalShared = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalTray = staticCompositionLocalOf<TrayState> { error("Tray fehlt") }
val LocalNav = staticCompositionLocalOf<Navigator> { error("Navigator fehlt") }

class Navigator(private val stack: MutableList<androidx.navigation3.runtime.NavKey>) {
    val top
        get() = stack.lastOrNull()

    /**
     * Wie weit die Rezeptseite offen ist: 0 liegt sie genau auf ihrer Karte, 1 füllt sie den
     * Bildschirm.
     */
    var flight by mutableFloatStateOf(1f)

    /** Liegt eine andere Seite über [r], ohne dass [r] geschlossen wurde? */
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
 * Foto auf einer Karte, aus dem beim Öffnen die Rezeptseite wächst. Unterwegs ist nur die Seite zu
 * sehen ([sharedHero]), das Foto der Karte ist so lange unsichtbar. Kurz vor der Landung, wenn die
 * Seite es genau verdeckt, ist es schon wieder da. So gibt es beim Übergeben weder Lücke noch
 * Sprung. Mit [stay] bleibt die Karte die ganze Zeit stehen.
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

/** Gegenstück auf der Rezeptseite. [onBounds] meldet, wo das Foto gerade ist. */
@Composable
fun Modifier.sharedHero(
    state: SharedTransitionScope.SharedContentState?,
    onBounds: (Rect) -> Unit,
): Modifier {
    val scope = LocalShared.current ?: return this
    return flying(scope, state ?: return this).onPlaced { onBounds(it.boundsInParent()) }
}

/** Ausschnitt mit runden Ecken, frei auf der Fläche platziert. */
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

@Composable
fun Modifier.sharedContainer(key: String, corner: Dp, otherCorner: Dp = corner): Modifier {
    val scope = LocalShared.current ?: return this
    val vis = LocalNavAnimatedContentScope.current
    val r by
        vis.transition.animateDp({ Springs.smooth() }, label = "corner") {
            if (it == EnterExitState.Visible) corner else otherCorner
        }
    return with(scope) {
        this@sharedContainer.sharedBounds(
            rememberSharedContentState(key),
            vis,
            boundsTransform = Springs.shared,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(r.coerceAtLeast(0.dp))),
        )
    }
}
