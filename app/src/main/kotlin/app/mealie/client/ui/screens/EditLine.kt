package app.mealie.client.ui.screens

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.ui.components.text
import java.util.UUID
import kotlinx.serialization.json.JsonObject

/**
 * An ingredient or a step in the editor. [raw] is what the server sent; it is kept so that fields
 * the app does not show are never lost.
 */
class EditLine(
    raw: JsonObject?,
    start: String,
    head: String = "",
    title: String = "",
    val ref: String = UUID.randomUUID().toString(),
) {
    val key = UUID.randomUUID().toString()
    var raw by mutableStateOf(raw)
        private set

    /** The text that belongs to [raw]. */
    var original by mutableStateOf(start)
        private set

    var text by mutableStateOf(start)

    /** Short title of a step. */
    var head by mutableStateOf(head)
    var headed by mutableStateOf(head.isNotBlank())

    /** Title of the section that starts with this line. */
    var title by mutableStateOf(title)
    var titled by mutableStateOf(title.isNotBlank())

    // Steps only: linked ingredients and notes, duration, attached images as HTML or Markdown.
    val links = mutableStateListOf<String>()
    val noteLinks = mutableStateListOf<String>()
    var seconds by mutableStateOf<Long?>(null)
    val images = mutableStateListOf<String>()

    val focus = FocusRequester()

    /** Quantity, unit and food are now fixed; the text is only there to show them. */
    fun settle(ingredient: JsonObject, line: String) {
        raw = ingredient
        original = line
        text = line
    }

    /** What the ingredient is called without its quantity, as long as nobody has retyped it. */
    fun short(): String {
        val known = raw?.takeIf { text == original }
        val name = known?.obj("food")?.name ?: known?.obj("referencedRecipe")?.name
        return if (name.isNullOrBlank()) text else name
    }

    /** Changes whenever anything worth saving has changed. */
    fun state() =
        listOf(
                key,
                text,
                head,
                title.takeIf { titled },
                links.joinToString(),
                noteLinks.joinToString(),
                seconds,
                images.joinToString(),
                System.identityHashCode(raw),
            )
            .joinToString("|")
}

class EditNote(title: String, text: String, val ref: String) {
    var title by mutableStateOf(title)
    var text by mutableStateOf(text)
    val key = UUID.randomUUID().toString()
}

/** Free key and value pair, which Mealie offers for other programs. */
class EditExtra(key: String, value: String) {
    var key by mutableStateOf(key)
    var value by mutableStateOf(value)
    val id = UUID.randomUUID().toString()
}

/** What is to happen to the photo on saving. */
sealed interface PhotoWish {
    data class New(val uri: Uri) : PhotoWish

    data class FromLink(val url: String) : PhotoWish

    data object Remove : PhotoWish
}
