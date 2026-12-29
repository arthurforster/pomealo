package app.mealie.client.data

import app.mealie.client.R
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object Durations {
    private val iso =
        Regex("""P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""", RegexOption.IGNORE_CASE)

    /** Finds durations such as "10 to 15 min", using the words of the given languages. */
    private class Pattern(words: List<TimeWords>) {
        /** Seconds per unit. If languages share a word, the first one wins. */
        private val factors = buildMap {
            words.forEach { w ->
                w.days.forEach { putIfAbsent(it.lowercase(), 86400) }
                w.hours.forEach { putIfAbsent(it.lowercase(), 3600) }
                w.minutes.forEach { putIfAbsent(it.lowercase(), 60) }
                w.seconds.forEach { putIfAbsent(it.lowercase(), 1) }
            }
        }
        private val regex = run {
            val number = """(\p{Nd}+(?:[.,٫]\p{Nd}+)?)"""
            val to =
                (listOf("-", "–", "—", "~", "〜", "～") + words.flatMap { it.to })
                    .distinct()
                    .joinToString("|", transform = Regex::escape)
            // No letter may follow the unit, otherwise the German "3 Mehl" (flour) would be three
            // minutes. Scripts without spaces have no such border.
            val unit =
                factors.keys
                    .sortedByDescending { it.length }
                    .joinToString("|") {
                        Regex.escape(it) + if (it.last().spaced) """(?!\p{L})""" else ""
                    }
            val never = words.flatMap { it.never }.joinToString("") { "(?!${Regex.escape(it)})" }
            Regex("""$number\s*(?:(?:$to)\s*$number\s*)?$never($unit)""", RegexOption.IGNORE_CASE)
        }

        fun find(text: String): Sequence<Pair<IntRange, Long>> =
            regex.findAll(text).map { m ->
                val (from, to, unit) = m.destructured
                val count = Quantities.parse(to.ifEmpty { from }) ?: 0.0
                m.range to (count * (factors[unit.lowercase()] ?: 0)).toLong()
            }

        private val Char.spaced
            get() =
                when (Character.UnicodeScript.of(code)) {
                    Character.UnicodeScript.HAN,
                    Character.UnicodeScript.HIRAGANA,
                    Character.UnicodeScript.KATAKANA,
                    Character.UnicodeScript.HANGUL,
                    Character.UnicodeScript.THAI -> false
                    else -> true
                }
    }

    private val patterns = ConcurrentHashMap<String, Pattern>()

    private fun pattern(l: Locale) = patterns.getOrPut(l.language) { Pattern(TimeWords.of(l)) }

    /** Seconds in a text such as "PT1H30M" or "1 h 30 min". A bare number means minutes. */
    fun parse(text: String?, language: Locale = Locale.getDefault()): Long? {
        val t = text?.trim().orEmpty()
        if (t.isEmpty()) return null
        iso.matchEntire(t)?.let { m ->
            val (d, h, min, s) = m.destructured
            val sum = d.count() * 86400 + h.count() * 3600 + min.count() * 60 + s.count()
            if (sum > 0) return sum
        }
        if (t.all(Char::isDigit)) return Quantities.parse(t)?.let { it.toLong() * 60 }
        return pattern(language).find(t).sumOf { it.second }.takeIf { it > 0 }
    }

    /** Finds durations in running text, so that a tap on them can start a timer. */
    fun findIn(text: String, language: Locale = Locale.getDefault()): List<Pair<IntRange, Long>> =
        pattern(language).find(text).filter { it.second in 5..172_800 }.toList()

    private fun String.count() = toLongOrNull() ?: 0L

    fun label(seconds: Long?, text: String?): Txt? {
        val s = seconds ?: parse(text) ?: return text?.takeIf { it.isNotBlank() }?.let(::plain)
        return compact(s)
    }

    fun compact(s: Long): Txt {
        val d = (s / 86400).toInt()
        val h = (s % 86400 / 3600).toInt()
        val m = (s % 3600 / 60).toInt()
        return buildList {
                if (d > 0) add(txt(R.string.duration_days, d))
                if (h > 0) add(txt(R.string.duration_hours, h))
                if (m > 0) add(txt(R.string.duration_minutes, m))
                if (isEmpty()) add(txt(R.string.duration_seconds, s.toInt()))
            }
            .joined(" ")
    }

    fun clock(s: Long): String {
        val h = s / 3600
        val m = s % 3600 / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
    }
}
