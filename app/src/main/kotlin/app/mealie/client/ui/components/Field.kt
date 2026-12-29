package app.mealie.client.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.theme.LocalOnCard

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
                // Focus: a delicate seam of light instead of a line.
                if (glow > 0.01f) {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawOutline(
                        outline,
                        c.primary,
                        alpha = 0.10f * glow.coerceIn(0f, 1f),
                        style = Stroke(7.dp.toPx()),
                    )
                    drawOutline(
                        outline,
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
