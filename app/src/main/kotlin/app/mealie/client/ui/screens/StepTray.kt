package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Durations
import app.mealie.client.data.Quantities
import app.mealie.client.data.number
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.components.text
import app.mealie.client.ui.theme.Ic

private enum class StepPage {
    Main,
    Links,
    Notes,
    Time,
    Image,
}

/** Everything that can be done with a step of the editor, apart from its text. */
@Composable
internal fun StepTray(vm: EditVm, step: EditLine, onImage: (camera: Boolean) -> Unit) {
    val tray = LocalTray.current
    var page by remember { mutableStateOf(StepPage.Main) }
    val ingredients = vm.ingredients.filter { it.text.isNotBlank() }
    val notes = vm.notes.filter { it.title.isNotBlank() || it.text.isNotBlank() }
    fun toMain() {
        page = StepPage.Main
    }
    fun addImage(camera: Boolean) {
        tray.close()
        onImage(camera)
    }
    TrayPages(page, { if (it == StepPage.Main) 0 else 1 }) { current ->
        Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState())) {
            when (current) {
                StepPage.Main -> StepMain(vm, step, ingredients, notes) { page = it }
                StepPage.Links -> {
                    BackTitle(stringResource(R.string.step_ingredients), ::toMain)
                    if (step.text.isNotBlank())
                        MenuRow(
                            Ic.WandSparkles,
                            stringResource(R.string.step_from_text),
                            MaterialTheme.colorScheme.primary,
                        ) {
                            vm.autoLink(step)
                        }
                    ingredients.forEach {
                        key(it.key) { LinkTick(it.text, it.ref, step.links) }
                    }
                }
                StepPage.Notes -> {
                    BackTitle(stringResource(R.string.step_notes), ::toMain)
                    notes.forEach {
                        key(it.key) {
                            LinkTick(it.title.ifBlank { it.text.take(60) }, it.ref, step.noteLinks)
                        }
                    }
                }
                StepPage.Time -> StepDuration(step, ::toMain)
                StepPage.Image -> {
                    BackTitle(stringResource(R.string.step_add_image), ::toMain)
                    MenuRow(Ic.Image, stringResource(R.string.edit_photo_gallery)) {
                        addImage(false)
                    }
                    MenuRow(Ic.Camera, stringResource(R.string.edit_photo_camera)) {
                        addImage(true)
                    }
                }
            }
        }
    }
}

/** Puts [ref] among the links of the step or takes it out. */
@Composable
private fun LinkTick(text: String, ref: String, links: MutableList<String>) =
    TickRow(text, ref in links) { if (!links.remove(ref)) links += ref }

/** A count to show next to a row, or nothing for zero. */
private fun shownCount(count: Int): String? =
    if (count == 0) null else Quantities.number(count.toDouble(), 0)

@Composable
private fun StepMain(
    vm: EditVm,
    step: EditLine,
    ingredients: List<EditLine>,
    notes: List<EditNote>,
    onPage: (StepPage) -> Unit,
) {
    val tray = LocalTray.current
    val index = vm.steps.indexOf(step)
    TrayTitle(stringResource(R.string.step_title, index + 1))
    if (ingredients.isNotEmpty())
        MenuRow(
            Ic.Link,
            stringResource(R.string.step_link_ingredients),
            value = shownCount(ingredients.count { it.ref in step.links }),
            chevron = true,
        ) {
            onPage(StepPage.Links)
        }
    if (notes.isNotEmpty())
        MenuRow(
            Ic.StickyNote,
            stringResource(R.string.step_link_notes),
            value = shownCount(notes.count { it.ref in step.noteLinks }),
            chevron = true,
        ) {
            onPage(StepPage.Notes)
        }
    MenuRow(
        Ic.Timer,
        stringResource(R.string.step_duration),
        value = step.seconds?.let { Durations.compact(it).text() },
        chevron = true,
    ) {
        onPage(StepPage.Time)
    }
    MenuRow(Ic.Image, stringResource(R.string.step_add_image), chevron = true) {
        onPage(StepPage.Image)
    }
    MenuRow(
        Ic.Type,
        if (step.headed) stringResource(R.string.step_title_remove)
        else stringResource(R.string.step_title_add),
    ) {
        if (step.headed) step.head = ""
        step.headed = !step.headed
        tray.close()
    }
    if (!step.titled)
        MenuRow(Ic.Layers, stringResource(R.string.section_before)) {
            step.titled = true
            tray.close()
        }
    MenuRow(Ic.ListPlus, stringResource(R.string.step_below)) {
        tray.close()
        vm.addLine(vm.steps, step)
    }
    if (index > 0) {
        MenuRow(Ic.Merge, stringResource(R.string.step_merge, index)) {
            vm.mergeUp(step)
            tray.close()
        }
        MenuRow(Ic.ArrowUp, stringResource(R.string.step_to_top)) {
            vm.steps.remove(step)
            vm.steps.add(0, step)
            tray.close()
        }
    }
    if (index < vm.steps.lastIndex)
        MenuRow(Ic.ArrowDown, stringResource(R.string.step_to_bottom)) {
            vm.steps.remove(step)
            vm.steps.add(step)
            tray.close()
        }
    MenuRow(
        Ic.Trash,
        stringResource(R.string.step_remove),
        MaterialTheme.colorScheme.error,
    ) {
        vm.steps.remove(step)
        tray.drop()
    }
}

/** How long the step takes; cook mode offers a timer for it. */
@Composable
private fun StepDuration(step: EditLine, back: () -> Unit) {
    val tray = LocalTray.current
    val first = step.seconds?.let { Durations.compact(it).text() }.orEmpty()
    var text by remember { mutableStateOf(first) }
    val seconds = Durations.parse(text)
    val valid = text.isBlank() || seconds != null
    fun apply() {
        if (!valid) return
        step.seconds = if (text.isBlank()) null else seconds
        tray.close()
    }
    BackTitle(stringResource(R.string.step_duration), back)
    Field(
        text,
        { text = it },
        stringResource(R.string.step_duration_example),
        icon = Ic.Timer,
        keyboard = KeyboardOptions(imeAction = ImeAction.Done),
        actions = KeyboardActions(onDone = { apply() }),
    )
    Hint(
        stringResource(R.string.step_duration_hint),
        Modifier.padding(top = 8.dp, bottom = 14.dp),
    )
    PillButton(stringResource(R.string.action_apply), Modifier.fillMaxWidth(), enabled = valid) {
        apply()
    }
}
