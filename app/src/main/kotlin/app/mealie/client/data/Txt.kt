package app.mealie.client.data

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/**
 * A text without a language yet. Everything outside the interface passes it on like this; only when
 * it is shown does [resolve] turn it into the app's language. Placeholders may be such texts, too.
 */
sealed interface Txt {
    data class Res(@param:StringRes val id: Int, val args: List<Any?> = emptyList()) : Txt

    data class Plural(@param:PluralsRes val id: Int, val count: Int, val args: List<Any?>) : Txt

    /** Comes ready-made from the server or the user and is not translated. */
    data class Plain(val text: String) : Txt

    data class Joined(val parts: List<Txt>, val separator: String) : Txt
}

fun txt(@StringRes id: Int, vararg args: Any?): Txt = Txt.Res(id, args.toList())

/** [count] picks the form and is the first placeholder, [args] are the others. */
fun plural(@PluralsRes id: Int, count: Int, vararg args: Any?): Txt =
    Txt.Plural(id, count, listOf(count) + args)

fun plain(text: String): Txt = Txt.Plain(text)

fun List<Txt>.joined(separator: String): Txt = Txt.Joined(this, separator)

fun Txt.resolve(res: Resources): String {
    fun values(l: List<Any?>) = l.map { if (it is Txt) it.resolve(res) else it }.toTypedArray()
    return when (this) {
        is Txt.Res -> if (args.isEmpty()) res.getString(id) else res.getString(id, *values(args))
        is Txt.Plural -> res.getQuantityString(id, count, *values(args))
        is Txt.Plain -> text
        is Txt.Joined -> parts.joinToString(separator) { it.resolve(res) }
    }
}
