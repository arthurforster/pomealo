package app.mealie.client.ui.theme

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.fromStart
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * Wahr auf Karten und Schubladen: Dort müssen Felder und Auswahl sich vom weißen Grund abheben
 * statt vom grauen.
 */
val LocalOnCard = staticCompositionLocalOf { false }

/**
 * Ecke mit stetiger Krümmung: Die Rundung setzt früher an und läuft weicher in die Kante als ein
 * Viertelkreis. Der Scheitel liegt genau dort, wo ihn ein Kreis mit demselben Radius hätte.
 */
class SmoothShape(private val tl: Dp, private val tr: Dp, private val br: Dp, private val bl: Dp) :
    Shape {
    constructor(all: Dp) : this(all, all, all, all)

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        Outline.Generic(
            Path().apply {
                val max = size.minDimension / 2
                fun reach(r: Dp) = with(density) { (r.toPx() * 1.5f).coerceIn(0f, max) }
                val a = reach(tl)
                val b = reach(tr)
                val c = reach(br)
                val d = reach(bl)
                val w = size.width
                val h = size.height
                val k = 0.187f
                moveTo(a, 0f)
                lineTo(w - b, 0f)
                cubicTo(w - b * k, 0f, w, b * k, w, b)
                lineTo(w, h - c)
                cubicTo(w, h - c * k, w - c * k, h, w - c, h)
                lineTo(d, h)
                cubicTo(d * k, h, 0f, h - d * k, 0f, h - d)
                lineTo(0f, a)
                cubicTo(0f, a * k, a * k, 0f, a, 0f)
                close()
            }
        )

    override fun equals(other: Any?) =
        other is SmoothShape && other.tl == tl && other.tr == tr && other.br == br && other.bl == bl

    override fun hashCode() =
        ((tl.hashCode() * 31 + tr.hashCode()) * 31 + br.hashCode()) * 31 + bl.hashCode()
}

val CardShape: Shape = SmoothShape(20.dp)

/**
 * Inhalt, der hinter Glas durchscheint. Jeder Bildschirm mit schwebenden Knöpfen stellt seinen
 * eigenen bereit.
 */
val LocalGlass = staticCompositionLocalOf<HazeState?> { null }

/**
 * Milchglas wie in ColorOS 17: Der Hintergrund scheint weichgezeichnet durch, eine Lichtkante fasst
 * die Form, darunter liegt ein weiter Schatten. Bewusst ohne Lichtbrechung – nichts dahinter wird
 * verzerrt.
 */
@Composable
fun Modifier.glass(
    shape: Shape,
    tint: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    density: Float = if (LocalDark.current) 0.60f else 0.68f,
    shadow: Boolean = true,
    backdrop: HazeState? = LocalGlass.current,
): Modifier {
    val dark = LocalDark.current
    val ground = MaterialTheme.colorScheme.background
    val style =
        remember(tint, ground, density) {
            HazeBlurStyle {
                backgroundColor(ground)
                blurRadius(24.dp)
                noiseFactor(0f)
                colorEffects(listOf(HazeColorEffect.tint(tint.copy(alpha = density))))
                fallbackColorEffect(HazeColorEffect.tint(tint.copy(alpha = 0.94f)))
            }
        }
    val lifted =
        if (shadow && !dark)
            dropShadow(
                shape,
                Shadow(
                    radius = 22.dp,
                    color = Color(0xFF20242C),
                    alpha = 0.15f,
                    offset = DpOffset(0.dp, 5.dp),
                ),
            )
        else this
    val body =
        if (backdrop != null) lifted.clip(shape).hazeBlur(HazeInput.Backdrop(backdrop), style)
        else lifted.background(tint.copy(alpha = 0.92f), shape)
    return body.rim(shape, if (dark || tint.luminance() < 0.2f) 0.30f else 0.95f)
}

/** Lichtkante: oben links hell, zur Mitte fast weg, unten rechts noch einmal schwach. */
fun Modifier.rim(shape: Shape, light: Float): Modifier = drawWithCache {
    val o = shape.createOutline(size, layoutDirection, this)
    val b =
        Brush.linearGradient(
            0f to Color.White.copy(alpha = light),
            0.42f to Color.White.copy(alpha = light * 0.12f),
            0.62f to Color.White.copy(alpha = light * 0.12f),
            1f to Color.White.copy(alpha = light * 0.55f),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )
    val w = Stroke(1.1.dp.toPx())
    onDrawWithContent {
        drawContent()
        drawOutline(o, b, style = w)
    }
}

/**
 * Weiter, sehr weicher Schatten für schwebende Bedienelemente. Im Dunkeln übernimmt eine feine
 * Lichtkante.
 */
@Composable
fun Modifier.floating(shape: Shape, strength: Float = 1f): Modifier =
    if (LocalDark.current) border(0.8.dp, Color.White.copy(alpha = 0.09f), shape)
    else
        dropShadow(
            shape,
            Shadow(
                radius = 22.dp,
                color = Color(0xFF20242C),
                alpha = 0.13f * strength,
                offset = DpOffset(0.dp, 5.dp),
            ),
        )

/**
 * Farbige Fläche mit einem Hauch Licht: innen kaum heller, darunter ein sehr zarter farbiger
 * Schein.
 */
@Composable
fun Modifier.luminous(color: Color, shape: Shape, glow: Boolean = true): Modifier {
    val base =
        if (glow)
            dropShadow(
                shape,
                Shadow(radius = 16.dp, color = color, alpha = 0.15f, offset = DpOffset(0.dp, 5.dp)),
            )
        else this
    return base.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val light =
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.09f), Color.Transparent),
                Offset(size.width * 0.5f, size.height * 0.36f),
                maxOf(size.minDimension * 0.75f, size.width * 0.42f),
            )
        val edge =
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.16f),
                    Color.Transparent,
                    Color.White.copy(alpha = 0.04f),
                )
            )
        onDrawBehind {
            drawOutline(outline, color)
            drawOutline(outline, light)
            drawOutline(outline, edge, style = Stroke(1.dp.toPx()))
        }
    }
}

/** Farbiger Lichtschein am oberen Rand, der in den neutralen Grund ausläuft. */
fun Modifier.aura(color: Color, strength: Float = 0.20f, height: Float = 0.46f): Modifier =
    drawBehind {
        drawRect(
            Brush.verticalGradient(
                0f to color.copy(alpha = strength),
                0.45f to color.copy(alpha = strength * 0.45f),
                1f to color.copy(alpha = 0f),
                endY = size.height * height,
            )
        )
    }

/**
 * Form einer Zeile innerhalb einer gemeinsamen Karte. Fällt eine Nachbarzeile weg, rundet sich die
 * Ecke fließend nach.
 */
@Composable
fun groupShape(first: Boolean, last: Boolean, radius: Dp = 20.dp): Shape {
    val t = animateDpAsState(if (first) radius else 0.dp, Springs.calm(), label = "t").value
    val b = animateDpAsState(if (last) radius else 0.dp, Springs.calm(), label = "b").value
    return SmoothShape(
        t.coerceAtLeast(0.dp),
        t.coerceAtLeast(0.dp),
        b.coerceAtLeast(0.dp),
        b.coerceAtLeast(0.dp),
    )
}

/** Haarlinie zwischen Zeilen, eingerückt bis zum Text. */
@Composable
fun Modifier.divider(show: Boolean, start: Dp = 16.dp, end: Dp = 16.dp): Modifier {
    val c = MaterialTheme.colorScheme.outlineVariant
    return if (!show) this
    else
        drawWithContent {
            drawContent()
            val w = size.width - start.toPx() - end.toPx()
            val x = fromStart(start.toPx(), w)
            drawLine(c, Offset(x, size.height), Offset(x + w, size.height), 0.8.dp.toPx())
        }
}

/** Symbolkachel wie ein App-Icon: kräftiger Verlauf, helle Kante, weißes Zeichen. */
@Composable
fun IconTile(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val shape = remember(size) { SmoothShape(size * 0.28f) }
    val brush =
        remember(color) { Brush.linearGradient(listOf(lerp(color, Color.White, 0.30f), color)) }
    Box(
        modifier
            .size(size)
            .background(brush, shape)
            .border(0.8.dp, Color.White.copy(alpha = 0.28f), shape),
        Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * 0.52f), Color.White)
    }
}

object Tile {
    // Gedämpfte Töne für Symbole in Listen
    val Sky = Color(0xFF4C78D0)
    val Leaf = Color(0xFF5B8A62)
    val Clay = Color(0xFFB3683A)
    val Sand = Color(0xFFB9953B)
    val Blue = Color(0xFF2A7BFF)
    val Green = Color(0xFF12B52C)
    val Orange = Color(0xFFFF7A1A)
    val Violet = Color(0xFF8A5BFF)
    val Red = Color(0xFFF2473F)
}

/** Zweifarbiges Symbol: kräftige Linie, darunter dieselbe Farbe als zarte Fläche. */
@Composable
fun DuoIcon(icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    val v =
        remember(icon) {
            ImageVector.Builder(
                    icon.name,
                    icon.defaultWidth,
                    icon.defaultHeight,
                    icon.viewportWidth,
                    icon.viewportHeight,
                )
                .apply {
                    icon.root.forEach { n ->
                        if (n is VectorPath) {
                            addPath(n.pathData, fill = SolidColor(Color.Black.copy(alpha = 0.26f)))
                            addPath(
                                n.pathData,
                                stroke = SolidColor(Color.Black),
                                strokeLineWidth = 1.9f,
                                strokeLineCap = n.strokeLineCap,
                                strokeLineJoin = n.strokeLineJoin,
                            )
                        }
                    }
                }
                .build()
        }
    Icon(v, null, modifier, color)
}
