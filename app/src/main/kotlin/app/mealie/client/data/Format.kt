package app.mealie.client.data

import android.icu.text.DateIntervalFormat
import android.icu.text.ListFormatter
import android.icu.text.PluralRules
import android.icu.util.DateInterval
import android.text.format.DateFormat
import androidx.annotation.PluralsRes
import app.mealie.client.R
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.TextStyle
import java.time.temporal.TemporalAccessor
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.floor

object Quantities {
    private val fractions =
        listOf(
            0.125 to "⅛",
            0.25 to "¼",
            1 / 3.0 to "⅓",
            0.375 to "⅜",
            0.5 to "½",
            0.625 to "⅝",
            2 / 3.0 to "⅔",
            0.75 to "¾",
            0.875 to "⅞",
        )

    /**
     * Android picks plural forms by whole numbers only, so this finds one that takes the same form
     * as [value], such as 4.5.
     */
    fun pluralCount(value: Double): Int {
        if (value % 1.0 == 0.0) return value.toInt()
        val rules = PluralRules.forLocale(Locale.getDefault())
        val form = rules.select(value)
        // Slavic languages have a form of their own for fractions, which reads like the one for
        // two.
        return (0..100).firstOrNull { rules.select(it.toDouble()) == form } ?: 2
    }

    fun format(value: Double, fraction: Boolean = true): String {
        if (value <= 0) return ""
        val whole = floor(value + 0.02).toLong()
        val rest = value - whole
        if (abs(rest) < 0.02) return number(whole.toDouble(), 0)
        if (fraction && value < 20) {
            fractions
                .minBy { abs(it.first - rest) }
                .takeIf { abs(it.first - rest) < 0.03 }
                ?.let {
                    return if (whole == 0L) it.second
                    else "${number(whole.toDouble(), 0)}${it.second}"
                }
        }
        return number(value, if (value >= 100) 0 else if (value >= 10) 1 else 2)
    }

    /** Höchstens [digits] Stellen nach dem Komma, geschrieben wie in der Sprache der App üblich. */
    fun number(value: Double, digits: Int): String =
        NumberFormat.getInstance()
            .apply {
                isGroupingUsed = false
                maximumFractionDigits = digits
                roundingMode = RoundingMode.HALF_UP
            }
            .format(value)

    /** Liest eine getippte Zahl, egal ob mit Komma oder Punkt und in welchen Ziffern. */
    fun parse(text: String): Double? =
        text
            .trim()
            .map { c ->
                if (c.isDigit()) '0' + c.digitToInt() else if (c == ',' || c == '٫') '.' else c
            }
            .joinToString("")
            .toDoubleOrNull()
}

object Durations {
    private val iso =
        Regex("""P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""", RegexOption.IGNORE_CASE)

    /** Eine Zeitangabe wie „10 bis 15 Min“, zerlegt mit den Wörtern der erlaubten Sprachen. */
    private class Pattern(words: List<TimeWords>) {
        private val factors = buildMap {
            words.forEach { w ->
                listOf(w.days to 86400, w.hours to 3600, w.minutes to 60, w.seconds to 1).forEach {
                    (l, f) ->
                    l.forEach { putIfAbsent(it.lowercase(), f) }
                }
            }
        }
        private val regex = run {
            val number = """(\p{Nd}+(?:[.,٫]\p{Nd}+)?)"""
            val to =
                (listOf("-", "–", "—", "~", "〜", "～") + words.flatMap { it.to })
                    .distinct()
                    .joinToString("|", transform = Regex::escape)
            // Nach dem Wort darf kein Buchstabe folgen, sonst wäre „3 Mehl“ eine Minute. Schriften
            // ohne Leerzeichen kennen diese Grenze nicht.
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
                val n = Quantities.parse(m.groupValues[2].ifEmpty { m.groupValues[1] }) ?: 0.0
                m.range to (n * (factors[m.groupValues[3].lowercase()] ?: 0)).toLong()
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

    fun parse(text: String?, language: Locale = Locale.getDefault()): Long? {
        val t = text?.trim().orEmpty()
        if (t.isEmpty()) return null
        iso.matchEntire(t)?.let { m ->
            val (d, h, min, s) = m.destructured
            val sum = d.n() * 86400 + h.n() * 3600 + min.n() * 60 + s.n()
            if (sum > 0) return sum
        }
        if (t.all(Char::isDigit)) return Quantities.parse(t)?.let { it.toLong() * 60 }
        return pattern(language).find(t).sumOf { it.second }.takeIf { it > 0 }
    }

    /** Findet Zeitangaben im Fließtext, damit man sie antippen und als Timer starten kann. */
    fun findIn(text: String, language: Locale = Locale.getDefault()): List<Pair<IntRange, Long>> =
        pattern(language).find(text).filter { it.second in 5..172_800 }.toList()

    private fun String.n() = toLongOrNull() ?: 0L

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

/** Zeitpunkte vom Server, mit oder ohne Zeitzone. Ohne Angabe meint Mealie UTC. */
fun moment(s: String?): Instant? =
    s?.takeIf { it.isNotBlank() }
        ?.let {
            runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull()
                ?: runCatching { LocalDateTime.parse(it).toInstant(ZoneOffset.UTC) }.getOrNull()
        }

/**
 * Datum oder Uhrzeit in der üblichen Reihenfolge der Sprache. [skeleton] nennt nur, was vorkommen
 * soll, etwa „dMMMM“.
 */
fun TemporalAccessor.shown(skeleton: String): String =
    DateTimeFormatter.ofPattern(
            DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton),
            Locale.getDefault(),
        )
        // Von sich aus schreibt der Formatierer immer 0 bis 9, auch wo sonst arabische Ziffern
        // stehen.
        .withDecimalStyle(DecimalStyle.of(Locale.getDefault()))
        .format(this)

/** Datum zum Eintippen, etwa „24.12.2026“ oder „12/24/2026“. */
fun LocalDate.typed(): String = typing().format(this)

fun typedDate(text: String): LocalDate? {
    val t =
        text
            .trim()
            .map { if (it.isDigit()) '0' + it.digitToInt() else it }
            .filter { it.category != CharCategory.FORMAT }
            .joinToString("")
    return runCatching { LocalDate.parse(t, typing()) }.getOrNull()
        ?: runCatching { LocalDate.parse(t) }.getOrNull()
}

private fun typing(): DateTimeFormatter {
    val p =
        DateFormat.getBestDateTimePattern(Locale.getDefault(), "dMyyyy").filter {
            it.category != CharCategory.FORMAT
        }
    return DateTimeFormatter.ofPattern(
        p.replace(Regex("M+"), "M").replace(Regex("d+"), "d"),
        Locale.getDefault(),
    )
}

/** Trennt Aufzählungen von Namen. */
val comma: String
    get() =
        when (Locale.getDefault().language) {
            "ar",
            "fa",
            "ur" -> "، "
            "zh",
            "ja" -> "、"
            else -> ", "
        }

/**
 * Zählt die ersten [max] Namen auf und fasst den Rest zusammen, etwa „Suppe, Brot und 3 weitere“.
 */
fun Collection<String>.listed(max: Int, @PluralsRes more: Int): Txt {
    if (size <= max) return plain(joinToString(comma))
    // Das Bindewort vor dem letzten Eintrag kennt Android für jede Sprache. Der Platzhalter dafür
    // kommt in keinem Namen vor.
    val (before, after) =
        ListFormatter.getInstance(Locale.getDefault())
            .format(take(max) + "\u0000")
            .split('\u0000')
            .let { it[0] to it.getOrElse(1) { "" } }
    return listOf(plain(before), plural(more, size - max), plain(after)).joined("")
}

fun LocalDate.friendly(): Txt {
    val now = LocalDate.now()
    return when (this) {
        now -> txt(R.string.date_today)
        now.minusDays(1) -> txt(R.string.date_yesterday)
        now.plusDays(1) -> txt(R.string.date_tomorrow)
        else -> plain(shown(if (year == now.year) "dMMMM" else "dMMMMyyyy"))
    }
}

/**
 * Datum für mitten im Satz. [friendly] taugt dort nicht: „ab dem Heute“ ist in keiner Sprache
 * richtig.
 */
fun LocalDate.written(): String = shown(if (year == LocalDate.now().year) "dMMMM" else "dMMMMyyyy")

/** Zeitraum in Tagen, etwa „21.–27. Dezember“. */
fun range(from: LocalDate, to: LocalDate): String {
    fun day(d: LocalDate) =
        d.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return DateIntervalFormat.getInstance("dMMMM", Locale.getDefault())
        .format(DateInterval(day(from), day(to)))
}

/** Eine gespeicherte Uhrzeit wie „18:30“ so, wie man sie in der Sprache der App schreibt. */
fun timeOfDay(s: String): String = runCatching { LocalTime.parse(s).shown("jmm") }.getOrDefault(s)

/** Name des Wochentags, wie er allein in einer Zeile oder auf einem Feld steht. */
fun DayOfWeek.label(style: TextStyle = TextStyle.FULL_STANDALONE): String =
    getDisplayName(style, Locale.getDefault()).trimEnd('.').replaceFirstChar {
        it.titlecase(Locale.getDefault())
    }

/**
 * Name des Wochentags für mitten im Satz, so groß oder klein, wie die Sprache ihn dort schreibt.
 */
fun DayOfWeek.written(): String = getDisplayName(TextStyle.FULL, Locale.getDefault())

fun Instant.day(): LocalDate = atZone(ZoneId.systemDefault()).toLocalDate()

fun Instant.clock(): String = atZone(ZoneId.systemDefault()).shown("jmm")

/** „Heute, 18:30" */
fun stamp(s: String?): Txt =
    moment(s)?.let { listOf(it.day().friendly(), plain(it.clock())).joined(", ") } ?: plain("")

/** „29. Dezember um 18:30“, für mitten im Satz. */
fun stampWritten(s: String?): String =
    moment(s)
        ?.atZone(ZoneId.systemDefault())
        ?.let { it.shown(if (it.year == LocalDate.now().year) "dMMMMjmm" else "dMMMMyyyyjmm") }
        .orEmpty()

/**
 * Zerlegt eine getippte Einkaufszeile in einzelne Artikel. Ein Komma zwischen Ziffern gehört zur
 * Zahl.
 */
fun shoppingLines(text: String): List<String> =
    text
        .split(Regex("""[\n،、，]|(?<!\p{Nd}),|,(?!\p{Nd})"""))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
