package app.mealie.client.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.screens.MenuRow
import app.mealie.client.ui.screens.Toggle
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.LocalOnCard
import app.mealie.client.ui.theme.divider
import app.mealie.client.ui.theme.groupShape

/** White card that holds several rows together. */
@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .background(
                if (LocalOnCard.current) c.surfaceContainer else c.surfaceContainerLowest,
                CardShape,
            )
            .padding(horizontal = 16.dp),
        content = content,
    )
}

/**
 * A row that shares a card with its neighbours. For long lists in which every row is a lazy item of
 * its own; short ones use [Group].
 */
@Composable
fun GroupLine(
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
    content: @Composable RowScope.() -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .background(c.surfaceContainerLowest, groupShape(first, last))
            .divider(!last)
            .then(
                if (onClick != null)
                    Modifier.pressable(
                        scale = 0.985f,
                        haptic = HapticFeedbackType.ContextClick,
                        onClick = onClick,
                    )
                else Modifier
            )
            .heightIn(min = 54.dp)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
        content = content,
    )
}

/** Text of a row: a title with a quiet explanation below. */
@Composable
fun RowScope.Lines(
    title: String,
    sub: String? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxSub: Int = 2,
) =
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = color)
        if (!sub.isNullOrBlank())
            Text(
                sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = maxSub,
                overflow = TextOverflow.Ellipsis,
            )
    }

/** Explanatory sentence below or above a card. */
@Composable
fun Hint(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) =
    Text(
        text,
        modifier.padding(horizontal = 4.dp),
        color,
        style = MaterialTheme.typography.bodySmall,
    )

/** Input row in a card: a small label on top, the value below. */
@Composable
fun TextRow(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    divider: Boolean = false,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 12,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
    visual: VisualTransformation = VisualTransformation.None,
    focus: FocusRequester? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().divider(divider, 0.dp, 0.dp).padding(vertical = 10.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            BasicTextField(
                value,
                onChange,
                Modifier.fillMaxWidth()
                    .then(if (focus != null) Modifier.focusRequester(focus) else Modifier),
                enabled = enabled,
                textStyle =
                    MaterialTheme.typography.bodyLarge.written.copy(
                        color = if (enabled) LocalContentColor.current else c.onSurfaceVariant
                    ),
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                cursorBrush = SolidColor(c.primary),
                keyboardOptions = keyboard,
                keyboardActions = actions,
                visualTransformation = visual,
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty() && hint.isNotEmpty())
                            Text(
                                hint,
                                style = MaterialTheme.typography.bodyLarge.written,
                                color = c.onSurfaceVariant.copy(alpha = 0.6f),
                                maxLines = maxLines,
                                overflow = TextOverflow.Ellipsis,
                            )
                        inner()
                    }
                },
            )
        }
        trailing?.invoke(this)
    }
}

@Composable
fun SwitchRow(
    text: String,
    on: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    duo: Color? = null,
    sub: String? = null,
    divider: Boolean = false,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) =
    MenuRow(
        icon,
        text,
        if (enabled) MaterialTheme.colorScheme.onSurface
        else MaterialTheme.colorScheme.onSurfaceVariant,
        sub,
        modifier,
        duo,
        divider = divider,
        trailing = { Toggle(on) },
    ) {
        if (enabled) onChange(!on)
    }

/** Row that only shows something and cannot be tapped. */
@Composable
fun InfoRow(
    text: String,
    value: String?,
    divider: Boolean = false,
    sub: String? = null,
    lead: @Composable () -> Unit = {},
) =
    Row(
        Modifier.fillMaxWidth()
            .divider(divider, 0.dp, 0.dp)
            .heightIn(min = 54.dp)
            .padding(vertical = 10.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        lead()
        Lines(text, sub, maxSub = 6)
        if (value != null)
            Text(
                value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
    }

/** Small coloured dot for a status. */
@Composable
fun Dot(color: Color, modifier: Modifier = Modifier, size: Dp = 10.dp) =
    Box(modifier.size(size).background(color, CircleShape))

/** Gently folds its content open and shut. */
@Composable
fun Fold(open: Boolean, content: @Composable () -> Unit) =
    AnimatedVisibility(
        open,
        enter = expandVertically(Springs.size) + fadeIn(Springs.fade()),
        exit = shrinkVertically(Springs.size) + fadeOut(Springs.fade()),
    ) {
        Column { content() }
    }
