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

private val Line = 46.dp

/** Der Rest eines Wischs bleibt im Rad, sonst zöge er das Fenster mit. */
private object Keep : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
        available

    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = available
}

/** Zahlenrad: rastet ein, der mittlere Wert gilt. */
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
                val l = state.layoutInfo
                val mid = (l.viewportStartOffset + l.viewportEndOffset) / 2
                l.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - mid) }?.index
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
                        val l = state.layoutInfo
                        val mid = (l.viewportStartOffset + l.viewportEndOffset) / 2f
                        val far =
                            l.visibleItemsInfo
                                .firstOrNull { it.index == i }
                                ?.let { abs(it.offset + it.size / 2f - mid) / it.size } ?: 2f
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

/** Uhrzeit als „18:30“. Mit [none] lässt sie sich auch weglassen. */
@Composable
fun TimePage(
    title: String,
    start: String?,
    none: String? = null,
    onBack: (() -> Unit)? = null,
    onPick: (String?) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val p = remember { start?.split(':')?.mapNotNull { it.toIntOrNull() }.orEmpty() }
    var h by remember { mutableIntStateOf((p.getOrNull(0) ?: 18).coerceIn(0, 23)) }
    var m by remember { mutableIntStateOf((p.getOrNull(1) ?: 0).coerceIn(0, 59)) }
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
                Wheel(24, h, Modifier.width(90.dp), { "%02d".format(it) }) { h = it }
                Text(
                    ":",
                    style =
                        NumberStyle.copy(
                            fontSize = MaterialTheme.typography.headlineMedium.fontSize
                        ),
                )
                Wheel(60, m, Modifier.width(90.dp), { "%02d".format(it) }) { m = it }
            }
        }
        PillButton(stringResource(R.string.action_apply), Modifier.fillMaxWidth()) {
            onPick("%02d:%02d".format(Locale.ROOT, h, m))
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
