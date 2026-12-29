package app.mealie.client.data

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuantitiesTest {
    private val before = Locale.getDefault()

    private fun <T> speaking(tag: String, run: () -> T): T {
        Locale.setDefault(Locale.forLanguageTag(tag))
        return run()
    }

    @After fun reset() = Locale.setDefault(before)

    @Test
    fun `writes numbers as usual in the app's language`() {
        assertEquals("2,5", speaking("de") { Quantities.number(2.5, 1) })
        assertEquals("2.5", speaking("en") { Quantities.number(2.5, 1) })
        assertEquals("1250", speaking("de") { Quantities.number(1250.0, 0) })
    }

    @Test
    fun `writes amounts as fractions where that is usual`() =
        speaking("en") {
            assertEquals("½", Quantities.format(0.5))
            assertEquals("1½", Quantities.format(1.5))
            assertEquals("1.5", Quantities.format(1.5, fraction = false))
            assertEquals("", Quantities.format(0.0))
        }

    @Test
    fun `reads typed numbers with comma, point and other digits`() {
        assertEquals(1.5, Quantities.parse(" 1,5 ")!!, 0.0)
        assertEquals(1.5, Quantities.parse("1.5")!!, 0.0)
        assertEquals(12.5, Quantities.parse("١٢٫٥")!!, 0.0)
        assertEquals(20.0, Quantities.parse("२०")!!, 0.0)
        assertNull(Quantities.parse("etwas"))
    }
}
