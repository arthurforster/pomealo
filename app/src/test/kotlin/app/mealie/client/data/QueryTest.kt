package app.mealie.client.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueryTest {
    @Test
    fun `joins all conditions into one filter`() {
        assertNull(RecipeQuery().filter())
        assertNull(RecipeQuery(where = " ").filter())
        assertEquals(
            """total_time_seconds <= 1800 AND rating >= 4 AND id IN ["a","b"]""",
            RecipeQuery(maxMinutes = 30, minRating = 4, favoritesOf = setOf("a", "b")).filter(),
        )
    }

    @Test
    fun `a filter with OR is wrapped so that other conditions still apply`() {
        val either = """rating = "5" or tags.id IN ["a"]"""
        assertEquals(
            "($either) AND rating >= 3",
            RecipeQuery(where = either, minRating = 3).filter(),
        )
    }

    /** Without a condition of its own, "only favorites" would show every recipe. */
    @Test
    fun `no favorites means no recipes`() {
        assertEquals("""slug = "-"""", RecipeQuery(favoritesOf = emptySet()).filter())
    }
}
