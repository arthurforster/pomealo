package app.mealie.client.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mealie.client.ui.components.CheckMark
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.DuoIcon
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.divider

/** The standard row of a menu, a tray or a group of settings. */
@Composable
fun MenuRow(
    icon: ImageVector?,
    text: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    sub: String? = null,
    modifier: Modifier = Modifier,
    duo: Color? = null,
    value: String? = null,
    chevron: Boolean = false,
    divider: Boolean = false,
    trailing: @Composable () -> Unit = {},
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .divider(divider, if (icon == null) 0.dp else 38.dp, 0.dp)
            .pressable(scale = 0.985f, corner = 14.dp, onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(vertical = 10.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        if (icon != null) {
            if (duo != null) DuoIcon(icon, duo, Modifier.size(23.dp))
            else Icon(icon, null, Modifier.size(22.dp), tint)
        }
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.titleMedium, color = tint)
            if (sub != null)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        if (value != null)
            Text(
                value,
                Modifier.widthIn(max = 130.dp),
                c.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        trailing()
        if (chevron)
            Icon(Ic.ChevronRight, null, Modifier.padding(start = 0.dp).size(17.dp), c.outline)
    }
}

/** A row that unfolds what comes below it. */
@Composable
internal fun FoldRow(
    text: String,
    sub: String?,
    open: Boolean,
    divider: Boolean,
    onClick: () -> Unit,
) {
    val turn by animateFloatAsState(if (open) 180f else 0f, Springs.smooth(), label = "turn")
    MenuRow(
        null,
        text,
        sub = sub,
        divider = divider || open,
        trailing = {
            Icon(
                Ic.ChevronDown,
                null,
                Modifier.size(19.dp).graphicsLayer { rotationZ = turn },
                MaterialTheme.colorScheme.outline,
            )
        },
        onClick = onClick,
    )
}

/** A row to tick in a selection. */
@Composable
fun TickRow(
    text: String,
    on: Boolean,
    sub: String? = null,
    divider: Boolean = false,
    onClick: () -> Unit,
) =
    MenuRow(
        null,
        text,
        sub = sub,
        divider = divider,
        trailing = {
            CheckMark(
                on,
                color = MaterialTheme.colorScheme.primary,
                tick = MaterialTheme.colorScheme.onPrimary,
                size = 23.dp,
            )
        },
        onClick = onClick,
    )
