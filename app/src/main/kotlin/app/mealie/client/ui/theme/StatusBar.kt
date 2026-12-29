package app.mealie.client.ui.theme

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat

/** What one page wants the status bar to look like. */
private class BarWish(var dark: Boolean)

private val barWishes = mutableListOf<BarWish>()

/**
 * Light or dark icons in the system bars, according to the theme of the app and not of the system.
 * [dark] means a dark background, so light icons. The wish of the page opened last wins; when it
 * closes, the one before counts again.
 */
@Composable
fun StatusBar(dark: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val base = LocalDark.current
    val bars = remember(window) { WindowCompat.getInsetsController(window, window.decorView) }
    val wish = remember { BarWish(dark) }
    fun apply() {
        barWishes.lastOrNull()?.let { bars.isAppearanceLightStatusBars = !it.dark }
    }
    DisposableEffect(wish) {
        barWishes += wish
        onDispose {
            barWishes -= wish
            apply()
        }
    }
    DisposableEffect(dark, base) {
        wish.dark = dark
        apply()
        bars.isAppearanceLightNavigationBars = !base
        onDispose {}
    }
}
