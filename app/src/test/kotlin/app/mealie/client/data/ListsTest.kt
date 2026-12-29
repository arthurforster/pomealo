package app.mealie.client.data

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class ListsTest {
    private val before = Locale.getDefault()

    private fun commaIn(tag: String): String {
        Locale.setDefault(Locale.forLanguageTag(tag))
        return comma
    }

    @After fun reset() = Locale.setDefault(before)

    @Test
    fun `splits a shopping line at commas but not inside a number`() {
        assertEquals(listOf("500 g Mehl", "2 Zitronen"), shoppingLines("500 g Mehl, 2 Zitronen"))
        assertEquals(listOf("1,5 l Milch", "Brot"), shoppingLines("1,5 l Milch\nBrot"))
        assertEquals(listOf("Mehl", "Milch"), shoppingLines("Mehl,Milch,"))
        assertEquals(listOf("牛乳", "卵2個"), shoppingLines("牛乳、卵2個"))
        assertEquals(listOf("حليب", "خبز"), shoppingLines("حليب، خبز"))
    }

    @Test
    fun `separates names with the comma of the language`() {
        assertEquals(", ", commaIn("de"))
        assertEquals("、", commaIn("ja"))
        assertEquals("، ", commaIn("ar"))
    }
}
