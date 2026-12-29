package app.mealie.client.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.drawBurst
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.LocalOnCard
import app.mealie.client.ui.theme.floating
import app.mealie.client.ui.theme.glass
import app.mealie.client.ui.theme.luminous
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Hält die Position eines Elements fest, ohne Rekomposition auszulösen. */
class Anchor {
    var rect: Rect = Rect.Zero
}

fun Modifier.anchor(a: Anchor) = onGloballyPositioned { a.rect = it.boundsInRoot() }

@Composable
fun PillButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    container: Color = MaterialTheme.colorScheme.primary,
    content: Color = MaterialTheme.colorScheme.onPrimary,
    height: Dp = 52.dp,
    onClick: () -> Unit,
) {
    val lit =
        container == MaterialTheme.colorScheme.primary ||
            container == MaterialTheme.colorScheme.error
    val a by animateFloatAsState(if (enabled || loading) 1f else 0.4f, Springs.fade(), label = "a")
    Row(
        modifier
            .background(
                MaterialTheme.colorScheme.background.copy(alpha = if (a < 1f) 0.92f else 0f),
                CircleShape,
            )
            .graphicsLayer { alpha = a }
            .pressable(
                enabled && !loading,
                light = if (lit) Color.White.copy(alpha = 0.42f) else Color.Unspecified,
                corner = height / 2,
                onClick = onClick,
            )
            .then(
                if (lit) Modifier.luminous(container, CircleShape, glow = enabled)
                else Modifier.background(container, CircleShape)
            )
            .heightIn(min = height)
            .sides(24.dp, 12.dp),
        Arrangement.Center,
        Alignment.CenterVertically,
    ) {
        AnimatedContent(
            if (loading) 2 else if (icon != null) 1 else 0,
            label = "icon",
            transitionSpec = {
                (fadeIn(Springs.fade()) + scaleIn(Springs.bouncy(), 0.4f)) togetherWith
                    (fadeOut(Springs.fade()) + scaleOut(Springs.snappy(), 0.4f))
            },
        ) { s ->
            when (s) {
                2 ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spinner(Modifier.size(19.dp), content)
                        Spacer(Modifier.width(10.dp))
                    }
                1 ->
                    Row {
                        AnimatedContent(icon, label = "i") { i ->
                            if (i != null) Icon(i, null, Modifier.size(20.dp), content)
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                else -> Spacer(Modifier)
            }
        }
        MorphText(text, style = MaterialTheme.typography.labelLarge, color = content)
    }
}

@Composable
fun RoundButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    container: Color = Color.Unspecified,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 44.dp,
    onClick: () -> Unit,
) {
    // Auf dem Grund schwebt der Knopf als helles Glas, auf Karten liegt er flach auf.
    val flat = LocalOnCard.current

    Box(
        modifier
            .pressable(scale = 0.86f, onClick = onClick)
            .semantics { contentDescription = label }
            .size(size)
            .then(
                if (container != Color.Unspecified) Modifier.background(container, CircleShape)
                else if (flat)
                    Modifier.background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                else Modifier.glass(CircleShape)
            ),
        Alignment.Center,
    ) {
        AnimatedContent(
            icon,
            label = "icon",
            transitionSpec = {
                (fadeIn(Springs.fade()) + scaleIn(Springs.bouncy(), 0.3f)) togetherWith
                    (fadeOut(Springs.fade()) + scaleOut(Springs.snappy(), 0.3f))
            },
        ) {
            Icon(it, null, Modifier.size(size * 0.44f), tint)
        }
    }
}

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
        if (idle != Color.Unspecified) idle
        else if (card) c.surfaceContainer else c.surfaceContainerHigh
    val t by animateFloatAsState(if (selected) 1f else 0f, Springs.bouncy(), label = "sel")
    val bg by
        animateColorAsState(
            if (!selected) rest
            else if (card) c.primaryContainer
            else if (LocalDark.current) c.onSurface.copy(alpha = 0.26f)
            else c.surfaceContainerLowest,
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
            // Die Auswahl hebt sich als weiße Pille vom Grund ab.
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
                    rotationZ = 0f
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

/** Herz mit Funkenring. */
@Composable
fun HeartButton(
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color,
    size: Dp = 44.dp,
) {
    val burst = remember { Animatable(1f) }
    val pop = remember { Animatable(1f) }
    val haptics = LocalHapticFeedback.current
    var last by remember { mutableStateOf(on) }
    val c = MaterialTheme.colorScheme
    LaunchedEffect(on) {
        if (on == last) return@LaunchedEffect
        last = on
        if (on) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            pop.snapTo(0.35f)
            burst.snapTo(0f)
            coroutineScope {
                launch { pop.animateTo(1f, Springs.bouncy(), 6f) }
                launch { burst.animateTo(1f, tween(620, easing = LinearEasing)) }
            }
        } else {
            pop.snapTo(0.7f)
            pop.animateTo(1f, Springs.smooth())
        }
    }
    val col by animateColorAsState(if (on) c.primary else tint, Springs.fade(), label = "heart")
    val words = stringResource(if (on) R.string.favorite_remove else R.string.favorite_add)
    Box(
        modifier
            .pressable(scale = 0.84f, haptic = null, onClick = onClick)
            .semantics { contentDescription = words }
            .size(size)
            .glass(CircleShape)
            .drawBehind {
                drawBurst(
                    burst.value,
                    listOf(c.primary, c.tertiary, c.secondary),
                    this.size.width * 0.78f,
                )
            },
        Alignment.Center,
    ) {
        Icon(
            if (on) Ic.HeartFilled else Ic.Heart,
            null,
            Modifier.size(size * 0.46f).graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
            col,
        )
    }
}

/** Sterne, über die man wischen kann; jeder Stern springt einzeln an. */
@Composable
fun Stars(
    value: Double,
    onRate: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    color: Color = MaterialTheme.colorScheme.tertiary,
) {
    var preview by remember { mutableStateOf<Int?>(null) }
    val shown = preview?.toDouble() ?: value
    val haptics = LocalHapticFeedback.current
    val cb by rememberUpdatedState(onRate)
    fun at(x: Float, w: Int) =
        ((if (ahead > 0) x else w - x) / w * 5).toInt().plus(1).coerceIn(1, 5)
    val gesture =
        if (onRate == null) Modifier
        else
            Modifier.pointerInput(Unit) {
                    detectTapGestures { o ->
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        cb?.invoke(at(o.x, this.size.width))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { preview = at(it.x, this.size.width) },
                        onDragEnd = {
                            preview?.let { cb?.invoke(it) }
                            preview = null
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        },
                        onDragCancel = { preview = null },
                    ) { c, _ ->
                        val n = at(c.position.x, this.size.width)
                        if (n != preview) {
                            preview = n
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                    }
                }
    val words = stringResource(R.string.rating_stars, value.roundToInt())
    Row(modifier.then(gesture).semantics { contentDescription = words }) {
        repeat(5) { i ->
            val on = shown >= i + 0.5
            val s by animateFloatAsState(if (on) 1f else 0.82f, Springs.bouncy(), label = "star")
            val col by
                animateColorAsState(
                    if (on) color else MaterialTheme.colorScheme.outlineVariant,
                    Springs.fade(),
                    label = "col",
                )
            Icon(
                if (on) Ic.StarFilled else Ic.Star,
                null,
                Modifier.size(size).padding(2.dp).graphicsLayer {
                    scaleX = s
                    scaleY = s
                    rotationZ = (1f - s) * -120f
                },
                col,
            )
        }
    }
}

/** Häkchen, das sich wie mit dem Stift gezogen zeichnet. */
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
    val pm = remember { PathMeasure() }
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
                pm.setPath(path, false)
                part.rewind()
                pm.getSegment(0f, pm.length * draw.coerceIn(0f, 1f), part, true)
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
fun Field(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 8,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    container: Color =
        if (LocalOnCard.current) MaterialTheme.colorScheme.surfaceContainer
        else MaterialTheme.colorScheme.surfaceContainerLowest,
    shape: Shape = RoundedCornerShape(16.dp),
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
    visual: VisualTransformation = VisualTransformation.None,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    var focus by remember { mutableStateOf(false) }
    val glow by animateFloatAsState(if (focus) 1f else 0f, Springs.smooth(), label = "focus")
    val c = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .background(container, shape)
            .drawBehind {
                // Fokus: ein zarter Lichtsaum statt einer Linie
                if (glow > 0.01f) {
                    val o = shape.createOutline(size, layoutDirection, this)
                    drawOutline(
                        o,
                        c.primary,
                        alpha = 0.10f * glow.coerceIn(0f, 1f),
                        style = Stroke(7.dp.toPx()),
                    )
                    drawOutline(
                        o,
                        c.primary,
                        alpha = 0.55f * glow.coerceIn(0f, 1f),
                        style = Stroke(1.2.dp.toPx()),
                    )
                }
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
    ) {
        if (icon != null) {
            val tint by
                animateColorAsState(
                    if (focus) c.primary else c.onSurfaceVariant,
                    Springs.fade(),
                    label = "t",
                )
            Icon(icon, null, Modifier.size(20.dp), tint)
            Spacer(Modifier.width(12.dp))
        }
        BasicTextField(
            value,
            onChange,
            Modifier.weight(1f).onFocusChanged { focus = it.isFocused },
            textStyle = style.written.copy(color = LocalContentColor.current),
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            cursorBrush = SolidColor(c.primary),
            keyboardOptions = keyboard,
            keyboardActions = actions,
            visualTransformation = visual,
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty())
                        Text(
                            placeholder,
                            style = style.written,
                            color = c.onSurfaceVariant.copy(alpha = 0.75f),
                            maxLines = maxLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    inner()
                }
            },
        )
        trailing?.invoke(this)
    }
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
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(wait)
        pop.animateTo(1f, Springs.bouncy())
    }
    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = (pop.value * 1.4f).coerceIn(0f, 1f) }
            .padding(32.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                    rotationZ = (1f - pop.value) * -30f
                }
                .size(84.dp)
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
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (action != null) PillButton(action, Modifier.padding(top = 10.dp), onClick = onAction)
    }
}

/** Kleine graue Überschrift über einer Karte, wie in den Einstellungen des Systems. */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier) =
    Text(
        text,
        modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
        MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
