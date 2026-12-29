package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.pressable

/** Small tappable icons and words without a surface of their own. */
@Composable
fun pressIcon(onClick: () -> Unit): Modifier = Modifier.pressable(scale = 0.85f, onClick = onClick)

/** Heading of a tray, optionally with something at the end of the line. */
@Composable
fun TrayTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(bottom = 14.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        // Short titles animate when they change; long ones, such as recipe names, had better wrap.
        if (text.length <= 26)
            MorphText(
                text,
                Modifier.weight(1f, false),
                style = MaterialTheme.typography.headlineMedium,
            )
        else Text(text, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
        trailing()
    }
}

/** Small heading above a group of chips or fields. */
@Composable
fun Label(text: String) =
    Text(
        text,
        Modifier.padding(top = 8.dp),
        MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall,
    )

/** Lets a row run to the edges of the screen although its parent has a margin of [dp]. */
fun Modifier.bleed(dp: Int) = layout { measurable, constraints ->
    val extra = dp.dp.roundToPx()
    val width = constraints.maxWidth + 2 * extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}

/** A calm rhythm instead of chance: tall and compact cards take turns. */
fun ratio(i: Int) =
    when (i % 6) {
        0 -> 0.80f
        1 -> 1.0f
        2 -> 0.92f
        3 -> 0.76f
        4 -> 1.05f
        else -> 0.86f
    }

/** The photo of the large card is slightly enlarged so that it can shift while paging. */
const val BANNER_ZOOM = 1.18f

/** How far [page] is from the middle, in pages. */
fun PagerState.offset(page: Int) = (currentPage - page) + currentPageOffsetFraction
