package app.mealie.client.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.mealie.client.data.PlanEntry
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.route
import app.mealie.client.ui.theme.floating
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** An entry that is off the ground, and where it was picked up. */
internal class Lifted(val entry: PlanEntry, val from: Rect)

/**
 * Dragging in the planner: the card floats above the list, the days below light up as targets.
 * Positions are in root coordinates.
 */
@Stable
internal class PlanDrag(
    private val vm: PlanVm,
    private val scope: CoroutineScope,
    private val haptics: HapticFeedback,
) {
    var lifted by mutableStateOf<Lifted?>(null)
        private set

    /** The day the card would land on. */
    var over by mutableStateOf<LocalDate?>(null)
        private set

    /** The planner itself. */
    var root by mutableStateOf(Rect.Zero)

    /** Where the seven day cards are right now. */
    val days = arrayOfNulls<Rect>(7)

    /** Where the carried card is drawn. */
    var position by mutableStateOf(Offset.Zero)
        private set

    /** 0 on the ground, 1 fully lifted. */
    val lift = Animatable(0f)

    /** Where the entry sits in the list. Moves along while the days open and close. */
    private var seat = Offset.Zero

    private var landing: Job? = null

    /** The middle of the card decides what it is over, not the finger. */
    private fun middle(card: Lifted) = position.y + card.from.height / 2

    fun pickUp(entry: PlanEntry, from: Rect, day: LocalDate?) {
        landing?.cancel()
        position = from.topLeft
        seat = from.topLeft
        lifted = Lifted(entry, from)
        over = day
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch { lift.animateTo(1f, Springs.bouncy()) }
    }

    fun dragBy(delta: Offset) {
        position += delta
        aim()
    }

    /** The nearest visible day wins, even while the finger is between two cards. */
    private fun aim() {
        val y = middle(lifted ?: return)
        val nearest =
            days.indices
                .filter { (days[it]?.height ?: 0f) > 0f }
                .minByOrNull {
                    val day = days[it]!!
                    maxOf(day.top - y, y - day.bottom, 0f)
                } ?: return
        val hit = vm.monday.plusDays(nearest.toLong())
        if (hit != over) {
            over = hit
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    /**
     * Scrolls as long as the card is within [edge] pixels of the top or bottom, faster the closer
     * it gets.
     */
    suspend fun scrollAtEdges(scroll: ScrollState, edge: Float) {
        while (lifted != null && currentCoroutineContext().isActive) {
            val y = middle(lifted!!)
            val speed =
                when {
                    y < root.top + edge -> -(root.top + edge - y) / edge
                    y > root.bottom - edge * 1.3f -> (y - root.bottom + edge * 1.3f) / edge
                    else -> 0f
                }
            if (speed != 0f && over != null) {
                scroll.scrollBy(speed.coerceIn(-1f, 1f) * 18f)
                aim()
            }
            delay(8)
        }
    }

    /** The row of [entry] in the list reports its place. */
    fun placed(entry: PlanEntry, at: Offset) {
        if (lifted?.entry?.id == entry.id) seat = at
    }

    /** Lands in its place on the day below, or glides back. */
    fun drop() {
        val card = lifted ?: return
        val target = over
        over = null
        if (
            target != null && (target.toString() != card.entry.date || card.entry.endDate != null)
        ) {
            vm.move(card.entry, target)
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        }
        landing = scope.launch {
            launch { lift.animateTo(0f, Springs.smooth()) }
            // The new row reports its place only once it has been laid out.
            withFrameNanos {}
            val start = position
            animate(0f, 1f, animationSpec = Springs.snappy()) { progress, _ ->
                position = lerp(start, seat, progress)
            }
            lifted = null
        }
    }
}

/** An entry in its place, which a long press lifts off. [day] is null for the whole week. */
@Composable
internal fun DraggableEntry(
    entry: PlanEntry,
    here: Boolean,
    day: LocalDate?,
    vm: PlanVm,
    drag: PlanDrag,
) {
    val visible =
        when {
            // Only a shadow stays behind while the card is in the air.
            drag.lifted?.entry?.id == entry.id -> if (here) 0.12f else 0f
            // Moved to another day: there it is already, so the shrinking gap stays empty.
            !here && vm.entries[entry.id] != null -> 0f
            else -> 1f
        }
    PlanRow(
        entry,
        here,
        visible,
        vm,
        onLift = { drag.pickUp(entry, it, day) },
        onDrag = drag::dragBy,
        onDrop = drag::drop,
        onPlaced = { if (here) drag.placed(entry, it) },
    )
}

@Composable
private fun PlanRow(
    entry: PlanEntry,
    here: Boolean,
    visible: Float,
    vm: PlanVm,
    onLift: (Rect) -> Unit,
    onDrag: (Offset) -> Unit,
    onDrop: () -> Unit,
    onPlaced: (Offset) -> Unit,
) {
    val nav = LocalNav.current
    val tray = LocalTray.current
    var rect by remember { mutableStateOf(Rect.Zero) }
    val anchor = remember { Anchor() }
    val lift by rememberUpdatedState(onLift)
    val dragBy by rememberUpdatedState(onDrag)
    val drop by rememberUpdatedState(onDrop)
    val pop = remember { Animatable(0.7f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, Springs.bouncy()) }
    Box(
        Modifier.padding(top = 10.dp)
            .onGloballyPositioned {
                rect = it.boundsInRoot()
                onPlaced(it.positionInRoot())
            }
            .graphicsLayer {
                alpha = visible * pop.value.coerceIn(0f, 1f)
                scaleX = pop.value
                scaleY = pop.value
            }
            .pointerInput(entry.id) {
                detectDragGesturesAfterLongPress({ lift(rect) }, { drop() }, { drop() }) {
                    change,
                    delta ->
                    change.consume()
                    dragBy(delta)
                }
            }
            .pressable(scale = 0.97f) {
                entry.recipe?.let { nav.go(it.route("plan${entry.id}")) }
            }
    ) {
        PlanCard(
            entry,
            Modifier.anchor(anchor)
                .then(pressIcon { tray.open(anchor.rect) { EntryTray(entry, vm) } }),
            // While an entry moves, the old day still shows its shrinking gap.
            source = here,
        )
    }
}

/** The card in the air, above everything else in the planner. */
@Composable
internal fun BoxScope.Carried(drag: PlanDrag) {
    val card = drag.lifted ?: return
    val root = drag.root
    val at = drag.position
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.align(AbsoluteAlignment.TopLeft)
            .absoluteOffset {
                IntOffset((at.x - root.left).roundToInt(), (at.y - root.top).roundToInt())
            }
            .width(with(LocalDensity.current) { card.from.width.toDp() })
            .graphicsLayer {
                val scale = 1f + 0.05f * drag.lift.value
                scaleX = scale
                scaleY = scale
                rotationZ = -2.2f * drag.lift.value
            }
            .floating(shape, 1.6f)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, shape)
    ) {
        PlanCard(card.entry, null)
    }
}
