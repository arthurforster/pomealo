package app.mealie.client.ui.screens

import app.mealie.client.ui.components.Pinned
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.itemsIndexed
import app.mealie.client.ui.theme.divider
import app.mealie.client.ui.theme.groupShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.layout.onSizeChanged
import app.mealie.client.data.MLabel
import app.mealie.client.ui.motion.Slide
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.data.MealieJson
import app.mealie.client.data.ParsedIngredient
import app.mealie.client.data.SessionStore
import app.mealie.client.data.ShoppingChange
import app.mealie.client.data.ShoppingItem
import app.mealie.client.data.ShoppingList
import app.mealie.client.data.ShoppingListSummary
import app.mealie.client.data.Store
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.CheckMark
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.motion.Confetti
import app.mealie.client.ui.motion.MorphMode
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.NumberStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.absoluteValue

/** Kennung von Zeilen, die der Server noch nicht bestätigt hat. */
private const val DRAFT = "neu-"

class ShoppingVm(val store: Store, private val session: SessionStore) : ViewModel() {
    var lists by mutableStateOf<List<ShoppingListSummary>>(emptyList()); private set
    var current by mutableStateOf<String?>(session.lastShoppingList); private set
    var items by mutableStateOf<List<ShoppingItem>>(emptyList()); private set
    var loading by mutableStateOf(true); private set
    var error by mutableStateOf<Throwable?>(null); private set
    var party by mutableIntStateOf(0); private set
    var labels by mutableStateOf<List<MLabel>?>(null); private set
    private val write = Mutex()
    private var pending = 0
    /** Zählt eigene Änderungen, damit eine ältere Serverantwort sie nicht wieder verschwinden lässt. */
    private var edits = 0
    /** Vorläufige Kennung → Eintrag vom Server, und umgekehrt die Kennung, unter der die Zeile weiterlebt. */
    private val saved = HashMap<String, ShoppingItem>()
    private val keys = HashMap<String, String>()
    private val merged = HashSet<String>()
    /** Die Liste, deren Einträge gerade zu sehen sind. */
    private var opened: String? = null

    fun key(i: ShoppingItem) = keys[i.id] ?: i.id

    init { viewModelScope.launch { store.shoppingChanged.drop(1).collect { current = session.lastShoppingList ?: current; load() } } }

    suspend fun load() {
        val before = edits
        try {
            // Nur beim ersten Öffnen einer Liste: Eine gerade geleerte Liste ist wirklich leer und darf nicht aus dem Speicher zurückkommen.
            current?.takeIf { it != opened }?.let { id -> opened = id; store.read("list-$id", ShoppingList.serializer())?.let { if (before == edits && current == id) items = it.listItems } }
            lists = store.api.shoppingLists()
            val id = lists.firstOrNull { it.id == current }?.id ?: lists.firstOrNull()?.id
            current = id; opened = id
            if (id == null) items = emptyList() else {
                val l = store.api.shoppingList(id)
                // Eigene, noch laufende Änderungen haben Vorrang vor dem Serverstand.
                if (pending == 0 && before == edits && current == id) { items = l.listItems; store.write("list-$id", ShoppingList.serializer(), l) }
            }
            error = null
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = e }
        loading = false
    }

    fun select(id: String) { current = id; opened = null; session.lastShoppingList = id; items = emptyList(); viewModelScope.launch { load() } }

    private fun change(f: suspend () -> Unit) {
        pending++; edits++
        viewModelScope.launch {
            val r = runCatching { write.withLock { f() } }
            pending--
            r.onFailure { store.fail(it) }
            if (r.isFailure || pending == 0) load()
        }
    }

    fun toggle(i: ShoppingItem) {
        items = items.map { if (it.id == i.id) it.copy(checked = !i.checked) else it }
        if (!i.checked && items.size > 2 && items.all { it.checked }) party++
        change { store.api.setShoppingChecked(listOf(saved[i.id] ?: i), !i.checked) }
    }
    fun remove(l: List<ShoppingItem>) {
        val ids = l.mapTo(HashSet()) { it.id }; items = items.filterNot { it.id in ids }
        // Ging eine neue Zeile in einem vorhandenen Eintrag auf, bleibt dieser stehen.
        change { store.api.deleteShoppingItems(ids.filterNot { it in merged }.map { saved[it]?.id ?: it }) }
    }
    /** Steht sofort oben in der Liste. Sobald Mealie den Artikel erkannt hat, übernimmt die Zeile seine Daten und wandert in ihre Kategorie. */
    fun add(text: String) {
        val id = current ?: return
        val lines = text.split('\n', ',').map { it.trim() }.filter { it.isNotEmpty() }
        val drafts = lines.map { ShoppingItem("$DRAFT${java.util.UUID.randomUUID()}", id, if (it.any(Char::isDigit)) 0.0 else 1.0, note = it) }
        items = items + drafts
        change {
            try {
                val parsed = runCatching { store.api.parseIngredients(lines).map { MealieJson.decodeFromJsonElement(ParsedIngredient.serializer(), it).ingredient } }.getOrNull()
                lines.forEachIndexed { n, line -> settle(drafts[n], store.api.addShoppingItem(id, parsed?.getOrNull(n), line)) }
            } catch (e: Throwable) {
                items = items.filterNot { i -> drafts.any { it.id == i.id } }; throw e
            }
        }
    }

    private fun settle(draft: ShoppingItem, answer: ShoppingChange) {
        val new = answer.createdItems.firstOrNull()
        if (new != null) {
            saved[draft.id] = new; keys[new.id] = draft.id
            items = items.map { if (it.id == draft.id) new.copy(checked = it.checked) else it }
        } else {
            val changed = answer.updatedItems.associateBy { it.id }
            merged += draft.id
            answer.updatedItems.firstOrNull()?.let { saved[draft.id] = it }
            items = items.filterNot { it.id == draft.id }.map { changed[it.id]?.copy(checked = it.checked) ?: it }
        }
    }
    suspend fun loadLabels() { runCatching { store.api.labels() }.onSuccess { labels = it }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; store.fail(it) } }
    fun saveLabel(l: MLabel) {
        items = items.map { if (l.id.isNotEmpty() && it.label?.id == l.id) it.copy(label = l) else it }
        labels = labels?.let { all -> (all.filterNot { it.id == l.id } + l).sortedBy { it.name.lowercase() } }
        change { try { store.api.saveLabel(l) } finally { loadLabels() } }
    }
    fun deleteLabel(l: MLabel) {
        items = items.map { if (it.label?.id == l.id) it.copy(label = null, labelId = null) else it }
        labels = labels?.filterNot { it.id == l.id }
        change { try { store.api.deleteLabel(l.id) } finally { loadLabels() } }
    }
    fun createList(name: String) { viewModelScope.launch { runCatching { store.api.createShoppingList(name) }.onSuccess { select(it.id) }.onFailure(store::fail) } }
    fun deleteList(id: String) { viewModelScope.launch { runCatching { store.api.deleteShoppingList(id) }.onSuccess { current = null; session.lastShoppingList = null; items = emptyList(); load() }.onFailure(store::fail) } }
}

@Composable
fun ShoppingTab() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val vm = viewModel { ShoppingVm(app.store, app.session) }
    var text by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    // Solange die Liste sichtbar ist, bleibt sie mit den Mitbewohnern synchron.
    LifecycleResumeEffect(Unit) {
        val j = scope.launch { while (isActive) { vm.load(); delay(8000) } }
        onPauseOrDispose { j.cancel() }
    }
    val open = vm.items.filterNot { it.checked }
    val done = vm.items.filter { it.checked }
    val fresh = open.filter { it.id.startsWith(DRAFT) }
    val groups = remember(vm.items) { open.filterNot { it.id.startsWith(DRAFT) }.groupBy { it.label?.takeIf { l -> l.name.isNotBlank() } }.toList().sortedBy { (l, _) -> l?.name ?: "\uFFFF" } }
    val list = rememberLazyListState()
    fun add() { if (text.isNotBlank()) { vm.add(text); text = "" } }

    Pinned(
        if (open.isEmpty() && done.isNotEmpty()) "Alles im Korb" else if (open.size == 1) "Noch 1 Ding" else if (open.isEmpty()) "Einkauf" else "Noch ${open.size} Dinge", list,
        overlay = { Confetti(vm.party, listOf(c.primary, c.secondary, c.tertiary, c.tertiaryContainer, c.primaryContainer)) },
    ) { top ->
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 170.dp)) {
            item("head") {
                Column(Modifier.padding(top = 4.dp), Arrangement.spacedBy(16.dp)) {
                    ProgressBar(if (vm.items.isEmpty()) 0f else done.size / vm.items.size.toFloat())
                    LazyRow(Modifier.bleed(16), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
                        items(vm.lists, key = { it.id }) { l ->
                            val a = remember { Anchor() }
                            Chip(l.name ?: "Liste", l.id == vm.current, Modifier.anchor(a)) { if (l.id != vm.current) vm.select(l.id) else tray.open(a.rect) { ListTray(l, vm, done) } }
                        }
                        item("new") { val a = remember { Anchor() }; Chip("Neue Liste", false, Modifier.anchor(a), Ic.Plus) { tray.open(a.rect) { NewListTray(vm) } } }
                    }
                    if (vm.current != null) Field(
                        text, { text = it }, "Zum Beispiel: 500 g Mehl, 2 Zitronen", icon = Ic.CirclePlus, container = c.surfaceContainerLowest,
                        keyboard = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { add() }),
                        trailing = { AnimatedContent(text.isNotBlank(), label = "send", transitionSpec = { (fadeIn() + scaleIn(Springs.bouncy(), 0.3f)) togetherWith (fadeOut() + scaleOut()) }) { if (it) Icon(Ic.Send, "Hinzufügen", pressIcon { add() }, c.primary) } },
                    )
                }
            }
            if (vm.items.isEmpty() && !vm.loading) item("empty") {
                val e = vm.error
                val gentle = Modifier.animateItem(null, Springs.offset, Springs.fade())
                if (e != null) Empty(Ic.CloudOff, "Keine Verbindung", e.readable(), gentle)
                else if (vm.current == null) Empty(Ic.ShoppingBasket, "Noch keine Liste", "Leg eine Liste an, dann kannst du Zutaten direkt aus Rezepten übernehmen.", gentle)
                else Empty(Ic.ShoppingBasket, "Nichts zu kaufen", "Tippe oben etwas ein oder übernimm Zutaten aus einem Rezept.", gentle, wait = 160)
            }
            if (fresh.isNotEmpty()) item("fresh", "g") {
                Text("Gerade hinzugefügt", Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade()).padding(start = 16.dp, top = 22.dp, bottom = 8.dp), c.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            itemsIndexed(fresh, { _, i -> vm.key(i) }, { _, _ -> "i" }) { n, i -> ItemRow(i, vm, n == 0, n == fresh.lastIndex, Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade())) }
            groups.forEach { (label, l) ->
                item("g-${label?.id}", "g") {
                    val a = remember { Anchor() }
                    Row(
                        Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade()).padding(start = 4.dp, top = 14.dp).anchor(a)
                            .pressable(corner = 14.dp, label = "Kategorie bearbeiten") { tray.open(a.rect) { if (label != null) LabelTray(label, vm) else LabelsTray(vm) } }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(label.tint()))
                        Text(label?.name ?: "Sonstiges", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                }
                itemsIndexed(l, { _, i -> vm.key(i) }, { _, _ -> "i" }) { n, i -> ItemRow(i, vm, n == 0, n == l.lastIndex, Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade())) }
            }
            if (done.isNotEmpty()) {
                item("done", "g") {
                    Row(Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade()).fillMaxWidth().padding(start = 16.dp, top = 22.dp, bottom = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        MorphText("Im Korb (${done.size})", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        Text("Aufräumen", pressIcon { vm.remove(done) }.padding(6.dp), c.primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
                itemsIndexed(done, { _, i -> vm.key(i) }, { _, _ -> "i" }) { n, i -> ItemRow(i, vm, n == 0, n == done.lastIndex, Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade())) }
            }
        }
    }
}

@Composable
private fun ProgressBar(value: Float) {
    val c = MaterialTheme.colorScheme
    val p by animateFloatAsState(value, Springs.calm(), label = "p")
    Box(Modifier.fillMaxWidth().height(7.dp).drawBehind {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(c.surfaceContainerHigh, cornerRadius = r)
        if (p > 0.004f) drawRoundRect(c.secondary, size = Size((size.width * p.coerceIn(0f, 1f)).coerceAtLeast(size.height), size.height), cornerRadius = r)
    })
}

/** Abhaken streicht den Text Zeile für Zeile durch; nach links wischen entfernt den Eintrag. */
@Composable
private fun ItemRow(i: ShoppingItem, vm: ShoppingVm, first: Boolean, last: Boolean, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val x = remember { Slide() }
    var width by remember { mutableIntStateOf(0) }
    var gone by remember { mutableStateOf(false) }
    var left by remember { mutableFloatStateOf(0f) }
    val strike by animateFloatAsState(if (i.checked) 1f else 0f, Springs.calm(), label = "strike")
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var armed by remember { mutableStateOf(false) }
    val pop by animateFloatAsState(if (armed) 1.25f else 1f, Springs.bouncy(), label = "arm")
    val shape = groupShape(first, last)
    Box(modifier) {
        Box(Modifier.matchParentSize().graphicsLayer {
            // Nach dem Loslassen verschwindet das Rot zusammen mit der Zeile.
            val out = width * 1.1f
            alpha = if (gone) ((out + x.value) / (out + left).coerceAtLeast(1f)).coerceIn(0f, 1f) else (x.value.absoluteValue / 60f).coerceIn(0f, 1f)
        }.clip(shape).background(c.error).padding(end = 22.dp), Alignment.CenterEnd) {
            Icon(Ic.Trash, null, Modifier.size(22.dp).graphicsLayer { scaleX = pop; scaleY = pop }, c.onError)
        }
        Row(
            Modifier.fillMaxWidth().onSizeChanged { width = it.width }.graphicsLayer { translationX = x.value }
                .draggable(rememberDraggableState { d ->
                    x.to((x.value + d).coerceAtMost(0f))
                    val now = x.value < -width * 0.24f
                    if (now != armed) { armed = now; haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
                }, Orientation.Horizontal, enabled = !gone, onDragStopped = { v ->
                    if (gone) return@draggable
                    if (armed || v < -2200f) { left = x.value; gone = true; x.settle(scope, -width * 1.1f, tween(200, easing = LinearOutSlowInEasing)) { vm.remove(listOf(i)) } }
                    else x.settle(scope, 0f, Springs.bouncy(), v)
                })
                .background(c.surfaceContainerLowest, shape).divider(!last, 53.dp)
                .pressable(scale = 0.985f, haptic = HapticFeedbackType.Confirm) { vm.toggle(i) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
        ) {
            CheckMark(i.checked)
            Text(
                i.title.replaceFirstChar { it.uppercase() },
                Modifier.weight(1f).graphicsLayer { alpha = 1f - 0.55f * strike }.drawWithContent {
                    drawContent()
                    val l = layout ?: return@drawWithContent
                    val total = (0 until l.lineCount).sumOf { l.getLineRight(it).toDouble() }.toFloat()
                    var left = total * strike
                    for (n in 0 until l.lineCount) {
                        val w = l.getLineRight(n); val y = (l.getLineTop(n) + l.getLineBottom(n)) / 2 + 1.dp.toPx()
                        if (left > 2f) drawLine(c.onSurface, Offset(0f, y), Offset(minOf(w, left), y), 1.8f.dp.toPx(), StrokeCap.Round)
                        left -= w
                    }
                },
                style = MaterialTheme.typography.bodyLarge, onTextLayout = { layout = it },
            )
            if (i.detail.isNotBlank()) MorphText(i.detail, style = NumberStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize), color = c.onSurfaceVariant, mode = MorphMode.Digits)
        }
    }
}

@Composable
private fun NewListTray(vm: ShoppingVm) {
    val tray = LocalTray.current
    var name by remember { mutableStateOf("") }
    fun go() { if (name.isNotBlank()) { vm.createList(name.trim()); tray.close() } }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        Text("Neue Liste", style = MaterialTheme.typography.headlineMedium)
        Field(name, { name = it }, "Wochenmarkt, Drogerie …", actions = KeyboardActions(onDone = { go() }), keyboard = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done))
        PillButton("Anlegen", Modifier.fillMaxWidth(), enabled = name.isNotBlank()) { go() }
    }
}

@Composable
private fun ListTray(l: ShoppingListSummary, vm: ShoppingVm, done: List<ShoppingItem>) {
    val tray = LocalTray.current
    var sure by remember { mutableStateOf(false) }
    Column(Modifier.padding(24.dp)) {
        TrayTitle(l.name ?: "Liste")
        if (done.isNotEmpty()) MenuRow(Ic.ListChecks, "Erledigtes entfernen") { vm.remove(done); tray.close() }
        MenuRow(Ic.Tags, "Kategorien", chevron = true) { tray.open { LabelsTray(vm) } }
        MenuRow(Ic.Trash, if (sure) "Liste wirklich löschen?" else "Liste löschen", MaterialTheme.colorScheme.error) { if (sure) { vm.deleteList(l.id); tray.close() } else sure = true }
    }
}

@Composable
internal fun MLabel?.tint(): Color = remember(this?.color) { runCatching { Color(this!!.color.toColorInt()) }.getOrNull() } ?: MaterialTheme.colorScheme.outline

/** Alle Kategorien der Einkaufsliste. */
@Composable
private fun LabelsTray(vm: ShoppingVm) {
    val tray = LocalTray.current
    LaunchedEffect(Unit) { vm.loadLabels() }
    fun edit(l: MLabel) = tray.open { LabelTray(l, vm) { tray.open { LabelsTray(vm) } } }
    Column(Modifier.padding(24.dp)) {
        TrayTitle("Kategorien")
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            vm.labels?.forEach { l -> MenuRow(Ic.Tag, l.name, trailing = { Box(Modifier.size(12.dp).clip(CircleShape).background(l.tint())) }, chevron = true) { edit(l) } }
        }
        MenuRow(Ic.Plus, "Neue Kategorie", MaterialTheme.colorScheme.primary) { edit(MLabel(color = LabelColors.first())) }
    }
}

internal val LabelColors = listOf("#3FA35B", "#8DB600", "#E0A100", "#F26B21", "#E5484D", "#D6409F", "#8E4EC6", "#4B8FD9", "#12A594", "#A07553", "#959595")

@Composable
internal fun ColorDots(own: String, color: String, onPick: (String) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    // Eine eigene Farbe aus Mealie bleibt wählbar.
    (listOfNotNull(own.takeIf { x -> x.isNotBlank() && LabelColors.none { it.equals(x, true) } }) + LabelColors).forEach { x ->
        val on by animateFloatAsState(if (x.equals(color, true)) 1f else 0f, Springs.bouncy(), label = "color")
        val col = MLabel(color = x).tint()
        Box(
            Modifier.size(38.dp).pressable(corner = 19.dp, haptic = HapticFeedbackType.SegmentTick, label = "Farbe") { onPick(x) }
                .border(2.dp, col.copy(alpha = on.coerceIn(0f, 1f)), CircleShape).graphicsLayer { val s = 1f - 0.26f * on; scaleX = s; scaleY = s }.clip(CircleShape).background(col),
        )
    }
}

/** Name und Farbe einer Kategorie. Sie gelten in ganz Mealie. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LabelTray(l: MLabel, vm: ShoppingVm, back: (() -> Unit)? = null) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val new = l.id.isEmpty()
    var name by remember { mutableStateOf(l.name) }
    var color by remember { mutableStateOf(l.color) }
    var sure by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (vm.labels == null) vm.loadLabels() }
    val taken = vm.labels.orEmpty().any { it.id != l.id && it.name.equals(name.trim(), true) }
    val ok = name.isNotBlank() && !taken && (new || name.trim() != l.name || color != l.color)
    fun leave() { if (back != null) back() else tray.close() }
    fun save() { if (ok) { vm.saveLabel(l.copy(name = name.trim(), color = color)); leave() } }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(16.dp)) {
        Text(if (new) "Neue Kategorie" else "Kategorie", style = MaterialTheme.typography.headlineMedium)
        Field(name, { name = it }, "Backen, Getränke …", actions = KeyboardActions(onDone = { save() }), keyboard = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done))
        if (taken) Text("Diese Kategorie gibt es schon.", style = MaterialTheme.typography.bodySmall, color = c.error)
        ColorDots(l.color, color) { color = it }
        PillButton(if (new) "Anlegen" else "Speichern", Modifier.fillMaxWidth(), enabled = ok) { save() }
        if (!new) MenuRow(Ic.Trash, if (sure) "Wirklich löschen?" else "Kategorie löschen", c.error, sub = if (sure) "Die Lebensmittel bleiben und stehen dann unter Sonstiges." else null) { if (sure) { vm.deleteLabel(l); leave() } else sure = true }
    }
}
