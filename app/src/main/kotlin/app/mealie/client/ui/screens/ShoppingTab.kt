package app.mealie.client.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.MLabel
import app.mealie.client.data.ShoppingItem
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Confetti
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.fromStart
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun ShoppingTab() {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val vm = viewModel { ShoppingVm(app.store, app.session) }
    // Lives out here so that it survives the head scrolling out of the list.
    var text by remember { mutableStateOf("") }
    KeepInSync(vm)
    val open = vm.items.filterNot { it.checked }
    val done = vm.items.filter { it.checked }
    val drafts = open.filter { it.isDraft }
    val groups = remember(vm.items, vm.order) { grouped(open.filterNot { it.isDraft }, vm.order) }
    val list = rememberLazyListState()
    // Only a list that was just emptied fades the note in; opening an empty one shows it right
    // away.
    var hadItems by remember { mutableStateOf(false) }
    LaunchedEffect(vm.items.isEmpty()) { if (vm.items.isNotEmpty()) hadItems = true }

    Pinned(
        when {
            open.isNotEmpty() -> pluralStringResource(R.plurals.shopping_left, open.size, open.size)
            done.isNotEmpty() -> stringResource(R.string.shopping_all_done)
            else -> stringResource(R.string.shopping_title)
        },
        list,
        overlay = {
            Confetti(
                vm.party,
                listOf(c.primary, c.secondary, c.tertiary, c.tertiaryContainer, c.primaryContainer),
            )
        },
    ) { top ->
        LazyColumn(
            Modifier.fillMaxSize(),
            list,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 170.dp),
        ) {
            item("head") {
                Column(Modifier.padding(top = 4.dp), Arrangement.spacedBy(16.dp)) {
                    ProgressBar(if (vm.items.isEmpty()) 0f else done.size / vm.items.size.toFloat())
                    ListChips(vm, done)
                    if (vm.current != null)
                        AddField(text, { text = it }) {
                            if (text.isNotBlank()) {
                                vm.add(text)
                                text = ""
                            }
                        }
                }
            }
            if (vm.items.isEmpty() && !vm.loading)
                item("empty") {
                    NothingHere(
                        vm,
                        hadItems,
                        Modifier.animateItem(null, Springs.offset, Springs.fade()),
                    )
                }
            if (drafts.isNotEmpty())
                item("fresh", "g") {
                    Text(
                        stringResource(R.string.shopping_just_added),
                        softly().padding(start = 16.dp, top = 22.dp, bottom = 8.dp),
                        c.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            rows(drafts, vm)
            groups.forEach { (label, items) ->
                item("g-${label?.id}", "g") { LabelHeading(label, vm, softly()) }
                rows(items, vm)
            }
            if (done.isNotEmpty()) {
                item("done", "g") {
                    DoneHeading(done.size, softly()) { vm.remove(done) }
                }
                rows(done, vm)
            }
            if (vm.items.isNotEmpty())
                item("tip") {
                    Hint(
                        stringResource(R.string.shopping_tip),
                        softly().fillMaxWidth().padding(top = 18.dp, start = 12.dp),
                    )
                }
        }
    }
}

/** While the list is on screen it follows what the rest of the household does. */
@Composable
private fun KeepInSync(vm: ShoppingVm) {
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(Unit) {
        val job = scope.launch {
            while (isActive) {
                vm.load()
                delay(8000)
            }
        }
        onPauseOrDispose { job.cancel() }
    }
}

/** By label, in the order set for this list; items without one come last. */
private fun grouped(items: List<ShoppingItem>, order: Map<String, Int>) =
    items
        .groupBy { item -> item.label?.takeIf { it.name.isNotBlank() } }
        .toList()
        .sortedWith(
            compareBy(
                { (label, _) ->
                    if (label == null) Int.MAX_VALUE else order[label.id] ?: 10_000
                },
                { (label, _) -> label?.name.orEmpty() },
            )
        )

/** Fades in and out and glides to its new place when the list changes. */
private fun LazyItemScope.softly() =
    Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade())

private fun LazyListScope.rows(items: List<ShoppingItem>, vm: ShoppingVm) =
    itemsIndexed(items, { _, item -> vm.key(item) }, { _, _ -> "i" }) { n, item ->
        ShoppingRow(item, vm, n == 0, n == items.lastIndex, softly())
    }

/** All lists plus "new". Tapping the current one opens its menu. */
@Composable
private fun ListChips(vm: ShoppingVm, done: List<ShoppingItem>) {
    val tray = LocalTray.current
    LazyRow(
        Modifier.bleed(16),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        items(vm.lists, key = { it.id }) { list ->
            val anchor = remember { Anchor() }
            Chip(
                list.name ?: stringResource(R.string.shopping_unnamed),
                list.id == vm.current,
                Modifier.anchor(anchor),
            ) {
                if (list.id != vm.current) vm.select(list.id)
                else tray.open(anchor.rect) { ListTray(list, vm, done) }
            }
        }
        // No key of its own on purpose: otherwise the row holds on to this button when the lists
        // before it arrive, and ends up scrolled.
        item {
            val anchor = remember { Anchor() }
            Chip(
                stringResource(R.string.shopping_new_list),
                false,
                Modifier.anchor(anchor),
                Ic.Plus,
            ) {
                tray.open(anchor.rect) { NewListTray(vm) }
            }
        }
    }
}

@Composable
private fun AddField(text: String, onText: (String) -> Unit, onAdd: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Field(
        text,
        onText,
        stringResource(R.string.shopping_hint),
        icon = Ic.CirclePlus,
        container = c.surfaceContainerLowest,
        keyboard = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        actions = KeyboardActions(onDone = { onAdd() }),
        trailing = {
            AnimatedContent(
                text.isNotBlank(),
                label = "send",
                transitionSpec = {
                    (fadeIn() + scaleIn(Springs.bouncy(), 0.3f)) togetherWith
                        (fadeOut() + scaleOut())
                },
            ) { canSend ->
                if (canSend)
                    Icon(
                        Ic.Send,
                        stringResource(R.string.shopping_add),
                        pressIcon(onAdd),
                        c.primary,
                    )
            }
        },
    )
}

@Composable
private fun NothingHere(vm: ShoppingVm, justEmptied: Boolean, modifier: Modifier) {
    val error = vm.error
    when {
        error != null ->
            Empty(
                Ic.CloudOff,
                stringResource(R.string.state_offline),
                error.readable().text(),
                modifier,
            )
        vm.current == null ->
            Empty(
                Ic.ShoppingBasket,
                stringResource(R.string.shopping_no_list),
                stringResource(R.string.shopping_no_list_text),
                modifier,
            )
        else ->
            Empty(
                Ic.ShoppingBasket,
                stringResource(R.string.shopping_empty),
                stringResource(R.string.shopping_empty_text),
                modifier,
                wait = if (justEmptied) 160 else 0,
            )
    }
}

@Composable
private fun LabelHeading(label: MLabel?, vm: ShoppingVm, modifier: Modifier) {
    val tray = LocalTray.current
    val anchor = remember { Anchor() }
    Row(
        modifier
            .padding(start = 4.dp, top = 14.dp)
            .anchor(anchor)
            .pressable(corner = 14.dp, label = stringResource(R.string.shopping_edit_label)) {
                tray.open(anchor.rect) {
                    if (label != null) LabelTray(label, vm) else LabelsTray(vm)
                }
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(label.tint()))
        Text(
            label?.name ?: stringResource(R.string.shopping_other),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DoneHeading(count: Int, modifier: Modifier, onTidy: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, top = 22.dp, bottom = 8.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        MorphText(
            stringResource(R.string.shopping_in_cart, count),
            Modifier.weight(1f, false),
            style = MaterialTheme.typography.bodyMedium,
            color = c.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.shopping_tidy),
            pressIcon(onTidy).padding(6.dp),
            c.primary,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun ProgressBar(value: Float) {
    val c = MaterialTheme.colorScheme
    val progress by animateFloatAsState(value, Springs.calm(), label = "p")
    Box(
        Modifier.fillMaxWidth().height(7.dp).drawBehind {
            val radius = CornerRadius(size.height / 2)
            drawRoundRect(c.surfaceContainerHigh, cornerRadius = radius)
            if (progress > 0.004f) {
                val width = (size.width * progress.coerceIn(0f, 1f)).coerceAtLeast(size.height)
                drawRoundRect(
                    c.secondary,
                    Offset(fromStart(0f, width), 0f),
                    Size(width, size.height),
                    radius,
                )
            }
        }
    )
}
