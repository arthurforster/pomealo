package app.mealie.client.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import app.mealie.client.data.Quantities
import kotlin.math.roundToInt

enum class MorphMode {
    Letters,
    Digits,
}

private class Glyph(
    val char: String,
    val layout: TextLayoutResult,
    val fromX: Float?,
    val toX: Float?,
    val order: Int,
)

private class Morph(
    val from: String,
    val to: String,
    val glyphs: List<Glyph>,
    val fromW: Float,
    val toW: Float,
    val height: Int,
    val baseline: Float,
)

/**
 * Text, der sich verwandelt statt ausgetauscht zu werden: gemeinsame Buchstaben gleiten an ihren
 * neuen Platz, neue blenden ein. Mit [MorphMode.Digits] rollen Ziffern wie bei einem Zählwerk.
 * Gezeichnet wird alles in einem einzigen Draw-Aufruf, ohne Rekomposition pro Bild. Schriften,
 * deren Buchstaben sich verbinden (Arabisch, Hindi, Thai …), wechseln als ganzes Wort. Was nicht in
 * die Breite passt, wird kleiner gezeichnet statt abgeschnitten.
 */
@Composable
fun MorphText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    mode: MorphMode = MorphMode.Letters,
) {
    val measurer = rememberTextMeasurer(48)
    val ink = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    val progress = remember { Animatable(1f) }
    var morph by
        remember(style, measurer) { mutableStateOf(build(measurer, style, text, text, mode)) }
    var up by remember { mutableStateOf(true) }

    LaunchedEffect(text, style, mode) {
        if (morph.to != text) {
            up = numeric(text) >= numeric(morph.to)
            morph = build(measurer, style, morph.to, text, mode)
            progress.snapTo(0f)
            progress.animateTo(
                1f,
                if (mode == MorphMode.Digits) Springs.smooth() else Springs.snappy(),
            )
        }
    }

    Spacer(
        modifier
            .semantics { this.text = AnnotatedString(text) }
            .layout { m, c ->
                val mo = morph
                val w =
                    lerp(mo.fromW, mo.toW, progress.value)
                        .coerceAtLeast(0f)
                        .roundToInt()
                        .coerceIn(c.minWidth, c.maxWidth.coerceAtLeast(c.minWidth))
                val h = mo.height.coerceIn(c.minHeight, c.maxHeight)
                val p = m.measure(Constraints.fixed(w, h))
                val base: Map<AlignmentLine, Int> =
                    mapOf(
                        FirstBaseline to mo.baseline.roundToInt(),
                        LastBaseline to mo.baseline.roundToInt(),
                    )
                layout(w, h, base) { p.place(0, 0) }
            }
            .drawBehind {
                val mo = morph
                val p = progress.value
                val h = size.height
                val need = lerp(mo.fromW, mo.toW, p)
                val fit = if (need > size.width + 1f && need > 0f) size.width / need else 1f
                val rtl = layoutDirection == LayoutDirection.Rtl
                scale(fit, fit, Offset(if (rtl) size.width else 0f, mo.baseline)) {
                    mo.glyphs.forEach { g ->
                        // In einer Zeile von rechts nach links sitzt der Text am rechten Rand,
                        // solange sich die Breite noch ändert.
                        val a = g.fromX?.let { if (rtl) size.width - mo.fromW + it else it }
                        val b = g.toX?.let { if (rtl) size.width - mo.toW + it else it }
                        if (a != null && b != null) {
                            drawText(g.layout, ink, Offset(lerp(a, b, p), 0f))
                        } else {
                            // Versatz pro Zeichen: die Bewegung läuft wie eine kleine Welle durch
                            // das Wort.
                            val delay = (g.order * 0.045f).coerceAtMost(0.36f)
                            val t = ((p - delay) / (1f - delay)).coerceIn(0f, 1.2f)
                            val dir = if (up) 1f else -1f
                            val travel = if (mode == MorphMode.Digits) h * 0.72f else h * 0.34f
                            if (b != null) {
                                val alpha = t.coerceIn(0f, 1f)
                                if (alpha > 0.01f)
                                    drawText(
                                        g.layout,
                                        ink,
                                        Offset(b, (1f - t) * travel * dir),
                                        alpha = alpha * ink.alpha,
                                    )
                            } else if (a != null) {
                                val alpha = (1f - t * 1.7f).coerceIn(0f, 1f)
                                if (alpha > 0.01f)
                                    drawText(
                                        g.layout,
                                        ink,
                                        Offset(a, -t * travel * dir),
                                        alpha = alpha * ink.alpha,
                                    )
                            }
                        }
                    }
                }
            }
    )
}

private fun numeric(s: String): Double =
    Quantities.parse(s.filter { it.isDigit() || it in ".,٫" }) ?: 0.0

/**
 * Ob man den Text Buchstabe für Buchstabe zeichnen darf, ohne dass Verbindungen oder Akzente
 * verloren gehen.
 */
private fun loose(s: String) = s.all { c ->
    c.isDigit() ||
        !c.isSurrogate() &&
            c.category != CharCategory.NON_SPACING_MARK &&
            when (Character.UnicodeScript.of(c.code)) {
                Character.UnicodeScript.LATIN,
                Character.UnicodeScript.CYRILLIC,
                Character.UnicodeScript.GREEK,
                Character.UnicodeScript.HAN,
                Character.UnicodeScript.HIRAGANA,
                Character.UnicodeScript.KATAKANA,
                Character.UnicodeScript.HANGUL,
                Character.UnicodeScript.COMMON -> true
                else -> false
            }
}

private fun build(
    m: TextMeasurer,
    base: TextStyle,
    from: String,
    to: String,
    mode: MorphMode,
): Morph {
    if (!loose(from) || !loose(to)) {
        val a = m.measure(from, base, maxLines = 1, softWrap = false)
        val b = if (from == to) a else m.measure(to, base, maxLines = 1, softWrap = false)
        val glyphs =
            if (from == to) listOf(Glyph(to, b, 0f, 0f, 0))
            else listOf(Glyph(from, a, 0f, null, 0), Glyph(to, b, null, 0f, 0))
        return Morph(
            from,
            to,
            glyphs,
            a.size.width.toFloat(),
            b.size.width.toFloat(),
            maxOf(a.size.height, b.size.height),
            b.firstBaseline,
        )
    }
    val style = base.copy(textDirection = TextDirection.Ltr)
    val lf = m.measure(from, style, maxLines = 1, softWrap = false)
    val lt = if (from == to) lf else m.measure(to, style, maxLines = 1, softWrap = false)
    val pairs =
        if (from == to) from.indices.associateWith { it }
        else if (mode == MorphMode.Digits) rightAligned(from, to) else lcs(from, to)
    val used = pairs.values.toSet()
    val glyphs = ArrayList<Glyph>(from.length + to.length)
    from.forEachIndexed { i, ch ->
        if (ch != ' ') {
            val j = pairs[i]
            glyphs +=
                Glyph(
                    ch.toString(),
                    m.measure(ch.toString(), style),
                    lf.getHorizontalPosition(i, true),
                    j?.let { lt.getHorizontalPosition(it, true) },
                    i,
                )
        }
    }
    to.forEachIndexed { j, ch ->
        if (ch != ' ' && j !in used)
            glyphs +=
                Glyph(
                    ch.toString(),
                    m.measure(ch.toString(), style),
                    null,
                    lt.getHorizontalPosition(j, true),
                    j,
                )
    }
    return Morph(
        from,
        to,
        glyphs,
        lf.size.width.toFloat(),
        lt.size.width.toFloat(),
        maxOf(lf.size.height, lt.size.height),
        lt.firstBaseline,
    )
}

private fun rightAligned(a: String, b: String): Map<Int, Int> = buildMap {
    for (k in 1..minOf(a.length, b.length)) if (a[a.length - k] == b[b.length - k])
        put(a.length - k, b.length - k)
}

private fun lcs(a: String, b: String): Map<Int, Int> {
    if (a.length > 60 || b.length > 60) return emptyMap()
    val t = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in a.indices.reversed()) for (j in b.indices.reversed()) {
        t[i][j] = if (a[i] == b[j]) t[i + 1][j + 1] + 1 else maxOf(t[i + 1][j], t[i][j + 1])
    }
    val out = HashMap<Int, Int>()
    var i = 0
    var j = 0
    while (i < a.length && j < b.length) when {
        a[i] == b[j] -> {
            out[i++] = j++
        }
        t[i + 1][j] >= t[i][j + 1] -> i++
        else -> j++
    }
    return out
}
