package app.mealie.client.data

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatTest {
    private val before = Locale.getDefault()

    private fun <T> speaking(tag: String, run: () -> T): T {
        Locale.setDefault(Locale.forLanguageTag(tag))
        return run()
    }

    @After fun reset() = Locale.setDefault(before)

    @Test
    fun `schreibt Zahlen wie in der Sprache der App`() {
        assertEquals("2,5", speaking("de") { Quantities.number(2.5, 1) })
        assertEquals("2.5", speaking("en") { Quantities.number(2.5, 1) })
        assertEquals("1250", speaking("de") { Quantities.number(1250.0, 0) })
    }

    @Test
    fun `Mengen als Brüche, wo es üblich ist`() =
        speaking("en") {
            assertEquals("½", Quantities.format(0.5))
            assertEquals("1½", Quantities.format(1.5))
            assertEquals("1.5", Quantities.format(1.5, fraction = false))
            assertEquals("", Quantities.format(0.0))
        }

    @Test
    fun `liest getippte Zahlen mit Komma, Punkt und anderen Ziffern`() {
        assertEquals(1.5, Quantities.parse(" 1,5 ")!!, 0.0)
        assertEquals(1.5, Quantities.parse("1.5")!!, 0.0)
        assertEquals(12.5, Quantities.parse("١٢٫٥")!!, 0.0)
        assertEquals(20.0, Quantities.parse("२०")!!, 0.0)
        assertNull(Quantities.parse("etwas"))
    }

    @Test
    fun `eine Einkaufszeile wird an Kommas geteilt, aber nicht mitten in einer Zahl`() {
        assertEquals(listOf("500 g Mehl", "2 Zitronen"), shoppingLines("500 g Mehl, 2 Zitronen"))
        assertEquals(listOf("1,5 l Milch", "Brot"), shoppingLines("1,5 l Milch\nBrot"))
        assertEquals(listOf("Mehl", "Milch"), shoppingLines("Mehl,Milch,"))
        assertEquals(listOf("牛乳", "卵2個"), shoppingLines("牛乳、卵2個"))
        assertEquals(listOf("حليب", "خبز"), shoppingLines("حليب، خبز"))
    }

    @Test
    fun `trennt Namen mit dem Komma der Sprache`() {
        assertEquals(", ", speaking("de") { comma })
        assertEquals("、", speaking("ja") { comma })
        assertEquals("، ", speaking("ar") { comma })
    }
}
