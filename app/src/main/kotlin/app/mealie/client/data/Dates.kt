package app.mealie.client.data

import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.text.format.DateFormat
import app.mealie.client.R
import java.text.DecimalFormatSymbols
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

/** A point in time from the server, with or without a time zone. Without one Mealie means UTC. */
fun moment(s: String?): Instant? =
    s?.takeIf { it.isNotBlank() }
        ?.let {
            runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull()
                ?: runCatching { LocalDateTime.parse(it).toInstant(ZoneOffset.UTC) }.getOrNull()
        }

/**
 * Date or time in the usual order of the language. [skeleton] only names what should appear, such
 * as "dMMMM".
 */
fun TemporalAccessor.shown(skeleton: String): String =
    DateTimeFormatter.ofPattern(
            DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton),
            Locale.getDefault(),
        )
        // On its own the formatter always writes 0 to 9, even where Arabic digits are used
        // everywhere else.
        .withDecimalStyle(DecimalStyle.of(Locale.getDefault()))
        .format(this)

/** A date the way people type it, such as "24.12.2026" or "12/24/2026". */
fun LocalDate.typed(): String = typing().format(this)

/** Reads what [typed] writes, and ISO dates. */
fun typedDate(text: String): LocalDate? {
    val digits =
        text
            .trim()
            .map { if (it.isDigit()) '0' + it.digitToInt() else it }
            .filter { it.category != CharCategory.FORMAT }
            .joinToString("")
    return runCatching { LocalDate.parse(digits, typing()) }.getOrNull()
        ?: runCatching { LocalDate.parse(digits) }.getOrNull()
}

private fun typing(): DateTimeFormatter {
    val pattern =
        DateFormat.getBestDateTimePattern(Locale.getDefault(), "dMyyyy").filter {
            it.category != CharCategory.FORMAT
        }
    // Single letters read both "1" and "01".
    return DateTimeFormatter.ofPattern(
        pattern.replace(Regex("M+"), "M").replace(Regex("d+"), "d"),
        Locale.getDefault(),
    )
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
 * Date for the middle of a sentence. [friendly] does not work there: "starting on Today" is wrong
 * in every language.
 */
fun LocalDate.written(): String = shown(if (year == LocalDate.now().year) "dMMMM" else "dMMMMyyyy")

/** A period of days, such as "December 21 – 27". */
fun range(from: LocalDate, to: LocalDate): String {
    val locale = Locale.getDefault()
    // Chinese would spell the months out ("十二月"), which nobody writes in a date.
    val skeleton = if (locale.language == "zh") "dMMM" else "dMMMM"
    fun day(d: LocalDate) =
        d.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return DateIntervalFormat.getInstance(skeleton, locale)
        .format(DateInterval(day(from), day(to)))
        .withLocalDigits()
}

/** Some system formatters write 0–9 where the rest of the app uses the digits of the language. */
private fun String.withLocalDigits(): String {
    val zero = DecimalFormatSymbols.getInstance().zeroDigit
    return map { if (it in '0'..'9') zero + (it - '0') else it }.joinToString("")
}

/** A stored time such as "18:30", written as usual in the app's language. */
fun timeOfDay(s: String): String = runCatching { LocalTime.parse(s).shown("jmm") }.getOrDefault(s)

/** Name of the weekday when it stands alone, in a row or on a field. */
fun DayOfWeek.label(style: TextStyle = TextStyle.FULL_STANDALONE): String =
    getDisplayName(style, Locale.getDefault()).trimEnd('.').replaceFirstChar {
        it.titlecase(Locale.getDefault())
    }

/** Name of the weekday for the middle of a sentence, in upper or lower case as is right there. */
fun DayOfWeek.written(): String = getDisplayName(TextStyle.FULL, Locale.getDefault())

fun Instant.day(): LocalDate = atZone(ZoneId.systemDefault()).toLocalDate()

fun Instant.clock(): String = atZone(ZoneId.systemDefault()).shown("jmm")

/** "Today, 6:30 PM" */
fun stamp(s: String?): Txt =
    moment(s)?.let { listOf(it.day().friendly(), plain(it.clock())).joined(", ") } ?: plain("")

/** "December 29 at 6:30 PM", for the middle of a sentence. */
fun stampWritten(s: String?): String =
    moment(s)
        ?.atZone(ZoneId.systemDefault())
        ?.let { it.shown(if (it.year == LocalDate.now().year) "dMMMMjmm" else "dMMMMyyyyjmm") }
        .orEmpty()
