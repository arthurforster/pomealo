package app.mealie.client.data

import androidx.annotation.StringRes
import app.mealie.client.R

enum class Sort(@param:StringRes val label: Int, val field: String, val direction: String) {
    Newest(R.string.sort_newest, "created_at", "desc"),
    Name(R.string.sort_name, "name", "asc"),
    Rating(R.string.sort_rating, "rating", "desc"),
    LastMade(R.string.sort_last_made, "last_made", "desc"),
    Random(R.string.sort_random, "random", "asc"),
}

data class RecipeQuery(
    val search: String = "",
    val categories: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val cookbook: String? = null,
    val favoritesOf: Set<String>? = null,
    val maxMinutes: Int? = null,
    val minRating: Int? = null,
    val sort: Sort = Sort.Newest,
    val seed: String = "0",
    /** A finished filter in Mealie's own notation, see [Rules]. */
    val where: String? = null,
) {
    val activeFilters: Int
        get() = categories.size + tags.size + listOfNotNull(maxMinutes, minRating, favoritesOf).size

    /** Everything that is not a query parameter of its own, as one filter for Mealie. */
    fun filter(): String? {
        val conditions = buildList {
            if (!where.isNullOrBlank()) add(if (" OR " in where.uppercase()) "($where)" else where)
            if (maxMinutes != null) add("total_time_seconds <= ${maxMinutes * 60}")
            if (minRating != null) add("rating >= $minRating")
            if (favoritesOf != null) add(favorites(favoritesOf))
        }
        return conditions.joinToString(" AND ").ifEmpty { null }
    }

    /** Without any favorites nothing may match, so this asks for a slug no recipe has. */
    private fun favorites(ids: Set<String>) =
        if (ids.isEmpty()) """slug = "-"""" else ids.joinToString(",", "id IN [", "]") { "\"$it\"" }
}
