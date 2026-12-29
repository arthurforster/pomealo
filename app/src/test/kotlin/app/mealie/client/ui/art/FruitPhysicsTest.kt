package app.mealie.client.ui.art

import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FruitPhysicsTest {
    private fun two() =
        FruitPhysics(2, Random(1)).apply {
            bodies[0].apply {
                homeX = 100f
                homeY = 100f
                radius = 50f
            }
            bodies[1].apply {
                homeX = 300f
                homeY = 100f
                radius = 50f
            }
        }

    private fun FruitPhysics.run(seconds: Float, frame: Float = 1f / 120f) =
        repeat((seconds / frame).toInt()) { advance(frame) }

    @Test
    fun `thrown fruit returns to its place`() {
        val p = two()
        p.bodies[0].apply {
            vx = -900f
            vy = 1200f
        }
        p.run(0.2f)
        assertTrue(abs(p.bodies[0].dx) > 20f)
        p.run(4f)
        assertEquals(0f, p.bodies[0].dx, 0.5f)
        assertEquals(0f, p.bodies[0].dy, 0.5f)
    }

    @Test
    fun `held fruit follows the finger and pushes the other away`() {
        val p = two()
        p.bodies[0].apply {
            held = true
            fingerX = 260f
            fingerY = 100f
        }
        p.run(1.5f)
        assertEquals(260f, p.bodies[0].x, 2f)
        assertTrue("was not pushed: ${p.bodies[1].dx}", p.bodies[1].dx > 15f)
    }

    @Test
    fun `everything stands still at rest, even with places close together`() {
        val p = two()
        p.bodies[1].homeX = 150f
        p.run(2f)
        assertTrue(p.bodies.all { it.dx == 0f && it.dy == 0f })
    }

    @Test
    fun `a tap splashes and round fruit rolls around exactly once`() {
        val p = two()
        p.poke(0, 90f, 90f, rolls = true)
        assertTrue(p.drops.isNotEmpty())
        p.run(5f)
        assertTrue(p.drops.isEmpty())
        assertEquals(360f, abs(p.bodies[0].angle), 1f)
        assertEquals(0f, p.bodies[0].squash, 0.01f)
    }

    @Test
    fun `hits the topmost fruit or none`() {
        val p = two()
        assertEquals(1, p.at(290f, 110f))
        assertNull(p.at(200f, 300f))
    }

    @Test
    fun `stays stable after long breaks and wild shaking`() {
        val p = two()
        val b = p.bodies[0].apply { held = true }
        repeat(600) { i ->
            b.fingerX = if (i % 2 == 0) -400f else 900f
            b.fingerY = if (i % 3 == 0) 1200f else -200f
            p.advance(if (i % 50 == 0) 5f else 0.05f)
        }
        b.held = false
        p.run(6f)
        assertTrue(p.bodies.all { it.x.isFinite() && abs(it.dx) < 1f && abs(it.angle).isFinite() })
    }
}
