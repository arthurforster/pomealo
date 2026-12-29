package app.mealie.client.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.ui.theme.NumberStyle
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.flow.drop

/** Height of one entry in the wheel. */
private val Line = 46.dp

/** The rest of a swipe stays in the wheel, otherwise it would drag the tray along. */
private object Keep : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
        available

    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = available
}

/** Number wheel: it snaps into place, and the value in the middle counts. */
@Composable
fun Wheel(
    count: Int,
    value: Int,
    modifier: Modifier = Modifier,
    label: (Int) -> String,
    onChange: (Int) -> Unit,
) {
    val state = rememberLazyListState(value)
    val haptics = LocalHapticFeedback.current
    val change by rememberUpdatedState(onChange)
    LaunchedEffect(state) {
        snapshotFlow {
                val info = state.layoutInfo
                val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2
                info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - middle) }?.index
                    ?: value
            }
            .drop(1)
            .collect {
                change(it)
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
    }
    Box(modifier.height(Line * 5).nestedScroll(Keep)) {
        LazyColumn(
            Modifier.fillMaxWidth(),
            state,
            PaddingValues(vertical = Line * 2),
            flingBehavior = rememberSnapFlingBehavior(state),
        ) {
            items(count) { i ->
                Box(
                    Modifier.fillMaxWidth().height(Line).graphicsLayer {
                        // Distance from the middle in rows: the further, the paler and smaller.
                        val info = state.layoutInfo
                        val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                        val item = info.visibleItemsInfo.firstOrNull { it.index == i }
                        val far =
                            if (item == null) 2f
                            else abs(item.offset + item.size / 2f - middle) / item.size
                        alpha = (1f - 0.34f * far).coerceIn(0.15f, 1f)
                        val s = 1f - 0.09f * far.coerceAtMost(2f)
                        scaleX = s
                        scaleY = s
                    },
                    Alignment.Center,
                ) {
                    Text(
                        label(i),
                        style =
                            NumberStyle.copy(
                                fontSize = MaterialTheme.typography.headlineMedium.fontSize
                            ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** Picks a time of day in the form "18:30". With [none] it can also be left out. */
@Composable
fun TimePage(
    title: String,
    start: String?,
    none: String? = null,
    onBack: (() -> Unit)? = null,
    onPick: (String?) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val parts = remember { start?.split(':')?.mapNotNull { it.toIntOrNull() }.orEmpty() }
    var hour by remember { mutableIntStateOf((parts.getOrNull(0) ?: 18).coerceIn(0, 23)) }
    var minute by remember { mutableIntStateOf((parts.getOrNull(1) ?: 0).coerceIn(0, 59)) }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        if (onBack != null) BackTitle(title, onBack)
        else Text(title, style = MaterialTheme.typography.headlineMedium)
        Box(Modifier.fillMaxWidth(), Alignment.Center) {
            Box(
                Modifier.width(220.dp)
                    .height(Line)
                    .background(c.surfaceContainer, RoundedCornerShape(14.dp))
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Wheel(24, hour, Modifier.width(90.dp), { "%02d".format(it) }) { hour = it }
                Text(
                    ":",
                    style =
                        NumberStyle.copy(
                            fontSize = MaterialTheme.typography.headlineMedium.fontSize
                        ),
                )
                Wheel(60, minute, Modifier.width(90.dp), { "%02d".format(it) }) { minute = it }
            }
        }
        PillButton(stringResource(R.string.action_apply), Modifier.fillMaxWidth()) {
            onPick("%02d:%02d".format(Locale.ROOT, hour, minute))
        }
        if (none != null)
            PillButton(
                none,
                Modifier.fillMaxWidth(),
                container = c.surfaceContainer,
                content = c.onSurface,
            ) {
                onPick(null)
            }
    }
}
