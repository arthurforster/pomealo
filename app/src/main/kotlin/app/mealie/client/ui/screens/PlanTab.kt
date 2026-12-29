package app.mealie.client.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.PlanEntry
import app.mealie.client.data.Quantities
import app.mealie.client.data.label
import app.mealie.client.data.range
import app.mealie.client.data.shown
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.shrink
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.CollapsingColumn
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalOnCard
import app.mealie.client.ui.theme.NumberStyle
import app.mealie.client.ui.theme.glass
import app.mealie.client.ui.theme.luminous
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PlanTab() {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    val vm = viewModel { PlanVm(app.store) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val today = remember { LocalDate.now() }

    val drag = remember { PlanDrag(vm, scope, haptics) }
    val edge = with(LocalDensity.current) { 130.dp.toPx() }
    LaunchedEffect(drag.lifted) { drag.scrollAtEdges(scroll, edge) }

    // The day tapped in the week strip lights up briefly so that it is easy to spot. The time makes
    // a second tap on the same day count as well.
    var spot by remember { mutableStateOf<Pair<LocalDate, Long>?>(null) }
    LaunchedEffect(spot) {
        if (spot != null) {
            delay(1600)
            spot = null
        }
    }
    val tops = remember { FloatArray(7) }
    fun jumpTo(day: LocalDate, index: Int) {
        spot = day to System.nanoTime()
        scope.launch {
            scroll.animateScrollTo(tops[index].toInt().coerceAtLeast(0), Springs.smooth())
        }
    }

    Pinned(
        stringResource(
            R.string.plan_week_title,
            vm.monday.plusDays(3).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR),
        ),
        scroll,
        Modifier.onGloballyPositioned { drag.root = it.boundsInRoot() },
        actions = {
            WeekButtons(vm, today) { monday ->
                jumpTo(today, ChronoUnit.DAYS.between(monday, today).toInt())
            }
        },
        overlay = { Carried(drag) },
    ) { top ->
        // Only seven days, so no lazy list: all of them stay composed and a dragged card keeps
        // following the finger even when its day scrolls out of view.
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
            WeekPager(vm, today, spot?.first, ::jumpTo)
            val whole = vm.whole(vm.monday)
            AnimatedVisibility(
                whole.isNotEmpty(),
                enter = expandVertically(Springs.size) + fadeIn(Springs.fade()),
                exit = shrinkVertically(Springs.size) + fadeOut(Springs.fade()),
            ) {
                WholeWeekCard(whole, vm, drag)
            }
            repeat(7) { i ->
                val day = vm.monday.plusDays(i.toLong())
                DayCard(
                    day,
                    day == today,
                    spot?.first == day,
                    vm,
                    drag,
                    Modifier.fillMaxWidth().onGloballyPositioned {
                        drag.days[i] = it.boundsInRoot()
                        tops[i] = it.positionInParent().y
                    },
                )
            }
            ToShoppingButton((0L..6L).flatMap { vm.of(vm.monday.plusDays(it)) } + whole)
        }
    }
}

/** Back to the current week, one back, one ahead. [onToday] gets the Monday of this week. */
@Composable
private fun WeekButtons(vm: PlanVm, today: LocalDate, onToday: (LocalDate) -> Unit) {
    val thisWeek = vm.weekOf(today)
    TodayButton(vm.monday != thisWeek) {
        vm.week(thisWeek)
        onToday(thisWeek)
    }
    RoundButton(Ic.ArrowLeft, stringResource(R.string.plan_previous), size = 46.dp) {
        vm.week(vm.monday.minusWeeks(1))
    }
    RoundButton(Ic.ArrowRight, stringResource(R.string.plan_next), size = 46.dp) {
        vm.week(vm.monday.plusWeeks(1))
    }
}

/** The strip of days; changing the week slides it along. */
@Composable
private fun WeekPager(
    vm: PlanVm,
    today: LocalDate,
    spot: LocalDate?,
    onPick: (LocalDate, Int) -> Unit,
) =
    AnimatedContent(
        vm.monday,
        label = "week",
        transitionSpec = {
            val d = if (targetState > initialState) ahead else -ahead
            (slideInHorizontally(Springs.offset) { d * it } + fadeIn(Springs.fade())) togetherWith
                (slideOutHorizontally(Springs.offset) { -d * it } + fadeOut(Springs.fade()))
        },
    ) { monday ->
        WeekStrip(monday, today, spot, vm) { index ->
            onPick(monday.plusDays(index.toLong()), index)
        }
    }

/** Only shown in other weeks: back to today. */
@Composable
private fun TodayButton(visible: Boolean, onClick: () -> Unit) {
    val origin = TransformOrigin(if (ahead > 0) 1f else 0f, 0.5f)
    AnimatedVisibility(
        visible,
        enter = fadeIn(Springs.fade()) + scaleIn(Springs.bouncy(), 0.6f, origin),
        exit = fadeOut(Springs.fade()) + scaleOut(Springs.snappy(), 0.6f, origin),
    ) {
        Box(
            Modifier.pressable(
                    scale = 0.9f,
                    label = stringResource(R.string.plan_to_current),
                    onClick = onClick,
                )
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
}

@Composable
private fun WholeWeekCard(entries: List<PlanEntry>, vm: PlanVm, drag: PlanDrag) {
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, CardShape)
            .padding(16.dp)
    ) {
        CompositionLocalProvider(LocalOnCard provides true) {
            Text(
                stringResource(R.string.plan_whole_week_card),
                style = MaterialTheme.typography.titleLarge,
            )
            key(vm.monday) {
                CollapsingColumn(entries, { it.id }) { entry, here ->
                    DraggableEntry(entry, here, null, vm, drag)
                }
            }
        }
    }
}

/** One day. It lights up as a drop target and when it was picked in the week strip ([spotted]). */
@Composable
private fun DayCard(
    day: LocalDate,
    isToday: Boolean,
    spotted: Boolean,
    vm: PlanVm,
    drag: PlanDrag,
    modifier: Modifier,
) {
    val c = MaterialTheme.colorScheme
    val hot = drag.over == day && drag.lifted != null || spotted
    val glow by
        animateFloatAsState(
            if (hot) 1f else 0f,
            if (hot) Springs.smooth() else Springs.calm(),
            label = "hot",
        )
    Column(
        modifier
            .graphicsLayer {
                val scale = 1f + 0.018f * glow
                scaleX = scale
                scaleY = scale
            }
            .clip(CardShape)
            .background(c.surfaceContainerLowest)
            .drawBehind { drawRect(c.primaryContainer, alpha = glow) }
            .padding(16.dp)
    ) {
        CompositionLocalProvider(LocalOnCard provides true) {
            DayHeading(day, isToday, vm)
            key(day) {
                CollapsingColumn(vm.of(day), { it.id }) { entry, here ->
                    DraggableEntry(entry, here, day, vm, drag)
                }
            }
        }
    }
}

@Composable
private fun DayHeading(day: LocalDate, isToday: Boolean, vm: PlanVm) {
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
            Text(
                day.dayName().text(),
                Modifier.alignByBaseline(),
                if (isToday) c.primary else c.onSurface,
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
        val dice = remember { Anchor() }
        RoundButton(
            Ic.Dices,
            stringResource(R.string.plan_roll),
            Modifier.anchor(dice),
            size = 36.dp,
        ) {
            tray.open(dice.rect) { DiceTray(day, vm) }
        }
        val plus = remember { Anchor() }
        RoundButton(
            Ic.Plus,
            stringResource(R.string.plan_add),
            Modifier.anchor(plus),
            size = 36.dp,
        ) {
            tray.open(plus.rect) { PickTray(day, vm) }
        }
    }
}

@Composable
private fun ToShoppingButton(entries: List<PlanEntry>) {
    val tray = LocalTray.current
    val recipes = entries.mapNotNull { entry -> entry.recipeId?.let { it to entry.recipeScale } }
    val anchor = remember { Anchor() }
    if (recipes.isNotEmpty())
        PillButton(
            stringResource(R.string.plan_to_shopping),
            Modifier.anchor(anchor).fillMaxWidth(),
            Ic.ShoppingBasket,
        ) {
            tray.open(anchor.rect) { ToShoppingTray(recipes) }
        }
}

/** The week at a glance: dots show the days that have something planned. */
@Composable
private fun WeekStrip(
    monday: LocalDate,
    today: LocalDate,
    spot: LocalDate?,
    vm: PlanVm,
    onDay: (Int) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(c.surfaceContainerLowest, CardShape).padding(5.dp)) {
        repeat(7) { i ->
            val day = monday.plusDays(i.toLong())
            WeekStripDay(
                day,
                day == today,
                day == spot,
                vm.of(day).isNotEmpty(),
                Modifier.weight(1f),
            ) {
                onDay(i)
            }
        }
    }
}

@Composable
private fun WeekStripDay(
    day: LocalDate,
    isToday: Boolean,
    spotted: Boolean,
    planned: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val dot by animateFloatAsState(if (planned) 1f else 0f, Springs.bouncy(), label = "dot")
    val lit by
        animateFloatAsState(
            if (spotted) 1f else 0f,
            if (spotted) Springs.smooth() else Springs.calm(),
            label = "spot",
        )
    Column(
        modifier
            .pressable(scale = 0.88f, haptic = HapticFeedbackType.SegmentTick, onClick = onClick)
            .drawBehind {
                if (!isToday && lit > 0f)
                    drawRoundRect(
                        c.primaryContainer,
                        cornerRadius = CornerRadius(16.dp.toPx()),
                        alpha = lit.coerceAtMost(1f),
                    )
            }
            .then(
                if (isToday) Modifier.luminous(c.primary, RoundedCornerShape(16.dp), glow = false)
                else Modifier
            )
            .padding(vertical = 10.dp)
            .drawBehind {
                drawCircle(
                    if (isToday) c.onPrimary else c.secondary,
                    2.8f.dp.toPx() * dot.coerceAtLeast(0f),
                    Offset(size.width / 2, size.height + 1.dp.toPx()),
                )
            },
        Arrangement.spacedBy(2.dp),
        Alignment.CenterHorizontally,
    ) {
        Text(
            day.dayOfWeek.label(TextStyle.SHORT_STANDALONE),
            Modifier.shrink(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall,
            color = if (isToday) c.onPrimary else c.onSurfaceVariant,
        )
        Text(
            Quantities.number(day.dayOfMonth.toDouble(), 0),
            Modifier.padding(bottom = 6.dp),
            style = NumberStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
            color = if (isToday) c.onPrimary else c.onSurface,
        )
    }
}
