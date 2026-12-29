package app.mealie.client.data

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/**
 * Ein Text, der noch keine Sprache hat. Alles außerhalb der Oberfläche reicht ihn so weiter; erst
 * beim Anzeigen wird daraus mit [resolve] der Text in der Sprache der App. Platzhalter dürfen
 * selbst wieder solche Texte sein.
 */
sealed interface Txt {
    data class Res(@param:StringRes val id: Int, val args: List<Any?> = emptyList()) : Txt

    data class Plural(@param:PluralsRes val id: Int, val count: Int, val args: List<Any?>) : Txt

    /** Kommt fertig vom Server oder vom Nutzer und wird nicht übersetzt. */
    data class Plain(val text: String) : Txt

    data class Joined(val parts: List<Txt>, val separator: String) : Txt
}

fun txt(@StringRes id: Int, vararg args: Any?): Txt = Txt.Res(id, args.toList())

/** [count] wählt die Form und ist der erste Platzhalter, [args] sind die weiteren. */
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
