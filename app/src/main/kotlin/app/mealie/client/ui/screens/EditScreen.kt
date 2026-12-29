package app.mealie.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.PickedFile
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.readable
import app.mealie.client.data.rememberPhotoPicker
import app.mealie.client.data.rememberPickFile
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.EdgeBlur
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.statusBarHeight
import app.mealie.client.ui.components.text
import app.mealie.client.ui.components.travelled
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.route
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalDark
import app.mealie.client.ui.theme.LocalGlass
import app.mealie.client.ui.theme.StatusBar
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun EditScreen(route: Route.Edit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val haptics = LocalHapticFeedback.current
    val background = MaterialTheme.colorScheme.background
    val vm = viewModel(key = "edit-${route.slug}") { EditVm(app.store, route.slug) }
    val list = rememberLazyListState()
    fun leave() {
        if (vm.dirty) tray.open { Discard { nav.back() } } else nav.back()
    }
    BackHandler(vm.dirty && !tray.isOpen) { leave() }

    val reorder =
        rememberReorderableLazyListState(list) { from, to ->
            fun move(lines: MutableList<EditLine>): Boolean {
                val source = lines.indexOfFirst { it.key == from.key }
                val target = lines.indexOfFirst { it.key == to.key }
                if (source < 0 || target < 0) return false
                lines.add(target, lines.removeAt(source))
                return true
            }
            if (move(vm.ingredients) || move(vm.steps))
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }

    val glass = rememberHazeState()
    Box(Modifier.fillMaxSize().background(background)) {
        Box(Modifier.fillMaxSize().hazeSource(glass).background(background)) {
            EditList(vm, list, reorder)
        }
        val slack = with(LocalDensity.current) { 14.dp.toPx() }
        val over by remember(list, slack) { derivedStateOf { list.travelled() > slack } }
        val night = animateFloatAsState(if (over) 1f else 0f, Springs.calm(), label = "night")
        StatusBar(LocalDark.current || over)
        EdgeBlur(glass, Modifier.graphicsLayer { alpha = night.value })
        CompositionLocalProvider(LocalGlass provides glass) { EditTopBar(vm, ::leave) }
    }
}

/** The form itself, or an error while there is nothing to edit. */
@Composable
private fun EditList(vm: EditVm, list: LazyListState, reorder: ReorderableLazyListState) {
    val ctx = LocalContext.current
    // Launchers and folds live out here: list items lose them when scrolled away.
    val pickPhoto = rememberPhotoPicker { vm.photo = PhotoWish.New(it) }
    val pickFile = rememberPickFile { vm.attach(it) }
    // The step that is waiting for its image
    var target by remember { mutableStateOf<EditLine?>(null) }
    val pickStepPhoto = rememberPhotoPicker { uri ->
        target?.let { vm.attachImage(it, PickedFile(ctx.applicationContext, uri)) }
    }
    val nutritionOpen = rememberSaveable { mutableStateOf(false) }
    val settingsOpen = rememberSaveable { mutableStateOf(false) }

    val recipe = vm.recipe
    if (recipe == null) {
        vm.error?.let {
            Empty(
                Ic.CloudOff,
                stringResource(R.string.edit_not_loaded),
                it.readable().text(),
                Modifier.statusBarsPadding().padding(top = 60.dp),
                stringResource(R.string.action_retry),
            ) {
                vm.load()
            }
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize().imePadding(),
        list,
        PaddingValues(start = 16.dp, end = 16.dp, top = statusBarHeight + 70.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("photo") { EditPhoto(vm, recipe, pickPhoto) }
        item("name") {
            Field(
                vm.name,
                { vm.name = it },
                stringResource(R.string.edit_name),
                style = MaterialTheme.typography.headlineSmall,
                container = MaterialTheme.colorScheme.surfaceContainerLowest,
                singleLine = false,
                maxLines = 3,
            )
        }
        item("desc") {
            Field(
                vm.description,
                { vm.description = it },
                stringResource(R.string.word_description),
                container = MaterialTheme.colorScheme.surfaceContainerLowest,
                singleLine = false,
            )
        }
        item("nums") { EditNumbers(vm) }
        item("org") { EditOrganizers(vm) }
        ingredientItems(vm, reorder)
        stepItems(vm, reorder) { step, camera ->
            target = step
            if (camera) pickStepPhoto.camera() else pickStepPhoto.gallery()
        }
        noteItems(vm)
        assetItems(vm, recipe) { pickFile(arrayOf("*/*")) }
        item("more") { EditDetails(vm, recipe, nutritionOpen, settingsOpen) }
    }
}

private fun LazyListScope.ingredientItems(vm: EditVm, reorder: ReorderableLazyListState) {
    titleItem("ti", R.string.edit_ingredients)
    itemsIndexed(vm.ingredients, { _, line -> line.key }, { _, _ -> "l" }) { _, line ->
        ReorderableItem(reorder, line.key) { dragging ->
            Column {
                SectionField(line)
                LineRow(dragging, dragHandle(), { IngredientTray(vm, line) }) {
                    FocusWhenFresh(vm, line)
                    Field(
                        line.text,
                        { vm.typed(line, it) },
                        stringResource(R.string.edit_ingredient_hint),
                        Modifier.focusRequester(line.focus),
                        keyboard =
                            KeyboardOptions(
                                KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Next,
                            ),
                        actions = KeyboardActions(onNext = { vm.addLine(vm.ingredients, line) }),
                        container = MaterialTheme.colorScheme.surfaceContainerLowest,
                        singleLine = false,
                    )
                }
            }
        }
    }
    item("ai") {
        AddRow(stringResource(R.string.edit_add_ingredient)) { vm.addLine(vm.ingredients) }
    }
}

private fun LazyListScope.stepItems(
    vm: EditVm,
    reorder: ReorderableLazyListState,
    onImage: (step: EditLine, camera: Boolean) -> Unit,
) {
    titleItem("ts", R.string.edit_steps)
    itemsIndexed(vm.steps, { _, line -> line.key }, { _, _ -> "s" }) { i, line ->
        ReorderableItem(reorder, line.key) { dragging ->
            Column {
                SectionField(line)
                LineRow(
                    dragging,
                    dragHandle(),
                    { StepTray(vm, line) { camera -> onImage(line, camera) } },
                ) {
                    StepFields(vm, line, i)
                }
            }
        }
    }
    item("as") { AddRow(stringResource(R.string.edit_add_step)) { vm.addLine(vm.steps) } }
}

@Composable
private fun StepFields(vm: EditVm, step: EditLine, index: Int) {
    val container = MaterialTheme.colorScheme.surfaceContainerLowest
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (step.headed)
            Field(
                step.head,
                { step.head = it },
                stringResource(R.string.edit_step_title),
                container = container,
                style = MaterialTheme.typography.titleMedium,
            )
        FocusWhenFresh(vm, step)
        Field(
            step.text,
            { vm.typedStep(step, it) },
            stringResource(R.string.edit_step, index + 1),
            Modifier.focusRequester(step.focus),
            keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
            container = container,
            singleLine = false,
            minLines = 2,
            maxLines = 14,
        )
        StepExtras(vm, step)
    }
}

/** Moves the cursor into a line that has just been added. */
@Composable
private fun FocusWhenFresh(vm: EditVm, line: EditLine) =
    LaunchedEffect(vm.fresh) {
        if (vm.fresh == line.key) {
            // The field has to be laid out before it can take the focus.
            withFrameNanos {}
            runCatching { line.focus.requestFocus() }
            vm.fresh = null
        }
    }

@Composable
private fun ReorderableCollectionItemScope.dragHandle(): Modifier {
    val haptics = LocalHapticFeedback.current
    return Modifier.draggableHandle(
        onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    )
}

/** An ingredient or a step: grip on the left, [content], and the button for [menu]. */
@Composable
private fun LineRow(
    dragging: Boolean,
    handle: Modifier,
    menu: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val lift by animateFloatAsState(if (dragging) 1f else 0f, Springs.bouncy(), label = "lift")
    Row(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                val zoom = 1f + 0.03f * lift
                scaleX = zoom
                scaleY = zoom
            }
            .shadow((14 * lift.coerceIn(0f, 1f)).dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(c.surfaceContainerLowest),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(handle.padding(start = 6.dp).size(36.dp, 48.dp), Alignment.Center) {
            Icon(
                Ic.GripVertical,
                stringResource(R.string.edit_move),
                Modifier.size(20.dp),
                c.outline,
            )
        }
        Box(Modifier.weight(1f)) { content() }
        val anchor = remember { Anchor() }
        Box(
            Modifier.anchor(anchor)
                .then(pressIcon { tray.open(anchor.rect) { menu() } })
                .size(44.dp, 48.dp),
            Alignment.Center,
        ) {
            Icon(
                Ic.Ellipsis,
                stringResource(R.string.edit_line_more),
                Modifier.size(20.dp),
                c.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EditTopBar(vm: EditVm, onClose: () -> Unit) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        RoundButton(Ic.X, stringResource(R.string.edit_close), onClick = onClose)
        PillButton(
            stringResource(R.string.action_save),
            height = 44.dp,
            enabled = vm.name.isNotBlank() && vm.dirty && !vm.attaching,
            loading = vm.saving,
        ) {
            vm.save({ withContext(Dispatchers.IO) { photoUpload(ctx, it) } }) { saved ->
                nav.back()
                // Below lies the recipe the editor was opened from, possibly under its old slug,
                // or the page a new recipe was created on.
                val top = nav.top
                if (top !is Route.Dish) nav.go(saved.route("new"))
                else if (top.slug != saved.slug) nav.replace(saved.route("new"))
            }
        }
    }
}

@Composable
private fun Discard(onDiscard: () -> Unit) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.discard_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        PillButton(
            stringResource(R.string.discard_action),
            Modifier.fillMaxWidth(),
            container = c.error,
            content = c.onError,
        ) {
            tray.close()
            onDiscard()
        }
        PillButton(
            stringResource(R.string.edit_keep_editing),
            Modifier.fillMaxWidth(),
            container = c.surfaceContainerHigh,
            content = c.onSurface,
        ) {
            tray.close()
        }
    }
}
