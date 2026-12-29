package app.mealie.client.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FilterTest {
    private fun same(text: String) = assertEquals(text, Rules.parse(text)?.let(Rules::text))

    @Test
    fun `a filter survives reading and writing unchanged`() {
        same("""tags.id IN ["a","b"]""")
        same("""recipe_category.id CONTAINS ALL ["a"] AND rating >= "4"""")
        same("""(tags.id IN ["a"] OR tags.id NOT IN ["b"]) AND last_made IS NULL""")
        same("""last_made <= "${'$'}NOW-30d"""")
    }

    @Test
    fun `what can't be split is not touched`() {
        assertNull(Rules.parse("tags.id IN"))
        assertNull(Rules.parse("""tags.id IN ["a"] tags.id IN ["b"]"""))
        assertNull(Rules.parse("""name = "open"""))
        assertNull(Rules.parse("""tags.id IS EMPTY AND"""))
    }

    @Test
    fun `reads every part of a condition`() {
        assertEquals(
            listOf(
                Rule("tags.id", "NOT IN", listOf("a", "b"), list = true, left = "("),
                Rule(
                    "rating",
                    ">=",
                    listOf("4"),
                    list = false,
                    or = true,
                    right = ")",
                    quoted = false,
                ),
                Rule("last_made", "IS NOT", emptyList(), list = false, quoted = false),
            ),
            Rules.parse("""(tags.id not in ["a", "b"] or rating >= 4) and last_made is not null"""),
        )
    }

    @Test
    fun `a leftover parenthesis is dropped`() {
        val rules = Rules.parse("""(rating = "1" OR rating = "2")""")!!
        assertEquals("""rating = "1"""", Rules.text(rules.take(1)))
    }

    @Test
    fun `meal plan rules only apply to their day and meal`() {
        fun rule(day: String, type: String, filter: String) =
            json("day" to day, "entryType" to type, "queryFilterString" to filter)
        val rules =
            listOf(
                rule("monday", "unset", "A"),
                rule("unset", "dinner", "B"),
                rule("friday", "dinner", "C"),
                rule("unset", "unset", ""),
            )
        val monday = LocalDate.of(2026, 12, 28)
        assertEquals("(A) AND (B)", ruleFilter(rules, monday, MealType.Dinner))
        assertEquals("(A)", ruleFilter(rules, monday, MealType.Lunch))
        assertEquals("(B)", ruleFilter(rules, null, MealType.Dinner))
        assertNull(ruleFilter(rules, monday.plusDays(1), MealType.Lunch))
    }
}
