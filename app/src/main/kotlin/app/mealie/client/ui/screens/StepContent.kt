package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mealie.client.data.Durations
import app.mealie.client.data.Ingredient
import app.mealie.client.data.Recipe
import app.mealie.client.data.Step
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.components.text
import coil3.compose.AsyncImage

/** An image inside a step, as HTML or Markdown. */
internal val OneImage = Regex("""<img[^>]*>|!\[[^\]]*]\([^)]+\)""", RegexOption.IGNORE_CASE)

private val HtmlSource = Regex("""src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
private val MarkdownSource = Regex("""!\[[^\]]*]\(\s*([^)\s]+)""")

private val MarkdownMarks = Regex("""\*\*|__|^#+\s*""", RegexOption.MULTILINE)
private val MarkdownLink = Regex("""\[([^]]+)]\([^)]+\)""")

/** Address of an image matched by [OneImage]. */
internal fun imageUrl(base: String?, markup: String): String? {
    val match = HtmlSource.find(markup) ?: MarkdownSource.find(markup) ?: return null
    val url = match.groupValues[1]
    return if (url.startsWith("/")) base.orEmpty() + url else url
}

/** The ingredients linked to [step]. */
internal fun Recipe.ingredientsOf(step: Step): List<Ingredient> =
    step.ingredientReferences.mapNotNull { ref ->
        recipeIngredient.firstOrNull { it.referenceId == ref.referenceId }
    }

/** Text of a step. Durations in it are highlighted and start a timer when tapped. */
@Composable
fun StepText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    onTime: (Long, String) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val clean =
        remember(text) {
            text.replace(OneImage, "").replace(MarkdownMarks, "").replace(MarkdownLink, "$1").trim()
        }
    val times = remember(clean) { Durations.findIn(clean) }
    val linked =
        remember(clean, times, c.primary) {
            val linkStyles =
                TextLinkStyles(SpanStyle(color = c.primary, fontWeight = FontWeight.W600))
            buildAnnotatedString {
                var done = 0
                times.forEach { (range, seconds) ->
                    append(clean.substring(done, range.first))
                    pushLink(
                        LinkAnnotation.Clickable("t${range.first}", linkStyles) {
                            onTime(seconds, clean.substring(range))
                        }
                    )
                    append(clean.substring(range))
                    pop()
                    done = range.last + 1
                }
                append(clean.substring(done))
            }
        }
    if (clean.isNotEmpty()) Text(linked, modifier, style = style)
}

/** Images attached to a step. */
@Composable
fun StepImages(text: String) {
    val app = LocalApp.current
    val urls =
        remember(text) {
            OneImage.findAll(text).mapNotNull { imageUrl(app.session.baseUrl, it.value) }.toList()
        }
    urls.forEach {
        AsyncImage(
            it,
            null,
            Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.FillWidth,
        )
    }
}
