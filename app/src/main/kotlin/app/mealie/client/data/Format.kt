package app.mealie.client.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

object Quantities {
    private val fractions = listOf(
        0.125 to "⅛", 0.25 to "¼", 1 / 3.0 to "⅓", 0.375 to "⅜", 0.5 to "½",
        0.625 to "⅝", 2 / 3.0 to "⅔", 0.75 to "¾", 0.875 to "⅞",
    )

    fun format(value: Double, fraction: Boolean = true): String {
        if (value <= 0) return ""
        val whole = floor(value + 0.02).toLong()
        val rest = value - whole
        if (abs(rest) < 0.02) return whole.toString()
        if (fraction && value < 20) {
            fractions.minBy { abs(it.first - rest) }.takeIf { abs(it.first - rest) < 0.03 }?.let {
                return if (whole == 0L) it.second else "$whole${it.second}"
            }
        }
        val rounded = when {
            value >= 100 -> return value.roundToLong().toString()
            value >= 10 -> String.format(Locale.GERMANY, "%.1f", value)
            else -> String.format(Locale.GERMANY, "%.2f", value)
        }
        return rounded.trimEnd('0').trimEnd(',')
    }
}

object Durations {
    private val iso = Regex("""P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""", RegexOption.IGNORE_CASE)
    private val part = Regex(
        """(\d+(?:[.,]\d+)?)\s*(?:(?:-|–|bis)\s*(\d+(?:[.,]\d+)?)\s*)?(tage?n?|days?|stunden?|std\.?|hours?|hrs?|h|minuten?|min\.?|minutes?|mins?|m|sekunden?|sek\.?|seconds?|secs?|s)(?![a-zäöüß])""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(text: String?): Long? {
        val t = text?.trim().orEmpty()
        if (t.isEmpty()) return null
        iso.matchEntire(t)?.let { m ->
            val (d, h, min, s) = m.destructured
            val sum = d.n() * 86400 + h.n() * 3600 + min.n() * 60 + s.n()
            if (sum > 0) return sum
        }
        t.toLongOrNull()?.let { return it * 60 }
        return part.findAll(t).sumOf { it.seconds() }.takeIf { it > 0 }
    }

    /** Findet Zeitangaben im Fließtext, damit man sie antippen und als Timer starten kann. */
    fun findIn(text: String): List<Pair<IntRange, Long>> =
        part.findAll(text).map { it.range to it.seconds() }.filter { it.second in 5..172_800 }.toList()

    private fun MatchResult.seconds(): Long {
        val n = (groupValues[2].ifEmpty { groupValues[1] }).replace(',', '.').toDouble()
        val u = groupValues[3].lowercase()
        val f = when {
            u.startsWith("t") || u.startsWith("d") -> 86400
            u.startsWith("st") || u.startsWith("h") -> 3600
            u.startsWith("m") -> 60
            else -> 1
        }
        return (n * f).toLong()
    }

    private fun String.n() = toLongOrNull() ?: 0L

    fun label(seconds: Long?, text: String?): String? {
        val s = seconds ?: parse(text) ?: return text?.takeIf { it.isNotBlank() }
        return compact(s)
    }

    fun compact(s: Long): String {
        val d = s / 86400; val h = s % 86400 / 3600; val m = s % 3600 / 60
        return buildList {
            if (d > 0) add("$d Tg")
            if (h > 0) add("$h Std")
            if (m > 0) add("$m Min")
            if (isEmpty()) add("$s Sek")
        }.joinToString(" ")
    }

    fun clock(s: Long): String {
        val h = s / 3600; val m = s % 3600 / 60; val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
    }
}

/** Zeitpunkte vom Server, mit oder ohne Zeitzone. Ohne Angabe meint Mealie UTC. */
fun moment(s: String?): java.time.Instant? = s?.takeIf { it.isNotBlank() }?.let {
    runCatching { java.time.OffsetDateTime.parse(it).toInstant() }.getOrNull() ?: runCatching { java.time.LocalDateTime.parse(it).toInstant(java.time.ZoneOffset.UTC) }.getOrNull()
}

fun java.time.LocalDate.friendly(): String {
    val now = java.time.LocalDate.now()
    return when (this) {
        now -> "Heute"; now.minusDays(1) -> "Gestern"; now.plusDays(1) -> "Morgen"
        else -> format(java.time.format.DateTimeFormatter.ofPattern(if (year == now.year) "d. MMMM" else "d. MMMM yyyy", java.util.Locale.GERMAN))
    }
}
fun java.time.Instant.day(): java.time.LocalDate = atZone(java.time.ZoneId.systemDefault()).toLocalDate()
fun java.time.Instant.clock(): String = atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
/** „Heute, 18:30" */
fun stamp(s: String?): String = moment(s)?.let { "${it.day().friendly()}, ${it.clock()}" }.orEmpty()
