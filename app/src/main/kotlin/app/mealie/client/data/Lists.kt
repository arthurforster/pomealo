package app.mealie.client.data

import android.icu.text.ListFormatter
import androidx.annotation.PluralsRes
import java.util.Locale

/** Separates names in a list. */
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

/** Lists the first [max] names and sums up the rest, such as "Soup, Bread and 3 more". */
fun Collection<String>.listed(max: Int, @PluralsRes more: Int): Txt {
    if (size <= max) return plain(joinToString(comma))
    // Android knows the "and" before the last entry in every language. The placeholder for that
    // entry never occurs in a name.
    val list = ListFormatter.getInstance(Locale.getDefault()).format(take(max) + "\u0000")
    val before = plain(list.substringBefore('\u0000'))
    val after = plain(list.substringAfter('\u0000', ""))
    return listOf(before, plural(more, size - max), after).joined("")
}

/** Splits typed shopping text into single items. A comma between digits belongs to the number. */
fun shoppingLines(text: String): List<String> =
    text
        .split(Regex("""[\n،、，]|(?<!\p{Nd}),|,(?!\p{Nd})"""))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
