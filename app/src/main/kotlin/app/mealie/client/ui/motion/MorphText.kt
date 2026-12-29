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
import androidx.compose.ui.graphics.drawscope.DrawScope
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

/** One drawn character. Without [fromX] it is new, without [toX] it is on its way out. */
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
    val fromWidth: Float,
    val toWidth: Float,
    val height: Int,
    val baseline: Float,
    /** The text changes as a whole: the old one leaves upwards, the new one follows from below. */
    val whole: Boolean,
    /** Where the leaving word was, if it had not fully arrived yet: 0 is at rest, 1 still below. */
    val late: Float,
) {
    /** Width to start from, which differs from [fromWidth] when a change interrupts another. */
    var startWidth = fromWidth
}

/**
 * Text that moves on instead of being swapped: the old one leaves upwards, the new one follows from
 * below, and the width glides along. If only a number inside it changes, the words around it stay
 * and just the digits move; with [MorphMode.Digits] they roll like a counter. Everything is drawn
 * in a single draw call, without recomposing per frame. Whatever does not fit the width is drawn
 * smaller instead of being cut off.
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
        remember(style, measurer) {
            mutableStateOf(morphBetween(measurer, style, text, text, mode))
        }
    var up by remember { mutableStateOf(true) }

    LaunchedEffect(text, style, mode) {
        if (morph.to != text) {
            // Fast changes interrupt each other: go on from what is on screen right now.
            val late = if (morph.whole) (1f - progress.value).coerceIn(0f, 1f) else 0f
            val width = lerp(morph.startWidth, morph.toWidth, progress.value)
            val next = morphBetween(measurer, style, morph.to, text, mode, late)
            up = next.whole || numeric(text) >= numeric(morph.to)
            next.startWidth = width
            morph = next
            progress.snapTo(0f)
            progress.animateTo(
                1f,
                if (next.whole || mode == MorphMode.Digits) Springs.smooth() else Springs.snappy(),
            )
        }
    }

    Spacer(
        modifier
            .semantics { this.text = AnnotatedString(text) }
            .layout { measurable, constraints ->
                val current = morph
                val width =
                    lerp(current.startWidth, current.toWidth, progress.value)
                        .coerceAtLeast(0f)
                        .roundToInt()
                        .coerceIn(
                            constraints.minWidth,
                            constraints.maxWidth.coerceAtLeast(constraints.minWidth),
                        )
                val height = current.height.coerceIn(constraints.minHeight, constraints.maxHeight)
                val placeable = measurable.measure(Constraints.fixed(width, height))
                val baselines: Map<AlignmentLine, Int> =
                    mapOf(
                        FirstBaseline to current.baseline.roundToInt(),
                        LastBaseline to current.baseline.roundToInt(),
                    )
                layout(width, height, baselines) { placeable.place(0, 0) }
            }
            .drawBehind { drawMorph(morph, progress.value, ink, mode, up) }
    )
}

private fun DrawScope.drawMorph(
    morph: Morph,
    progress: Float,
    ink: Color,
    mode: MorphMode,
    up: Boolean,
) {
    val needed = lerp(morph.startWidth, morph.toWidth, progress)
    val fit = if (needed > size.width + 1f && needed > 0f) size.width / needed else 1f
    // In a right-to-left line the text sits at the right edge while the width is still changing.
    val rtl = layoutDirection == LayoutDirection.Rtl
    val fromShift = if (rtl) size.width - morph.fromWidth else 0f
    val toShift = if (rtl) size.width - morph.toWidth else 0f
    val reach = if (morph.whole) 0.9f else if (mode == MorphMode.Digits) 0.72f else 0.34f
    val travel = size.height * reach * (if (up) 1f else -1f)

    scale(fit, fit, Offset(if (rtl) size.width else 0f, morph.baseline)) {
        morph.glyphs.forEach { glyph ->
            val from = glyph.fromX?.let { fromShift + it }
            val to = glyph.toX?.let { toShift + it }
            // Japanese characters sit lower in their line than digits do.
            val top = morph.baseline - glyph.layout.firstBaseline
            if (from != null && to != null) {
                drawText(glyph.layout, ink, Offset(lerp(from, to, progress), top))
                return@forEach
            }
            // Each character starts a little later, so the motion runs through the word like a
            // small wave.
            val delay = (glyph.order * 0.045f).coerceAtMost(0.36f)
            val t = ((progress - delay) / (1f - delay)).coerceIn(0f, 1.2f)
            if (to != null) {
                drawFading(
                    glyph.layout,
                    ink,
                    Offset(to, top + (1f - t) * travel),
                    t.coerceIn(0f, 1f),
                )
            } else if (from != null) {
                val alpha = (1f - morph.late) * (1f - t * 1.7f).coerceIn(0f, 1f)
                drawFading(
                    glyph.layout,
                    ink,
                    Offset(from, top + lerp(morph.late, -1f, t) * travel),
                    alpha,
                )
            }
        }
    }
}

private fun DrawScope.drawFading(layout: TextLayoutResult, ink: Color, at: Offset, alpha: Float) {
    if (alpha > 0.01f) drawText(layout, ink, at, alpha = alpha * ink.alpha)
}

/** The number in [s], to know whether a counter goes up or down. "٫" is the Arabic decimal sign. */
private fun numeric(s: String): Double =
    Quantities.parse(s.filter { it.isDigit() || it in ".,٫" }) ?: 0.0

/** Whether the text may be drawn letter by letter without losing ligatures or accents. */
private fun separable(s: String) = s.all { c ->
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

private fun morphBetween(
    measurer: TextMeasurer,
    style: TextStyle,
    from: String,
    to: String,
    mode: MorphMode,
    late: Float = 0f,
): Morph =
    if (sameWords(from, to) && separable(from) && separable(to))
        morphLetters(measurer, style, from, to, mode)
    else morphWords(measurer, style, from, to, late)

/** Whether both texts have a number in them and differ in nothing else. */
private fun sameWords(a: String, b: String) =
    a.any(Char::isDigit) &&
        b.any(Char::isDigit) &&
        a.filter(::isWord).let { x ->
            val y = b.filter(::isWord)
            // "1 recipe" and "2 recipes" count as the same.
            x.startsWith(y) || y.startsWith(x)
        }

private fun isWord(c: Char) = c.isLetter()

/**
 * The words that differ leave and enter in one piece. Words both texts share at the beginning or
 * the end stay and glide along.
 */
private fun morphWords(
    measurer: TextMeasurer,
    base: TextStyle,
    from: String,
    to: String,
    late: Float,
): Morph {
    val apart = from != to && separable(from) && separable(to)
    val style = if (apart) base.copy(textDirection = TextDirection.Ltr) else base
    fun measure(s: String) = measurer.measure(s, style, maxLines = 1, softWrap = false)
    val fromLayout = measure(from)
    val toLayout = if (from == to) fromLayout else measure(to)
    if (from == to) {
        val still = listOf(Glyph(to, toLayout, 0f, 0f, 0))
        return morphOf(from, to, still, fromLayout, toLayout, whole = true, late)
    }
    val head = if (apart) sharedHead(from, to) else 0
    val tail = if (apart) sharedTail(from.drop(head), to.drop(head)) else 0
    val glyphs = buildList {
        fun x(layout: TextLayoutResult, at: Int) =
            if (apart) layout.getHorizontalPosition(at, true) else 0f
        fun add(part: String, start: Int?, end: Int?) {
            if (part.isBlank()) return
            val old = start?.let { x(fromLayout, it) }
            add(Glyph(part, measure(part), old, end?.let { x(toLayout, it) }, 0))
        }
        add(from.take(head), 0, 0)
        add(from.substring(head, from.length - tail), head, null)
        add(to.substring(head, to.length - tail), null, head)
        add(from.takeLast(tail), from.length - tail, to.length - tail)
    }
    return morphOf(from, to, glyphs, fromLayout, toLayout, whole = true, late)
}

/** Length of the whole words, with their spaces, that both texts start with. */
private fun sharedHead(a: String, b: String): Int {
    val same = a.commonPrefixWith(b).length
    return a.take(same).lastIndexOf(' ') + 1
}

/** Length of the whole words, with their spaces, that both texts end with. */
private fun sharedTail(a: String, b: String): Int {
    val end = a.commonSuffixWith(b)
    val space = end.indexOf(' ')
    return if (space < 0) 0 else end.length - space
}

private fun morphLetters(
    measurer: TextMeasurer,
    base: TextStyle,
    from: String,
    to: String,
    mode: MorphMode,
): Morph {
    val style = base.copy(textDirection = TextDirection.Ltr)
    val fromLayout = measurer.measure(from, style, maxLines = 1, softWrap = false)
    val toLayout =
        if (from == to) fromLayout else measurer.measure(to, style, maxLines = 1, softWrap = false)
    // Index in the old text to index in the new one, for every character that stays.
    val kept =
        when {
            from == to -> from.indices.associateWith { it }
            mode == MorphMode.Digits -> rightAligned(from, to)
            else -> lcs(from, to)
        }
    val taken = kept.values.toSet()
    val glyphs = ArrayList<Glyph>(from.length + to.length)
    from.forEachIndexed { i, char ->
        if (char != ' ')
            glyphs +=
                Glyph(
                    char.toString(),
                    measurer.measure(char.toString(), style),
                    fromLayout.getHorizontalPosition(i, true),
                    kept[i]?.let { toLayout.getHorizontalPosition(it, true) },
                    i,
                )
    }
    to.forEachIndexed { i, char ->
        if (char != ' ' && i !in taken)
            glyphs +=
                Glyph(
                    char.toString(),
                    measurer.measure(char.toString(), style),
                    null,
                    toLayout.getHorizontalPosition(i, true),
                    i,
                )
    }
    return morphOf(from, to, glyphs, fromLayout, toLayout)
}

private fun morphOf(
    from: String,
    to: String,
    glyphs: List<Glyph>,
    fromLayout: TextLayoutResult,
    toLayout: TextLayoutResult,
    whole: Boolean = false,
    late: Float = 0f,
) =
    Morph(
        from,
        to,
        glyphs,
        fromLayout.size.width.toFloat(),
        toLayout.size.width.toFloat(),
        maxOf(fromLayout.size.height, toLayout.size.height),
        toLayout.firstBaseline,
        whole,
        late,
    )

/** Pairs digits by place value, so the ones roll to the ones and the tens to the tens. */
private fun rightAligned(a: String, b: String): Map<Int, Int> = buildMap {
    for (k in 1..minOf(a.length, b.length)) if (a[a.length - k] == b[b.length - k])
        put(a.length - k, b.length - k)
}

/** Longest common subsequence, as index in [a] to index in [b]. Long texts just cross-fade. */
private fun lcs(a: String, b: String): Map<Int, Int> {
    if (a.length > 60 || b.length > 60) return emptyMap()
    val length = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in a.indices.reversed()) for (j in b.indices.reversed()) {
        length[i][j] =
            if (a[i] == b[j]) length[i + 1][j + 1] + 1
            else maxOf(length[i + 1][j], length[i][j + 1])
    }
    val out = HashMap<Int, Int>()
    var i = 0
    var j = 0
    while (i < a.length && j < b.length) when {
        a[i] == b[j] -> {
            out[i++] = j++
        }
        length[i + 1][j] >= length[i][j + 1] -> i++
        else -> j++
    }
    return out
}
