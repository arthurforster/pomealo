package app.mealie.client.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.mealie.client.R
import app.mealie.client.data.ThemeMode
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme

// Hell: Porzellan. Dunkel: Gusseisen. Dazu Paprika, Basilikum und Butter als Akzente.
private val Porcelain = lightColorScheme(
    primary = Color(0xFFD63F12), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDACC), onPrimaryContainer = Color(0xFF4A1000),
    secondary = Color(0xFF2C6A40), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDEBD0), onSecondaryContainer = Color(0xFF0B2A15),
    tertiary = Color(0xFF8A6100), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD978), onTertiaryContainer = Color(0xFF2E1F00),
    background = Color(0xFFF3F5F0), onBackground = Color(0xFF141A13),
    surface = Color(0xFFF3F5F0), onSurface = Color(0xFF141A13),
    surfaceVariant = Color(0xFFE2E6DD), onSurfaceVariant = Color(0xFF566053),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFBFCF9),
    surfaceContainer = Color(0xFFEBEEE7), surfaceContainerHigh = Color(0xFFE4E8DF), surfaceContainerHighest = Color(0xFFDCE1D6),
    outline = Color(0xFF7C8678), outlineVariant = Color(0xFFCDD3C7),
    error = Color(0xFFB3261E), onError = Color.White, inverseSurface = Color(0xFF20261F), inverseOnSurface = Color(0xFFF0F3EC),
)

private val CastIron = darkColorScheme(
    primary = Color(0xFFFF8357), onPrimary = Color(0xFF3B0D00),
    primaryContainer = Color(0xFF6E2206), onPrimaryContainer = Color(0xFFFFDACC),
    secondary = Color(0xFF94D3A2), onSecondary = Color(0xFF08361A),
    secondaryContainer = Color(0xFF214E30), onSecondaryContainer = Color(0xFFCDEBD0),
    tertiary = Color(0xFFF6C453), onTertiary = Color(0xFF3D2A00),
    tertiaryContainer = Color(0xFF5A4000), onTertiaryContainer = Color(0xFFFFE2A3),
    background = Color(0xFF0E110D), onBackground = Color(0xFFE9EDE4),
    surface = Color(0xFF0E110D), onSurface = Color(0xFFE9EDE4),
    surfaceVariant = Color(0xFF2B322A), onSurfaceVariant = Color(0xFFA8B2A3),
    surfaceContainerLowest = Color(0xFF191E18), surfaceContainerLow = Color(0xFF161A15),
    surfaceContainer = Color(0xFF1D221C), surfaceContainerHigh = Color(0xFF272D25), surfaceContainerHighest = Color(0xFF323930),
    outline = Color(0xFF7D8779), outlineVariant = Color(0xFF373F35),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005), inverseSurface = Color(0xFFE9EDE4), inverseOnSurface = Color(0xFF20261F),
)

@OptIn(ExperimentalTextApi::class)
private fun bricolage(weight: Int, width: Float) = Font(
    R.font.bricolage_grotesque, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
)

@OptIn(ExperimentalTextApi::class)
private fun flex(weight: Int, round: Float) = Font(
    R.font.google_sans_flex, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.Setting("ROND", round)),
)

val Display = FontFamily(bricolage(700, 86f), bricolage(800, 82f), bricolage(600, 92f))
val Body = FontFamily(flex(400, 0f), flex(500, 0f), flex(600, 30f), flex(700, 30f))
/** Runde Ziffern für Timer, Mengen und Zähler. */
val Numeric = FontFamily(flex(500, 100f), flex(600, 100f), flex(700, 100f))

private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
private fun d(size: Int, line: Int, w: Int = 700) = TextStyle(fontFamily = Display, fontWeight = FontWeight(w), fontSize = size.sp, lineHeight = line.sp, letterSpacing = (-0.02).em, lineHeightStyle = trim)
private fun b(size: Int, line: Int, w: Int = 400) = TextStyle(fontFamily = Body, fontWeight = FontWeight(w), fontSize = size.sp, lineHeight = line.sp, lineHeightStyle = trim)

private val Type = Typography(
    displayLarge = d(54, 54, 800), displayMedium = d(44, 45, 800), displaySmall = d(36, 38),
    headlineLarge = d(32, 35), headlineMedium = d(27, 31), headlineSmall = d(23, 27),
    titleLarge = d(20, 25), titleMedium = b(16, 22, 600), titleSmall = b(14, 20, 600),
    bodyLarge = b(17, 26), bodyMedium = b(15, 22), bodySmall = b(13, 18),
    labelLarge = b(15, 20, 600), labelMedium = b(13, 17, 600), labelSmall = b(11, 15, 600),
)

val NumberStyle = TextStyle(fontFamily = Numeric, fontWeight = FontWeight.W600, fontFeatureSettings = "tnum", letterSpacing = (-0.01).em)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(36.dp),
)

val LocalDark = staticCompositionLocalOf { false }

@Composable
fun MealieTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) { ThemeMode.System -> isSystemInDarkTheme(); ThemeMode.Light -> false; ThemeMode.Dark -> true }
    CompositionLocalProvider(LocalDark provides dark) {
        MaterialExpressiveTheme(if (dark) CastIron else Porcelain, MotionScheme.expressive(), AppShapes, Type, content)
    }
}

/** Färbt einen Bereich in den Farben eines Gerichts. Schemata werden gemerkt, damit beim Öffnen nichts rechnet. */
object DishSchemes {
    private val cache = HashMap<Pair<Int, Boolean>, ColorScheme>()
    fun of(seed: Int, dark: Boolean, base: ColorScheme): ColorScheme = synchronized(cache) {
        cache.getOrPut(seed to dark) {
            val s = dynamicColorScheme(seedColor = Color(seed), isDark = dark, style = PaletteStyle.Vibrant)
            // Nur die Akzente kommen vom Gericht; der Grund bleibt ruhig und nah am Haus-Theme.
            base.copy(
                primary = s.primary, onPrimary = s.onPrimary, primaryContainer = s.primaryContainer, onPrimaryContainer = s.onPrimaryContainer,
                secondary = s.secondary, onSecondary = s.onSecondary, secondaryContainer = s.secondaryContainer, onSecondaryContainer = s.onSecondaryContainer,
                tertiary = s.tertiary, onTertiary = s.onTertiary, tertiaryContainer = s.tertiaryContainer, onTertiaryContainer = s.onTertiaryContainer,
                background = s.surface, onBackground = s.onSurface, surface = s.surface, onSurface = s.onSurface,
                surfaceVariant = s.surfaceVariant, onSurfaceVariant = s.onSurfaceVariant,
                surfaceContainerLowest = s.surfaceContainerLowest, surfaceContainerLow = s.surfaceContainerLow, surfaceContainer = s.surfaceContainer,
                surfaceContainerHigh = s.surfaceContainerHigh, surfaceContainerHighest = s.surfaceContainerHighest,
                outline = s.outline, outlineVariant = s.outlineVariant,
            )
        }
    }
}

@Composable
fun DishTheme(seed: Int?, content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    val dark = LocalDark.current
    val scheme = remember(seed, dark, base) { if (seed == null) base else DishSchemes.of(seed, dark, base) }
    MaterialTheme(colorScheme = scheme, content = content)
}
