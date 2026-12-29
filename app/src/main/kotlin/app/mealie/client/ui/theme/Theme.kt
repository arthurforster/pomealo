package app.mealie.client.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.mealie.client.data.ThemeMode

// Neutraler Grund, weiße Karten, eine warme Akzentfarbe. Farbe kommt von den Gerichten, nicht aus
// der Oberfläche.
private val Day =
    lightColorScheme(
        primary = Color(0xFFE9480F),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFE9E0),
        onPrimaryContainer = Color(0xFFC63A08),
        secondary = Color(0xFF10AC26),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE2F6E5),
        onSecondaryContainer = Color(0xFF0A7319),
        tertiary = Color(0xFFFF9F0A),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFF3DD),
        onTertiaryContainer = Color(0xFF7A4B00),
        background = Color(0xFFF1F1F3),
        onBackground = Color(0xFF17171A),
        surface = Color(0xFFF1F1F3),
        onSurface = Color(0xFF17171A),
        surfaceVariant = Color(0xFFE6E7EA),
        onSurfaceVariant = Color(0xFF6B6B70),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF8F8FA),
        surfaceContainer = Color(0xFFF1F1F3),
        surfaceContainerHigh = Color(0xFFE6E7EA),
        surfaceContainerHighest = Color(0xFFDDDEE2),
        outline = Color(0xFFB4B5BA),
        outlineVariant = Color(0xFFE2E2E6),
        error = Color(0xFFE5322B),
        onError = Color.White,
        inverseSurface = Color(0xFF111113),
        inverseOnSurface = Color.White,
        inversePrimary = Color(0xFFFF6A3A),
    )

private val Night =
    darkColorScheme(
        primary = Color(0xFFFF6231),
        onPrimary = Color.White,
        primaryContainer = Color(0xFF3A1D13),
        onPrimaryContainer = Color(0xFFFF9069),
        secondary = Color(0xFF2CC343),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFF14301A),
        onSecondaryContainer = Color(0xFF6FDC80),
        tertiary = Color(0xFFFFB02E),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFF33260F),
        onTertiaryContainer = Color(0xFFFFD089),
        background = Color.Black,
        onBackground = Color(0xFFF2F2F4),
        surface = Color.Black,
        onSurface = Color(0xFFF2F2F4),
        surfaceVariant = Color(0xFF2A2A2D),
        onSurfaceVariant = Color(0xFF9A9AA0),
        surfaceContainerLowest = Color(0xFF1B1B1D),
        surfaceContainerLow = Color(0xFF151517),
        surfaceContainer = Color(0xFF28282B),
        surfaceContainerHigh = Color(0xFF2C2C30),
        surfaceContainerHighest = Color(0xFF3A3A3F),
        outline = Color(0xFF5E5E64),
        outlineVariant = Color(0xFF2E2E32),
        error = Color(0xFFFF5A52),
        onError = Color.White,
        inverseSurface = Color(0xFF242427),
        inverseOnSurface = Color.White,
        inversePrimary = Color(0xFFFF7A4F),
    )

/**
 * Bewusst die Schrift des Systems: Auf ColorOS erscheint damit dieselbe Schrift wie in den
 * System-Apps, auch wenn dort eine andere eingestellt ist.
 */
private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private fun d(size: Int, line: Int, w: Int = 600) =
    TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight(w),
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = (-0.012).em,
        lineHeightStyle = trim,
    )

private fun b(size: Int, line: Int, w: Int = 400) =
    TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight(w),
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = 0.em,
        lineHeightStyle = trim,
    )

private val Type =
    Typography(
        displayLarge = d(40, 46),
        displayMedium = d(31, 38, 700),
        displaySmall = d(28, 34),
        headlineLarge = d(26, 32),
        headlineMedium = d(22, 28),
        headlineSmall = d(19, 25),
        titleLarge = d(18, 24),
        titleMedium = b(16, 22, 500),
        titleSmall = b(14, 20, 500),
        bodyLarge = b(16, 24),
        bodyMedium = b(14, 20),
        bodySmall = b(12, 17),
        labelLarge = b(15, 20, 500),
        labelMedium = b(12, 16, 500),
        labelSmall = b(11, 14, 500),
    )

/** Ziffern gleicher Breite, damit rollende Zahlen nicht springen. */
val NumberStyle =
    TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.W500,
        fontFeatureSettings = "tnum",
    )

private val AppShapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

val LocalDark = staticCompositionLocalOf { false }

@Composable
fun MealieTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark =
        when (mode) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }
    CompositionLocalProvider(LocalDark provides dark) {
        StatusBar(dark)
        MaterialTheme(if (dark) Night else Day, AppShapes, Type, content)
    }
}

/**
 * Leitfarbe eines Gerichts als kräftiger Akzent. Flächen bleiben neutral; nur Knöpfe, Zahlen und
 * Licht nehmen die Farbe an.
 */
object DishSchemes {
    fun accent(seed: Int, dark: Boolean): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(seed, hsv)
        if (hsv[1] < 0.12f) hsv[0] = 16f // graue Fotos: Hausfarbe
        hsv[1] = hsv[1].coerceIn(0.72f, 0.92f)
        hsv[2] = if (dark) 0.98f else 0.92f
        // Hell: weiße Schrift muss lesbar bleiben. Dunkel: helle Töne bekommen dunkle Schrift
        // (ink).
        var c = Color(android.graphics.Color.HSVToColor(hsv))
        while (c.luminance() > (if (dark) 0.42f else 0.22f) && hsv[2] > 0.3f) {
            hsv[2] -= 0.02f
            c = Color(android.graphics.Color.HSVToColor(hsv))
        }
        return c
    }

    fun of(seed: Int, dark: Boolean, base: ColorScheme): ColorScheme {
        val a = accent(seed, dark)
        return base.copy(
            primary = a,
            onPrimary = if (a.luminance() > 0.26f) Color(0xFF1C1205) else Color.White,
            primaryContainer = lerp(base.surfaceContainerLowest, a, if (dark) 0.24f else 0.13f),
            onPrimaryContainer =
                if (dark) lerp(a, Color.White, 0.35f) else lerp(a, Color.Black, 0.18f),
            inversePrimary = lerp(a, Color.White, 0.3f),
        )
    }
}

@Composable
fun DishTheme(seed: Int?, content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    val dark = LocalDark.current
    val scheme =
        remember(seed, dark, base) { if (seed == null) base else DishSchemes.of(seed, dark, base) }
    MaterialTheme(colorScheme = scheme, content = content)
}

private class BarWish(var dark: Boolean)

private val barWishes = mutableListOf<BarWish>()

/**
 * Helle oder dunkle Symbole in den Systemleisten – richtet sich nach dem Thema der App, nicht nach
 * dem des Systems. Es gilt der Wunsch der zuletzt geöffneten Seite. Schließt sie sich, gilt wieder
 * der davor.
 */
@Composable
fun StatusBar(dark: Boolean) {
    val window = androidx.activity.compose.LocalActivity.current?.window ?: return
    val base = LocalDark.current
    val bars =
        remember(window) {
            androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        }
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
