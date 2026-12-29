package app.mealie.client.data

import android.icu.text.PluralRules
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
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
            val (size, sign) = fractions.minBy { abs(it.first - rest) }
            if (abs(size - rest) < 0.03)
                return if (whole == 0L) sign else number(whole.toDouble(), 0) + sign
        }
        val digits =
            when {
                value >= 100 -> 0
                value >= 10 -> 1
                else -> 2
            }
        return number(value, digits)
    }

    /** At most [digits] decimal places, written as usual in the app's language. */
    fun number(value: Double, digits: Int): String =
        NumberFormat.getInstance()
            .apply {
                isGroupingUsed = false
                maximumFractionDigits = digits
                roundingMode = RoundingMode.HALF_UP
            }
            .format(value)

    /** Reads a typed number, whether with comma or point and in whichever digits. */
    fun parse(text: String): Double? =
        text
            .trim()
            .map { c ->
                if (c.isDigit()) '0' + c.digitToInt() else if (c == ',' || c == '٫') '.' else c
            }
            .joinToString("")
            .toDoubleOrNull()
}
