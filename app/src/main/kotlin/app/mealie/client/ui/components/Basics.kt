package app.mealie.client.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mealie.client.data.Txt
import app.mealie.client.data.resolve
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.LocalOnCard
import app.mealie.client.ui.theme.floating
import kotlinx.coroutines.delay

/** The text in the app's language. */
@Composable fun Txt.text(): String = resolve(LocalResources.current)

/** Remembers where an element is, without causing a recomposition when it moves. */
class Anchor {
    var rect: Rect = Rect.Zero
}

fun Modifier.anchor(a: Anchor) = onGloballyPositioned { a.rect = it.boundsInRoot() }

@Composable
fun Chip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    idle: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val card = LocalOnCard.current
    val rest =
        when {
            idle != Color.Unspecified -> idle
            card -> c.surfaceContainer
            else -> c.surfaceContainerHigh
        }
    val t by animateFloatAsState(if (selected) 1f else 0f, Springs.bouncy(), label = "sel")
    val bg by
        animateColorAsState(
            when {
                !selected -> rest
                card -> c.primaryContainer
                LocalDark.current -> c.onSurface.copy(alpha = 0.26f)
                else -> c.surfaceContainerLowest
            },
            Springs.fade(),
            label = "bg",
        )
    val fg by
        animateColorAsState(
            if (selected && card) c.onPrimaryContainer else c.onSurface,
            Springs.fade(),
            label = "fg",
        )
    Row(
        modifier
            .pressable(scale = 0.92f, haptic = HapticFeedbackType.SegmentTick, onClick = onClick)
            // The selected chip lifts off the background as a white pill.
            .then(
                if (card || t < 0.02f) Modifier
                else Modifier.floating(CircleShape, t.coerceIn(0f, 1f))
            )
            .background(bg, CircleShape)
            .defaultMinSize(minHeight = 37.dp)
            .padding(horizontal = 16.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        if (icon != null)
            Icon(
                icon,
                null,
                Modifier.size(17.dp).graphicsLayer {
                    val s = 1f + 0.12f * t
                    scaleX = s
                    scaleY = s
                },
                fg,
            )
        Text(
            text,
            Modifier.shrink(),
            style = MaterialTheme.typography.titleSmall,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Check mark that draws itself like a stroke of a pen. */
@Composable
fun CheckMark(
    checked: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 23.dp,
    color: Color = MaterialTheme.colorScheme.secondary,
    tick: Color = MaterialTheme.colorScheme.onSecondary,
) {
    val fill by animateFloatAsState(if (checked) 1f else 0f, Springs.bouncy(), label = "fill")
    val draw by animateFloatAsState(if (checked) 1f else 0f, Springs.smooth(), label = "draw")
    val ring = MaterialTheme.colorScheme.outline
    val path = remember { Path() }
    val part = remember { Path() }
    val measure = remember { PathMeasure() }
    Spacer(
        modifier.size(size).drawBehind {
            val s = this.size.minDimension
            val r = CornerRadius(s * 0.5f)
            drawRoundRect(
                ring,
                Offset(s * .05f, s * .05f),
                Size(s * .9f, s * .9f),
                r,
                Stroke(s * 0.075f),
                alpha = (1f - fill).coerceIn(0f, 1f),
            )
            if (fill > 0.01f) {
                val f = fill * s
                drawRoundRect(
                    color,
                    Offset((s - f) / 2, (s - f) / 2),
                    Size(f, f),
                    CornerRadius(f * 0.5f),
                )
            }
            if (draw > 0.02f) {
                path.rewind()
                path.moveTo(s * .28f, s * .52f)
                path.lineTo(s * .44f, s * .68f)
                path.lineTo(s * .74f, s * .34f)
                measure.setPath(path, false)
                part.rewind()
                measure.getSegment(0f, measure.length * draw.coerceIn(0f, 1f), part, true)
                drawPath(
                    part,
                    tick,
                    style = Stroke(s * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    )
}

@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Row(modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
        if (action != null)
            Text(
                action,
                Modifier.pressable(onClick = onAction).padding(vertical = 8.dp),
                MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
            )
    }
}

/** Says that there is nothing here. [wait] in milliseconds keeps it from flashing up. */
@Composable
fun Empty(
    icon: ImageVector,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    wait: Long = 0,
    onAction: () -> Unit = {},
) {
    val shown = remember { Animatable(if (wait > 0) 0f else 1f) }
    LaunchedEffect(Unit) {
        delay(wait)
        shown.animateTo(1f, Springs.fade())
    }
    Column(
        modifier.fillMaxWidth().graphicsLayer { alpha = shown.value }.padding(32.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(84.dp)
                .background(
                    if (LocalOnCard.current) MaterialTheme.colorScheme.surfaceContainer
                    else MaterialTheme.colorScheme.surfaceContainerLowest,
                    CircleShape,
                ),
            Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(34.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier)
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null) PillButton(action, Modifier.padding(top = 10.dp), onClick = onAction)
    }
}

/** Small grey heading above a card, as in the system settings. */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier) =
    Text(
        text,
        modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
        MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
