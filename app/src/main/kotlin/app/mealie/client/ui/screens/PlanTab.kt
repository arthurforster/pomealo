package app.mealie.client.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.MealType
import app.mealie.client.data.MealieApi
import app.mealie.client.data.PlanEntry
import app.mealie.client.data.Quantities
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.Store
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.label
import app.mealie.client.data.range
import app.mealie.client.data.ruleFilter
import app.mealie.client.data.shown
import app.mealie.client.data.supports
import app.mealie.client.data.written
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.DishImage
import app.mealie.client.ui.components.DishRow
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Fold
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.shrink
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.CollapsingColumn
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.route
import app.mealie.client.ui.shared
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalOnCard
import app.mealie.client.ui.theme.NumberStyle
import app.mealie.client.ui.theme.floating
import app.mealie.client.ui.theme.glass
import app.mealie.client.ui.theme.luminous
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

class PlanVm(val store: Store) : ViewModel() {
    /** Der Tag, mit dem die Woche beginnt; meist ein Montag. */
    var monday by mutableStateOf(weekOf(LocalDate.now()))
        private set

    /** Alle geladenen Wochen; der Wechsel zeigt so sofort Inhalt. */
    val entries = mutableStateMapOf<Int, PlanEntry>()
    private var job: Job? = null

    init {
        load()
        viewModelScope.launch {
            store.planChanged.drop(1).collect {
                weekOf(monday.plusDays(3)).let { if (it != monday) monday = it }
                load()
            }
        }
        viewModelScope.launch {
            val s = store.session
            val d =
                runCatching { store.api.one("households/preferences").int("firstDayOfWeek") }
                    .getOrNull() ?: return@launch
            if (d != s.weekStart && (d != 0 || s.weekChosen)) {
                s.weekStart = d
                monday = weekOf(LocalDate.now())
                load()
            }
        }
    }

    fun weekOf(d: LocalDate): LocalDate =
        d.with(
            TemporalAdjusters.previousOrSame(
                DayOfWeek.of(store.session.weekStart.let { if (it == 0) 7 else it })
            )
        )

    fun week(d: LocalDate) {
        monday = d
        load()
    }

    fun of(day: LocalDate): List<PlanEntry> {
        val s = day.toString()
        return entries.values
            .filter { it.date == s && it.endDate == null }
            .sortedWith(compareBy({ it.entryType.ordinal }, { it.position }, { it.id }))
    }

    /** Für die ganze Woche geplant, ohne festen Tag. */
    fun whole(m: LocalDate): List<PlanEntry> {
        val a = m.toString()
        val b = m.plusDays(6).toString()
        return entries.values
            .filter { it.endDate != null && it.date <= b && it.endDate >= a }
            .sortedWith(compareBy({ it.entryType.ordinal }, { it.position }, { it.id }))
    }

    fun load() {
        job?.cancel()
        val from = monday
        val to = monday.plusDays(6)
        job = viewModelScope.launch {
            runCatching {
                    store.api.plan(from.minusDays(7).toString(), to.plusDays(7).toString(), true)
                }
                .onSuccess { l ->
                    val range = from.minusDays(7).toString()..to.plusDays(7).toString()
                    val ids = l.mapTo(HashSet()) { it.id }
                    entries.keys
                        .filter { entries[it]!!.date in range && it !in ids }
                        .forEach { entries.remove(it) }
                    l.forEach { entries[it.id] = it }
                }
                .onFailure { if (it !is kotlinx.coroutines.CancellationException) store.fail(it) }
        }
    }

    private fun around(e: PlanEntry) =
        LocalDate.parse(e.date).let { d ->
            if (e.endDate == null) of(d) else whole(d).filter { it.date == e.date }
        }

    /** Nachbar derselben Mahlzeit, mit dem [e] den Platz tauschen kann. */
    fun beside(e: PlanEntry, by: Int): PlanEntry? =
        around(e)
            .let { l -> l.getOrNull(l.indexOfFirst { it.id == e.id } + by) }
            ?.takeIf {
                it.entryType == e.entryType && store.session.server supports Feature.PlanOrder
            }

    fun shift(e: PlanEntry, by: Int) {
        val l = around(e).toMutableList()
        val i = l.indexOfFirst { it.id == e.id }
        val j = i + by
        if (i < 0 || j !in l.indices) return
        val old = l.toList()
        java.util.Collections.swap(l, i, j)
        l.forEachIndexed { n, x -> entries[x.id] = x.copy(position = n) }
        viewModelScope.launch {
            runCatching {
                    store.api.call(
                        "PUT",
                        "households/mealplans/reorder",
                        kotlinx.serialization.json.JsonArray(
                            listOf(
                                json(
                                    "date" to e.date,
                                    "endDate" to e.endDate,
                                    "entryIds" to l.map { it.id },
                                )
                            )
                        ),
                    )
                }
                .onSuccess { store.touchPlan() }
                .onFailure {
                    old.forEach { x -> entries[x.id] = x }
                    store.fail(it)
                }
        }
    }

    fun move(e: PlanEntry, day: LocalDate) =
        update(e, e.copy(date = day.toString(), endDate = null))

    fun update(e: PlanEntry, new: PlanEntry) {
        entries[e.id] = new
        viewModelScope.launch {
            runCatching { store.api.updatePlan(new) }
                .onSuccess { store.touchPlan() }
                .onFailure {
                    entries[e.id] = e
                    store.fail(it)
                }
        }
    }

    fun remove(e: PlanEntry) {
        entries.remove(e.id)
        viewModelScope.launch {
            runCatching { store.api.deletePlan(e.id) }
                .onSuccess { store.touchPlan() }
                .onFailure {
                    entries[e.id] = e
                    store.fail(it)
                }
        }
    }

    /**
     * Mealie würfelt ohne Gedächtnis. Was an dem Tag schon steht, wird deshalb ein paar Mal neu
     * gezogen.
     */
    private suspend fun roll(date: String, type: MealType, end: String? = null): PlanEntry {
        val there =
            entries.values.filter { it.date == date }.mapNotNullTo(HashSet()) { it.recipeId }
        var e = store.api.randomPlan(date, type, end)
        repeat(4) {
            if (e.recipeId !in there) return e
            val old = e
            e = store.api.randomPlan(date, type, end)
            runCatching { store.api.deletePlan(old.id) }
        }
        return e
    }

    fun dice(day: LocalDate, type: MealType) {
        viewModelScope.launch {
            runCatching { roll(day.toString(), type) }
                .onSuccess {
                    entries[it.id] = it
                    store.touchPlan()
                }
                .onFailure(store::fail)
        }
    }

    /** Neu würfeln: altes Gericht raus, neues rein. */
    fun reroll(e: PlanEntry) {
        viewModelScope.launch {
            runCatching { roll(e.date, e.entryType, e.endDate) }
                .onSuccess {
                    entries[it.id] = it
                    entries.remove(e.id)
                    runCatching { store.api.deletePlan(e.id) }
                    store.touchPlan()
                }
                .onFailure(store::fail)
        }
    }
}

private class Drag(val entry: PlanEntry, val from: Rect)

@Composable
fun PlanTab() {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val vm = viewModel { PlanVm(app.store) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val today = remember { LocalDate.now() }

    // Ziehen und Ablegen: die Karte schwebt über der Liste, Tage öffnen sich darunter.
    var drag by remember { mutableStateOf<Drag?>(null) }
    val pos = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val lift = remember { Animatable(0f) }
    val finger = remember { arrayOf(Offset.Zero) } // gilt sofort, pos folgt im nächsten Bild
    val days = remember { arrayOfNulls<Rect>(7) }
    var over by remember { mutableStateOf<LocalDate?>(null) }
    var root by remember { mutableStateOf(Rect.Zero) }
    // In der Wochenleiste angetippter Tag: leuchtet kurz auf, damit man ihn sofort findet.
    var spot by remember { mutableStateOf<Pair<LocalDate, Long>?>(null) }
    LaunchedEffect(spot) {
        if (spot != null) {
            delay(1600)
            spot = null
        }
    }
    val edge = with(LocalDensity.current) { 130.dp.toPx() }
    val tops = remember { FloatArray(7) }
    val inset = with(LocalDensity.current) { 16.dp.toPx() }

    // Der nächstgelegene sichtbare Tag gewinnt, auch wenn der Finger gerade zwischen zwei Karten
    // ist.
    fun aim() {
        val y = finger[0].y + (drag ?: return).from.height / 2
        val i =
            days.indices
                .filter { (days[it]?.height ?: 0f) > 0f }
                .minByOrNull {
                    val d = days[it]!!
                    maxOf(d.top - y, y - d.bottom, 0f)
                } ?: return
        val hit = vm.monday.plusDays(i.toLong())
        if (hit != over) {
            over = hit
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    LaunchedEffect(drag) {
        while (drag != null && isActive) {
            val y = finger[0].y + drag!!.from.height / 2
            val v =
                when {
                    y < root.top + edge -> -(root.top + edge - y) / edge
                    y > root.bottom - edge * 1.3f -> (y - root.bottom + edge * 1.3f) / edge
                    else -> 0f
                }
            if (v != 0f && over != null) {
                scroll.scrollBy(v.coerceIn(-1f, 1f) * 18f)
                aim()
            }
            delay(8)
        }
    }

    @Composable
    fun Line(e: PlanEntry, here: Boolean, day: LocalDate?) {
        PlanRow(
            e,
            if (drag?.entry?.id == e.id) (if (here) 0.12f else 0f)
            else if (!here && vm.entries[e.id] != null) 0f else 1f,
            vm,
            onLift = { r ->
                finger[0] = r.topLeft
                drag = Drag(e, r)
                over = day
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    pos.snapTo(r.topLeft)
                    lift.animateTo(1f, Springs.bouncy())
                }
            },
            onDrag = { d ->
                finger[0] += d
                scope.launch { pos.snapTo(finger[0]) }
                aim()
            },
            onDrop = {
                val g = drag
                val target = over
                if (g != null)
                    scope.launch {
                        val move =
                            target != null &&
                                (target.toString() != g.entry.date || g.entry.endDate != null)
                        val to =
                            if (move)
                                days[
                                        ChronoUnit.DAYS.between(vm.monday, target)
                                            .toInt()
                                            .coerceIn(0, 6)]
                                    ?.let { Offset(it.left + inset, it.bottom) } ?: g.from.topLeft
                            else g.from.topLeft
                        launch { lift.animateTo(0f, Springs.smooth()) }
                        if (move) {
                            vm.move(g.entry, target)
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        }
                        over = null
                        pos.animateTo(to, Springs.snappy())
                        drag = null
                    }
            },
        )
    }

    Pinned(
        stringResource(
            R.string.plan_week_title,
            vm.monday.plusDays(3).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR),
        ),
        scroll,
        Modifier.onGloballyPositioned { root = it.boundsInRoot() },
        actions = {
            // Nur in anderen Wochen: zurück zu heute.
            val now = vm.weekOf(today)
            AnimatedVisibility(
                vm.monday != now,
                enter =
                    fadeIn(Springs.fade()) +
                        scaleIn(
                            Springs.bouncy(),
                            0.6f,
                            TransformOrigin(if (ahead > 0) 1f else 0f, 0.5f),
                        ),
                exit =
                    fadeOut(Springs.fade()) +
                        scaleOut(
                            Springs.snappy(),
                            0.6f,
                            TransformOrigin(if (ahead > 0) 1f else 0f, 0.5f),
                        ),
            ) {
                Box(
                    Modifier.pressable(
                            scale = 0.9f,
                            label = stringResource(R.string.plan_to_current),
                        ) {
                            vm.week(now)
                            spot = today to System.nanoTime()
                            scope.launch {
                                scroll.animateScrollTo(
                                    tops[ChronoUnit.DAYS.between(now, today).toInt()]
                                        .toInt()
                                        .coerceAtLeast(0),
                                    Springs.smooth(),
                                )
                            }
                        }
                        .height(46.dp)
                        .glass(CircleShape)
                        .padding(horizontal = 16.dp),
                    Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.plan_today),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                    )
                }
            }
            RoundButton(Ic.ArrowLeft, stringResource(R.string.plan_previous), size = 46.dp) {
                vm.week(vm.monday.minusWeeks(1))
            }
            RoundButton(Ic.ArrowRight, stringResource(R.string.plan_next), size = 46.dp) {
                vm.week(vm.monday.plusWeeks(1))
            }
        },
        overlay = { drag?.let { g -> Carried(g, pos.value, root, lift.value) } },
    ) { top ->
        // Nur sieben Tage: alle bleiben bestehen, damit eine gezogene Karte auch beim
        // Weiterscrollen am Finger bleibt.
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = top, bottom = 160.dp),
            Arrangement.spacedBy(14.dp),
        ) {
            MorphText(
                range(vm.monday, vm.monday.plusDays(6)),
                Modifier.padding(start = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant,
            )
            AnimatedContent(
                vm.monday,
                label = "week",
                transitionSpec = {
                    val d = if (targetState > initialState) ahead else -ahead
                    (slideInHorizontally(Springs.offset) { d * it } +
                        fadeIn(Springs.fade())) togetherWith
                        (slideOutHorizontally(Springs.offset) { -d * it } + fadeOut(Springs.fade()))
                },
            ) { m ->
                WeekStrip(m, today, spot?.first, vm) { i ->
                    spot = m.plusDays(i.toLong()) to System.nanoTime()
                    scope.launch {
                        scroll.animateScrollTo(tops[i].toInt().coerceAtLeast(0), Springs.smooth())
                    }
                }
            }
            val whole = vm.whole(vm.monday)
            AnimatedVisibility(
                whole.isNotEmpty(),
                enter = expandVertically(Springs.size) + fadeIn(Springs.fade()),
                exit = shrinkVertically(Springs.size) + fadeOut(Springs.fade()),
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(c.surfaceContainerLowest, CardShape)
                        .padding(16.dp)
                ) {
                    CompositionLocalProvider(LocalOnCard provides true) {
                        Text(
                            stringResource(R.string.plan_whole_week_card),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        key(vm.monday) {
                            CollapsingColumn(whole, { it.id }) { e, here -> Line(e, here, null) }
                        }
                    }
                }
            }
            repeat(7) { i ->
                val day = vm.monday.plusDays(i.toLong())
                val entries = vm.of(day)
                val hot = over == day && drag != null || spot?.first == day
                val glow by
                    animateFloatAsState(
                        if (hot) 1f else 0f,
                        if (hot) Springs.smooth() else Springs.calm(),
                        label = "hot",
                    )
                Column(
                    Modifier.fillMaxWidth()
                        .onGloballyPositioned {
                            days[i] = it.boundsInRoot()
                            tops[i] = it.positionInParent().y
                        }
                        .graphicsLayer {
                            val s = 1f + 0.018f * glow
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CardShape)
                        .background(c.surfaceContainerLowest)
                        .drawBehind { drawRect(c.primaryContainer, alpha = glow) }
                        .padding(16.dp)
                ) {
                    CompositionLocalProvider(LocalOnCard provides true) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                                Text(
                                    day.dayName().text(),
                                    Modifier.alignByBaseline(),
                                    if (day == today) c.primary else c.onSurface,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    day.shown("dMMM"),
                                    Modifier.alignByBaseline(),
                                    c.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                )
                            }
                            val d = remember { Anchor() }
                            RoundButton(
                                Ic.Dices,
                                stringResource(R.string.plan_roll),
                                Modifier.anchor(d),
                                size = 36.dp,
                            ) {
                                tray.open(d.rect) { DiceTray(day, vm) }
                            }
                            val a = remember { Anchor() }
                            RoundButton(
                                Ic.Plus,
                                stringResource(R.string.plan_add),
                                Modifier.anchor(a),
                                size = 36.dp,
                            ) {
                                tray.open(a.rect) { PickTray(day, vm) }
                            }
                        }
                        key(day) {
                            CollapsingColumn(entries, { it.id }) { e, here -> Line(e, here, day) }
                        }
                    }
                }
            }
            val ids =
                ((0L..6L).flatMap { vm.of(vm.monday.plusDays(it)) } + whole).mapNotNull { e ->
                    e.recipeId?.let { it to e.recipeScale }
                }
            val a = remember { Anchor() }
            if (ids.isNotEmpty())
                PillButton(
                    stringResource(R.string.plan_to_shopping),
                    Modifier.anchor(a).fillMaxWidth(),
                    Ic.ShoppingBasket,
                ) {
                    tray.open(a.rect) { ToShoppingTray(ids) }
                }
        }
    }
}

@Composable
private fun BoxScope.Carried(g: Drag, at: Offset, root: Rect, lift: Float) {
    val d = LocalDensity.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.align(AbsoluteAlignment.TopLeft)
            .absoluteOffset {
                IntOffset((at.x - root.left).roundToInt(), (at.y - root.top).roundToInt())
            }
            .width(with(d) { g.from.width.toDp() })
            .graphicsLayer {
                val s = 1f + 0.05f * lift
                scaleX = s
                scaleY = s
                rotationZ = -2.2f * lift
            }
            .floating(shape, 1.6f)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, shape)
    ) {
        PlanCard(g.entry, null)
    }
}

private val Offset.Companion.VectorConverter
    get() =
        androidx.compose.animation.core.TwoWayConverter<
            Offset,
            androidx.compose.animation.core.AnimationVector2D,
        >(
            { androidx.compose.animation.core.AnimationVector2D(it.x, it.y) },
            { Offset(it.v1, it.v2) },
        )

/** Wochenleiste: Punkte zeigen, an welchen Tagen etwas geplant ist. */
@Composable
private fun WeekStrip(
    m: LocalDate,
    today: LocalDate,
    spot: LocalDate?,
    vm: PlanVm,
    onDay: (Int) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(c.surfaceContainerLowest, CardShape).padding(5.dp)) {
        repeat(7) { i ->
            val d = m.plusDays(i.toLong())
            val on = d == today
            val n = vm.of(d).size
            val dot by animateFloatAsState(if (n > 0) 1f else 0f, Springs.bouncy(), label = "dot")
            val lit by
                animateFloatAsState(
                    if (d == spot) 1f else 0f,
                    if (d == spot) Springs.smooth() else Springs.calm(),
                    label = "spot",
                )
            Column(
                Modifier.weight(1f)
                    .pressable(scale = 0.88f, haptic = HapticFeedbackType.SegmentTick) { onDay(i) }
                    .drawBehind {
                        if (!on && lit > 0f)
                            drawRoundRect(
                                c.primaryContainer,
                                cornerRadius = CornerRadius(16.dp.toPx()),
                                alpha = lit.coerceAtMost(1f),
                            )
                    }
                    .then(
                        if (on)
                            Modifier.luminous(c.primary, RoundedCornerShape(16.dp), glow = false)
                        else Modifier
                    )
                    .padding(vertical = 10.dp)
                    .drawBehind {
                        val col = if (on) c.onPrimary else c.secondary
                        drawCircle(
                            col,
                            2.8f.dp.toPx() * dot.coerceAtLeast(0f),
                            Offset(size.width / 2, size.height + 1.dp.toPx()),
                        )
                    },
                Arrangement.spacedBy(2.dp),
                Alignment.CenterHorizontally,
            ) {
                Text(
                    d.dayOfWeek.label(TextStyle.SHORT_STANDALONE),
                    Modifier.shrink(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (on) c.onPrimary else c.onSurfaceVariant,
                )
                Text(
                    Quantities.number(d.dayOfMonth.toDouble(), 0),
                    Modifier.padding(bottom = 6.dp),
                    style =
                        NumberStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
                    color = if (on) c.onPrimary else c.onSurface,
                )
            }
        }
    }
}

@Composable
private fun PlanRow(
    e: PlanEntry,
    visible: Float,
    vm: PlanVm,
    onLift: (Rect) -> Unit,
    onDrag: (Offset) -> Unit,
    onDrop: () -> Unit,
) {
    val nav = LocalNav.current
    val tray = LocalTray.current
    var rect by remember { mutableStateOf(Rect.Zero) }
    val a = remember { Anchor() }
    val lift by rememberUpdatedState(onLift)
    val dragBy by rememberUpdatedState(onDrag)
    val drop by rememberUpdatedState(onDrop)
    val pop = remember { Animatable(0.7f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, Springs.bouncy()) }
    Box(
        Modifier.padding(top = 10.dp)
            .onGloballyPositioned { rect = it.boundsInRoot() }
            .graphicsLayer {
                alpha = visible * pop.value.coerceIn(0f, 1f)
                scaleX = pop.value
                scaleY = pop.value
            }
            .pointerInput(e.id) {
                detectDragGesturesAfterLongPress({ lift(rect) }, { drop() }, { drop() }) { ch, d ->
                    ch.consume()
                    dragBy(d)
                }
            }
            .pressable(scale = 0.97f) { e.recipe?.let { nav.go(it.route("plan${e.id}")) } }
    ) {
        PlanCard(e, Modifier.anchor(a).then(pressIcon { tray.open(a.rect) { EntryTray(e, vm) } }))
    }
}

@Composable
private fun PlanCard(e: PlanEntry, menu: Modifier?) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        val r = e.recipe
        if (r != null)
            Box(
                (if (menu != null) Modifier.shared("img-plan${e.id}-${r.id}") else Modifier)
                    .size(60.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                DishImage(r.id, r.image, Modifier.fillMaxSize(), MealieApi.ImageSize.Card, r.name)
            }
        else
            Box(
                Modifier.size(60.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.surfaceContainerHigh),
                Alignment.Center,
            ) {
                Icon(Ic.Utensils, null, Modifier.size(24.dp), c.onSurfaceVariant)
            }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(e.entryType.label),
                style = MaterialTheme.typography.labelMedium,
                color = c.onSurfaceVariant,
            )
            Text(
                r?.name ?: e.title.ifBlank { e.text },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val more =
                listOfNotNull(
                    e.recipeScale
                        .takeIf { r != null && it != 1.0 }
                        ?.let { stringResource(R.string.plan_scaled, Quantities.format(it)) },
                    e.text.takeIf { r == null && e.title.isNotBlank() && it.isNotBlank() },
                )
            if (more.isNotEmpty())
                Text(
                    more.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
        }
        if (menu != null)
            Box(menu.size(40.dp), Alignment.Center) {
                Icon(
                    Ic.Ellipsis,
                    stringResource(R.string.plan_options),
                    Modifier.size(20.dp),
                    c.onSurfaceVariant,
                )
            }
    }
}

@Composable
private fun EntryTray(start: PlanEntry, vm: PlanVm) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var e by remember { mutableStateOf(start) }
    var title by remember { mutableStateOf(e.title) }
    var text by remember { mutableStateOf(e.text) }
    fun set(n: PlanEntry) {
        val old = e
        e = n
        vm.update(old, n)
    }
    Column(
        Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(6.dp),
    ) {
        TrayTitle(e.recipe?.name ?: e.title.ifBlank { stringResource(R.string.plan_entry_note) })
        DayPicker(LocalDate.parse(e.date).let { if (e.endDate == null) it else LocalDate.MIN }) {
            vm.move(e, it)
            tray.close()
        }
        FlowRow(
            Modifier.padding(vertical = 8.dp),
            Arrangement.spacedBy(8.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            MealType.entries.forEach { t ->
                Chip(stringResource(t.label), t == e.entryType) {
                    if (t != e.entryType) set(e.copy(entryType = t))
                }
            }
            if (vm.store.session.server supports Feature.WholeWeek)
                Chip(
                    stringResource(R.string.plan_whole_week),
                    e.endDate != null,
                    icon = Ic.CalendarDays,
                ) {
                    if (e.endDate == null) {
                        val m = vm.weekOf(LocalDate.parse(e.date))
                        set(e.copy(date = m.toString(), endDate = m.plusDays(6).toString()))
                    } else set(e.copy(endDate = null))
                }
        }
        if (e.recipeId != null && vm.store.session.server supports Feature.PlanAmount)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                Arrangement.spacedBy(10.dp),
                Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.plan_amount),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(R.string.plan_amount_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceVariant,
                    )
                }
                RoundButton(Ic.Minus, stringResource(R.string.plan_less), size = 38.dp) {
                    if (e.recipeScale > 0.5) set(e.copy(recipeScale = e.recipeScale - 0.5))
                }
                MorphText(
                    "${Quantities.format(e.recipeScale, false)}×",
                    Modifier.widthIn(min = 40.dp),
                    style =
                        NumberStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize),
                )
                RoundButton(Ic.Plus, stringResource(R.string.plan_more), size = 38.dp) {
                    set(e.copy(recipeScale = e.recipeScale + 0.5))
                }
            }
        if (e.recipeId == null) {
            Group {
                TextRow(
                    stringResource(R.string.word_title),
                    title,
                    { title = it },
                    hint = stringResource(R.string.plan_note_title_hint),
                    divider = true,
                    keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
                )
                TextRow(
                    stringResource(R.string.plan_entry_note),
                    text,
                    { text = it },
                    hint = stringResource(R.string.plan_note_text_hint),
                    singleLine = false,
                    keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
                )
            }
            Fold(title != e.title || text != e.text) {
                PillButton(
                    stringResource(R.string.action_save),
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    enabled = title.isNotBlank() || text.isNotBlank(),
                ) {
                    set(e.copy(title = title.trim(), text = text.trim()))
                    tray.close()
                }
            }
        }
        if (vm.beside(e, -1) != null)
            MenuRow(Ic.ArrowUp, stringResource(R.string.plan_move_up)) {
                vm.shift(e, -1)
                tray.close()
            }
        if (vm.beside(e, 1) != null)
            MenuRow(Ic.ArrowDown, stringResource(R.string.plan_move_down)) {
                vm.shift(e, 1)
                tray.close()
            }
        MenuRow(
            Ic.Dices,
            if (e.recipeId != null) stringResource(R.string.plan_reroll)
            else stringResource(R.string.plan_roll_recipe),
            modifier = Modifier.padding(top = 4.dp),
        ) {
            vm.reroll(e)
            tray.close()
        }
        if (e.recipeId != null)
            MenuRow(Ic.ShoppingBasket, stringResource(R.string.plan_entry_to_shopping)) {
                tray.open { ToShoppingTray(listOf(e.recipeId!! to e.recipeScale)) }
            }
        MenuRow(Ic.Trash, stringResource(R.string.plan_remove), c.error) {
            vm.remove(e)
            tray.drop()
        }
    }
}

/** Ein Tipp auf die Mahlzeit würfelt sofort. */
@Composable
private fun DiceTray(day: LocalDate, vm: PlanVm) {
    val nav = LocalNav.current
    val tray = LocalTray.current
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.plan_roll_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            when (day) {
                LocalDate.now() -> stringResource(R.string.plan_roll_today)
                LocalDate.now().plusDays(1) -> stringResource(R.string.plan_roll_tomorrow)
                else -> stringResource(R.string.plan_roll_on, day.dayOfWeek.written())
            },
            Modifier.padding(bottom = 10.dp),
            MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MealType.entries.forEach { t ->
                Chip(stringResource(t.label), false) {
                    vm.dice(day, t)
                    tray.close()
                }
            }
        }
        MenuRow(
            Ic.SlidersHorizontal,
            stringResource(R.string.plan_roll_rules),
            modifier = Modifier.padding(top = 8.dp),
            chevron = true,
        ) {
            tray.close()
            nav.go(Route.Panel(Route.Sub.Rules))
        }
    }
}

/** Rezept oder freie Notiz für einen Tag wählen. */
@Composable
private fun PickTray(day: LocalDate, vm: PlanVm) {
    val tray = LocalTray.current
    val scope = rememberCoroutineScope()
    val store = vm.store
    val pager = remember { RecipePager(store, scope) }
    var text by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(MealType.Dinner) }
    var whole by remember { mutableStateOf(false) }
    // Regeln für den Würfel gelten auf Wunsch auch hier.
    var rules by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var strict by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        runCatching { store.api.all("households/mealplans/rules") }.onSuccess { rules = it }
    }
    val where = remember(rules, type, whole) { ruleFilter(rules, day.takeIf { !whole }, type) }
    LaunchedEffect(text, where, strict) {
        if (text.isNotEmpty()) delay(200)
        pager.load(RecipeQuery(search = text, where = where.takeIf { strict }))
    }
    fun add(id: String?, title: String) {
        scope.launch {
            runCatching {
                    (if (whole) vm.weekOf(day) else day).let { d ->
                        store.api.addPlan(
                            d.toString(),
                            type,
                            id,
                            title,
                            if (whole) d.plusDays(6).toString() else null,
                        )
                    }
                }
                .onSuccess {
                    vm.entries[it.id] = it
                    store.touchPlan()
                    tray.close()
                }
                .onFailure(store::fail)
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        MorphText(
            if (whole) stringResource(R.string.plan_pick_title_week, stringResource(type.label))
            else
                stringResource(
                    R.string.plan_pick_title,
                    stringResource(type.label),
                    day.dayName().text(),
                ),
            style = MaterialTheme.typography.headlineMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MealType.entries.forEach { t -> Chip(stringResource(t.label), t == type) { type = t } }
            if (store.session.server supports Feature.WholeWeek)
                Chip(stringResource(R.string.plan_whole_week), whole, icon = Ic.CalendarDays) {
                    whole = !whole
                }
            if (where != null)
                Chip(stringResource(R.string.plan_by_rules), strict, icon = Ic.SlidersHorizontal) {
                    strict = !strict
                }
        }
        Field(text, { text = it }, stringResource(R.string.plan_pick_hint), icon = Ic.Search)
        LazyColumn(
            Modifier.heightIn(max = 330.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (text.isNotBlank())
                item("note") {
                    MenuRow(
                        Ic.Pencil,
                        stringResource(R.string.plan_pick_note, text.trim()),
                        modifier = Modifier.animateItem(),
                    ) {
                        add(null, text.trim())
                    }
                }
            items(pager.items, key = { it.id }) { r ->
                DishRow(r, Modifier.animateItem(placementSpec = Springs.offset)) { add(r.id, "") }
            }
        }
    }
}
