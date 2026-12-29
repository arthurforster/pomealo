package app.mealie.client.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.LocalGlass
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private val Ease = CubicBezierEasing(0.35f, 0f, 0.65f, 1f)

/**
 * Unschärfe, die zum Bildschirmrand hin zunimmt: Inhalt löst sich beim Scrollen weich auf, statt an einer Kante zu enden.
 * Darüber liegt ein Schleier in der Grundfarbe, damit Titel und Uhr lesbar bleiben.
 */
@Composable
fun EdgeBlur(state: HazeState, height: Dp, modifier: Modifier = Modifier, bottom: Boolean = false, veil: Float = if (LocalDark.current) 0.70f else 0.82f) {
    val ground = MaterialTheme.colorScheme.background
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { height.toPx() }
    val style = remember(ground, bottom, px) {
        HazeBlurStyle {
            backgroundColor(ground); blurRadius(26.dp); noiseFactor(0f)
            colorEffects(listOf(HazeColorEffect.tint(ground.copy(alpha = 0f)))); fallbackColorEffect(HazeColorEffect.tint(ground.copy(alpha = 0f)))
            progressive(if (bottom) HazeProgressive.verticalGradient(easing = Ease, startIntensity = 0f, endIntensity = 1f) else HazeProgressive.verticalGradient(easing = Ease, startY = px * 0.5f, startIntensity = 1f, endY = px, endIntensity = 0f))
        }
    }
    val shade = remember(ground, bottom, veil) {
        val s = arrayOf(0f to ground.copy(alpha = veil), 0.68f to ground.copy(alpha = veil * 0.82f), 1f to ground.copy(alpha = 0f))
        Brush.verticalGradient(*(if (bottom) s.map { (p, c) -> (1f - p) to c }.reversed().toTypedArray() else s))
    }
    Box(modifier.fillMaxWidth().height(height).hazeBlur(HazeInput.Backdrop(state), style).background(shade))
}

val statusBarHeight: Dp @Composable get() = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

/**
 * Seite mit stehendem Kopf: Titel und Glasknöpfe bleiben, der Inhalt läuft darunter durch und wird zum Rand hin unscharf.
 * [content] bekommt den Abstand, mit dem es unter dem Kopf beginnt.
 */
@Composable
fun Pinned(
    title: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null, bar: (@Composable RowScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}, overlay: @Composable BoxScope.() -> Unit = {}, content: @Composable (Dp) -> Unit,
) {
    val state = rememberHazeState()
    val c = MaterialTheme.colorScheme
    val row = if (onBack == null) 62.dp else 56.dp
    val top = statusBarHeight + row + 6.dp
    Box(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().hazeSource(state).background(c.background)) { CompositionLocalProvider(LocalGlass provides null) { content(top) } }
        EdgeBlur(state, top + 6.dp)
        CompositionLocalProvider(LocalGlass provides state) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = if (onBack == null) 20.dp else 16.dp, end = 16.dp, top = 4.dp).height(row), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                if (onBack != null) RoundButton(Ic.ArrowLeft, "Zurück", onClick = onBack)
                if (bar != null) bar() else MorphText(title, Modifier.weight(1f), style = if (onBack == null) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineSmall)
                actions()
            }
        }
        overlay()
    }
}
