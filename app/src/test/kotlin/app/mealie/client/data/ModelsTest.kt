package app.mealie.client.data

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ModelsTest {
    private val before = Locale.getDefault()

    @Before fun english() = Locale.setDefault(Locale.ENGLISH)

    @After fun reset() = Locale.setDefault(before)

    /** Newer servers add fields and values; an old app must still open its lists. */
    @Test
    fun `survives unknown fields and values from newer servers`() {
        val entry =
            MealieJson.decodeFromString<PlanEntry>(
                """{"id": 1, "date": "2026-12-24", "entryType": "brunch", "title": null, "new": {}}"""
            )
        assertEquals(PlanEntry(id = 1, date = "2026-12-24", entryType = MealType.Dinner), entry)
    }

    @Test
    fun `a shopping item shows its amount only where it says something`() {
        fun item(quantity: Double, food: Food? = null, unit: MUnit? = null, note: String? = null) =
            ShoppingItem("1", "l", quantity, unit, food, note).run { title to detail }
        val onion = Food(name = "Onion", pluralName = "Onions")
        val gram = MUnit(name = "gram", abbreviation = "g", useAbbreviation = true)
        assertEquals("Onion" to "", item(1.0, onion))
        assertEquals("Onions" to "3 · red", item(3.0, onion, note = "red"))
        assertEquals("Onions" to "500 g", item(500.0, onion, gram))
        assertEquals("Milk" to "", item(0.0, note = "Milk"))
    }
}
