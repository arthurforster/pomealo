package app.mealie.client.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import app.mealie.client.R
import app.mealie.client.data.MLabel
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic

@Composable
internal fun MLabel?.tint(): Color =
    remember(this?.color) { runCatching { Color(this!!.color.toColorInt()) }.getOrNull() }
        ?: MaterialTheme.colorScheme.outline

/** All labels of the shopping list. */
@Composable
internal fun LabelsTray(vm: ShoppingVm) {
    val tray = LocalTray.current
    LaunchedEffect(Unit) { vm.loadLabels() }
    fun edit(label: MLabel) = tray.open { LabelTray(label, vm) { tray.open { LabelsTray(vm) } } }
    Column(Modifier.padding(24.dp)) {
        TrayTitle(stringResource(R.string.list_labels))
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            vm.labels?.forEach { label ->
                MenuRow(
                    Ic.Tag,
                    label.name,
                    trailing = {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(label.tint()))
                    },
                    chevron = true,
                ) {
                    edit(label)
                }
            }
        }
        MenuRow(Ic.Plus, stringResource(R.string.label_new), MaterialTheme.colorScheme.primary) {
            edit(MLabel(color = LabelColors.first()))
        }
    }
}

/** Name and color of a label. They apply everywhere in Mealie. */
@Composable
internal fun LabelTray(label: MLabel, vm: ShoppingVm, back: (() -> Unit)? = null) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val new = label.id.isEmpty()
    var name by remember { mutableStateOf(label.name) }
    var color by remember { mutableStateOf(label.color) }
    LaunchedEffect(Unit) { if (vm.labels == null) vm.loadLabels() }
    val taken = vm.labels.orEmpty().any { it.id != label.id && it.name.equals(name.trim(), true) }
    val changed = name.trim() != label.name || color != label.color
    val ok = name.isNotBlank() && !taken && (new || changed)
    fun leave() {
        if (back != null) back() else tray.close()
    }
    fun save() {
        if (ok) {
            vm.saveLabel(label.copy(name = name.trim(), color = color))
            leave()
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(16.dp)) {
        Text(
            if (new) stringResource(R.string.label_new) else stringResource(R.string.item_label),
            style = MaterialTheme.typography.headlineMedium,
        )
        Field(
            name,
            { name = it },
            stringResource(R.string.label_hint),
            actions = KeyboardActions(onDone = { save() }),
            keyboard =
                KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        )
        if (taken)
            Text(
                stringResource(R.string.label_taken),
                style = MaterialTheme.typography.bodySmall,
                color = c.error,
            )
        ColorDots(label.color, color) { color = it }
        PillButton(
            if (new) stringResource(R.string.shopping_create)
            else stringResource(R.string.label_save),
            Modifier.fillMaxWidth(),
            enabled = ok,
        ) {
            save()
        }
        if (!new)
            DeleteLabelRow {
                vm.deleteLabel(label)
                leave()
            }
    }
}

/** The first tap asks, the second deletes. */
@Composable
private fun DeleteLabelRow(onDelete: () -> Unit) {
    var sure by remember { mutableStateOf(false) }
    MenuRow(
        Ic.Trash,
        if (sure) stringResource(R.string.label_delete_sure)
        else stringResource(R.string.label_delete),
        MaterialTheme.colorScheme.error,
        sub = if (sure) stringResource(R.string.label_delete_text) else null,
    ) {
        if (sure) onDelete() else sure = true
    }
}

internal val LabelColors =
    listOf(
        "#3FA35B",
        "#8DB600",
        "#E0A100",
        "#F26B21",
        "#E5484D",
        "#D6409F",
        "#8E4EC6",
        "#4B8FD9",
        "#12A594",
        "#A07553",
        "#959595",
    )

/** Color picker. [own] is the color set in Mealie; it stays on offer even if it is not ours. */
@Composable
internal fun ColorDots(own: String, color: String, onPick: (String) -> Unit) {
    val foreign = own.isNotBlank() && LabelColors.none { it.equals(own, true) }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        (if (foreign) listOf(own) + LabelColors else LabelColors).forEach { hex ->
            ColorDot(hex, hex.equals(color, true)) { onPick(hex) }
        }
    }
}

@Composable
private fun ColorDot(hex: String, selected: Boolean, onPick: () -> Unit) {
    val on by animateFloatAsState(if (selected) 1f else 0f, Springs.bouncy(), label = "color")
    val tint = MLabel(color = hex).tint()
    Box(
        Modifier.size(38.dp)
            .pressable(
                corner = 19.dp,
                haptic = HapticFeedbackType.SegmentTick,
                label = stringResource(R.string.label_color),
                onClick = onPick,
            )
            .border(2.dp, tint.copy(alpha = on.coerceIn(0f, 1f)), CircleShape)
            .graphicsLayer {
                val scale = 1f - 0.26f * on
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(tint)
    )
}
