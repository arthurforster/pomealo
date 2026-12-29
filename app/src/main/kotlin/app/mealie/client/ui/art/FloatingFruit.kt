package app.mealie.client.ui.art

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.lerp
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Place of a fruit: centre and size as a share of the area, once for each step of signing in. The
 * size is a share of the width. [rolls] if it is round enough to roll.
 */
private class Spot(
    val fruit: Fruit,
    val rolls: Boolean,
    val tilt: Float,
    val x: Float,
    val y: Float,
    val size: Float,
    val nextX: Float,
    val nextY: Float,
    val nextSize: Float,
)

/** From back to front. */
private fun spots() =
    listOf(
        Spot(Fruit.Tomato, true, 8f, 0.7f, 0.07f, 0.27f, 0.44f, 0.075f, 0.3f),
        Spot(Fruit.Blueberry, true, -10f, 0.11f, 0.37f, 0.19f, 0.93f, 0.33f, 0.22f),
        Spot(Fruit.Avocado, false, 16f, 0.86f, 0.215f, 0.5f, 0.14f, 0.22f, 0.56f),
        Spot(Fruit.Pomelo, true, -8f, 0.27f, 0.155f, 0.6f, 0.82f, 0.13f, 0.5f),
        Spot(Fruit.Lemon, false, -24f, 0.585f, 0.368f, 0.28f, 0.54f, 0.32f, 0.25f),
        Spot(Fruit.Strawberry, false, 14f, 0.345f, 0.318f, 0.17f, 0.27f, 0.385f, 0.18f),
    )

/**
 * Floating fruit and vegetables. They sway by themselves, can be grabbed, pushed and thrown, and
 * splash when tapped. When [step] changes from 0 to 1 they spring into a new arrangement.
 */
@Composable
fun FloatingFruit(step: Float, modifier: Modifier) {
    val spots = remember { spots() }
    val physics = remember { FruitPhysics(spots.size) }
    val haptics = LocalHapticFeedback.current
    val order = remember { Animatable(step) }
    val open = remember { Animatable(0f) }
    var frame by remember { mutableLongStateOf(0L) }
    val clock = remember { floatArrayOf(0f) }

    LaunchedEffect(step) { order.animateTo(step, Springs.bouncy()) }
    LaunchedEffect(Unit) { open.animateTo(1f, Springs.bouncy()) }
    LaunchedEffect(Unit) {
        // With animations turned off in the system the fruit stays calm but still answers the
        // finger.
        val calm = coroutineContext[MotionDurationScale]?.scaleFactor == 0f
        var last = 0L
        var nextFidget = 2.6f
        var quietUntil = 0f
        while (true) withInfiniteAnimationFrameNanos { now ->
            val passed = if (last == 0L) 0f else (now - last) / 1e9f
            last = now
            if (!calm) clock[0] += passed.coerceAtMost(0.05f)
            if (clock[0] > nextFidget) {
                physics.fidget()
                nextFidget = clock[0] + 2.8f + Random.nextFloat() * 2.6f
            }
            val hit = physics.advance(passed)
            if (hit > 260f && now / 1e9f > quietUntil && physics.bodies.any { it.held }) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                quietUntil = now / 1e9f + 0.12f
            }
            frame = now
        }
    }

    Canvas(modifier.pointerInput(Unit) { grabFruit(physics, spots, haptics) }) {
        frame // Reading is enough: every new step of the simulation redraws without recomposing.
        spots.forEachIndexed { i, spot ->
            drawFruit(i, spot, physics.bodies[i], clock[0], order.value, open.value)
        }
        drawDrops(physics, spots)
    }
}

/** Lets the finger drag a fruit around; without movement it counts as a poke. */
private suspend fun PointerInputScope.grabFruit(
    physics: FruitPhysics,
    spots: List<Spot>,
    haptics: HapticFeedback,
) = awaitEachGesture {
    val down = awaitFirstDown()
    fun dp(p: Offset) = p / density
    val start = dp(down.position)
    val index = physics.at(start.x, start.y) ?: return@awaitEachGesture
    val body = physics.bodies[index]
    val grip = Offset(body.x - start.x, body.y - start.y)
    body.fingerX = body.x
    body.fingerY = body.y
    body.held = true
    haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
    var moved = false
    var lifted = false
    try {
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            val at = dp(change.position)
            if ((at - start).getDistance() > viewConfiguration.touchSlop / density) moved = true
            if (moved) {
                body.fingerX = at.x + grip.x
                body.fingerY = at.y + grip.y
            }
            if (!change.pressed) {
                lifted = true
                break
            }
            if (change.positionChange() != Offset.Zero) change.consume()
        }
    } finally {
        body.held = false
    }
    if (lifted && !moved) {
        physics.poke(index, start.x, start.y, spots[index].rolls)
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }
}

/**
 * Moves the place of the fruit along and draws it there. [order] is the way from the first
 * arrangement to the second, [open] the entrance.
 */
private fun DrawScope.drawFruit(
    index: Int,
    spot: Spot,
    body: FruitPhysics.Body,
    time: Float,
    order: Float,
    open: Float,
) {
    val width = size.width / density
    val height = size.height / density
    // Two oscillations with an odd ratio: the motion never visibly repeats.
    val phase = index * 1.9f
    body.homeX =
        lerp(spot.x, spot.nextX, order) * width +
            sin(time * 0.62f + phase) * 8f +
            sin(time * 0.27f + phase * 2f) * 4f
    body.homeY =
        lerp(spot.y, spot.nextY, order) * height +
            sin(time * 0.81f + phase * 1.4f) * 7f +
            sin(time * 0.35f + phase) * 4f
    val breath = 1f + sin(time * 1.15f + phase) * 0.012f
    val grown =
        lerp(spot.size, spot.nextSize, order) * width * (open - index * 0.02f).coerceAtLeast(0f)
    body.radius = grown / 2f
    // While they rearrange, they tumble along a little.
    val tumble = sin(order * PI.toFloat()) * (if (index % 2 == 0) 16f else -16f)
    val tilt = spot.tilt + sin(time * 0.7f + index) * 4f + tumble + body.angle
    if (grown > 1f)
        with(spot.fruit) {
            draw(Offset(body.x, body.y) * density, grown * breath * density, tilt, body.squash)
        }
}

private fun DrawScope.drawDrops(physics: FruitPhysics, spots: List<Spot>) =
    physics.drops.forEach { drop ->
        val left = 1f - drop.age / FruitPhysics.DROP_LIFE
        drawCircle(
            spots[drop.body].fruit.tint,
            drop.radius.dp.toPx() * (0.4f + 0.6f * left),
            Offset(drop.x, drop.y) * density,
            alpha = left.coerceIn(0f, 1f),
        )
    }
