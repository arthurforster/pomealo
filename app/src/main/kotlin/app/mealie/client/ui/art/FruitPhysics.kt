package app.mealie.client.ui.art

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Motion of the floating fruit: each one hangs on a soft spring at its place, follows the finger
 * and nudges the others aside. All lengths in dp and times in seconds, so that it feels the same on
 * every screen. Knows nothing about the interface, which makes it testable.
 */
class FruitPhysics(count: Int, private val random: Random = Random.Default) {
    class Body {
        var homeX = 0f
        var homeY = 0f
        var radius = 0f

        /** Distance from its own place. */
        var dx = 0f
        var dy = 0f
        var vx = 0f
        var vy = 0f
        var angle = 0f
        var spin = 0f

        /** Target of the rotation, grows by 360 degrees with every full roll. */
        var turn = 0f

        /** Above 0 means wide and flat, below 0 narrow and tall. */
        var squash = 0f
        var squashSpeed = 0f
        var held = false
        var fingerX = 0f
        var fingerY = 0f
        val x
            get() = homeX + dx

        val y
            get() = homeY + dy
    }

    class Drop(
        val body: Int,
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        val radius: Float,
    ) {
        var age = 0f
    }

    val bodies = List(count) { Body() }
    val drops = ArrayList<Drop>()

    /** Moves on by [seconds] and reports the hardest collision in dp per second. */
    fun advance(seconds: Float): Float {
        // After a pause do not catch up, just carry on.
        val total = seconds.coerceIn(0f, 0.05f)
        val steps = (total / STEP).toInt() + 1
        var hit = 0f
        repeat(steps) { hit = maxOf(hit, step(total / steps)) }
        moveDrops(total)
        return hit
    }

    private fun moveDrops(seconds: Float) {
        drops.forEach { drop ->
            drop.age += seconds
            drop.vy += GRAVITY * seconds
            drop.x += drop.vx * seconds
            drop.y += drop.vy * seconds
        }
        drops.removeAll { it.age > DROP_LIFE }
    }

    private fun step(dt: Float): Float {
        val hit = collide(dt)
        for (b in bodies) {
            if (b.held) {
                b.vx += spring(b.fingerX - b.homeX - b.dx, b.vx, HOLD, 0.8f) * dt
                b.vy += spring(b.fingerY - b.homeY - b.dy, b.vy, HOLD, 0.8f) * dt
            } else {
                b.vx += spring(-b.dx, b.vx, HOME, 0.36f) * dt
                b.vy += spring(-b.dy, b.vy, HOME, 0.36f) * dt
            }
            b.dx += b.vx * dt
            b.dy += b.vy * dt
            // Flying sideways fast makes it lean into the curve a little.
            val lean = (b.vx * 0.035f).coerceIn(-24f, 24f)
            b.spin += spring(b.turn + lean - b.angle, b.spin, 42f, 0.5f) * dt
            b.angle += b.spin * dt
            b.squashSpeed +=
                spring((if (b.held) 0.05f else 0f) - b.squash, b.squashSpeed, 340f, 0.24f) * dt
            b.squash = (b.squash + b.squashSpeed * dt).coerceIn(-0.22f, 0.22f)
        }
        return hit
    }

    /** Pushes overlapping fruit apart, small ones more than big ones and held ones not at all. */
    private fun collide(dt: Float): Float {
        var strongest = 0f
        for (i in bodies.indices) for (j in i + 1 until bodies.size) {
            val a = bodies[i]
            val b = bodies[j]
            val nx = b.x - a.x
            val ny = b.y - a.y
            val distance = hypot(nx, ny).coerceAtLeast(0.01f)
            // Fruit whose places are already close together must not push each other away there.
            val apart =
                min(
                    (a.radius + b.radius) * TOUCH,
                    hypot(b.homeX - a.homeX, b.homeY - a.homeY) * 0.97f,
                )
            val overlap = apart - distance
            if (overlap <= 0f) continue
            val ux = nx / distance
            val uy = ny / distance
            val closing = (a.vx - b.vx) * ux + (a.vy - b.vy) * uy
            val push = (PUSH * overlap + 9f * closing.coerceAtLeast(0f)) * dt
            val massA = if (a.held) Float.MAX_VALUE else a.radius * a.radius
            val massB = if (b.held) Float.MAX_VALUE else b.radius * b.radius
            val shareA =
                (massB / (massA + massB)).takeIf { it.isFinite() } ?: if (a.held) 0f else 1f
            val roll = ((a.vx - b.vx) * -uy + (a.vy - b.vy) * ux) * 2f * dt
            a.vx -= ux * push * shareA * 2f
            a.vy -= uy * push * shareA * 2f
            a.spin += roll * shareA
            b.vx += ux * push * (1f - shareA) * 2f
            b.vy += uy * push * (1f - shareA) * 2f
            b.spin += roll * (1f - shareA)
            strongest = maxOf(strongest, closing)
        }
        return strongest
    }

    /** The topmost fruit under the finger. */
    fun at(x: Float, y: Float): Int? =
        bodies.indices.lastOrNull {
            hypot(bodies[it].x - x, bodies[it].y - y) < maxOf(bodies[it].radius, 26f)
        }

    /**
     * A tap: the fruit squashes, hops away from the finger and splashes. Round ones roll over once.
     */
    fun poke(index: Int, x: Float, y: Float, rolls: Boolean) {
        val b = bodies[index]
        val side = if (x > b.x) -1f else 1f
        b.squashSpeed += 3.4f
        b.vx += side * 130f
        b.vy -= 210f
        if (rolls) b.turn += 360f * side else b.spin += 260f * side
        repeat(11) {
            val direction = -PI.toFloat() / 2 + (random.nextFloat() - 0.5f) * 2.6f
            val speed = 130f + random.nextFloat() * 230f
            drops +=
                Drop(
                    index,
                    x,
                    y,
                    cos(direction) * speed,
                    sin(direction) * speed,
                    1.6f + random.nextFloat() * 3.2f,
                )
        }
    }

    /** A small sign of life in between: one fruit briefly wobbles on its own. */
    fun fidget() {
        val b = bodies.filterNot { it.held }.randomOrNull(random) ?: return
        val side = if (random.nextBoolean()) 1f else -1f
        b.squashSpeed += 1.3f
        b.vy -= 55f
        b.vx += side * 22f
        b.spin += side * 95f
    }

    /** Acceleration of a damped spring that still has [way] to go. */
    private fun spring(way: Float, speed: Float, stiffness: Float, damping: Float) =
        stiffness * way - 2f * damping * sqrt(stiffness) * speed

    companion object {
        /** How long a drop lives, in seconds. */
        const val DROP_LIFE = 0.75f

        /** Longest step of the simulation, which keeps it independent of the frame rate. */
        private const val STEP = 1f / 240f

        // Stiffness of the springs to the own place, to the finger, and between two fruits.
        private const val HOME = 52f
        private const val HOLD = 620f
        private const val PUSH = 420f

        /** Share of the radius at which two fruits touch; the drawings do not fill their circle. */
        private const val TOUCH = 0.86f
        private const val GRAVITY = 900f
    }
}
