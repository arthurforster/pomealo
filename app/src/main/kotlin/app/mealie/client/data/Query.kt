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
    /** Fertiger Filter in der Schreibweise von Mealie. */
    val where: String? = null,
) {
    val activeFilters: Int
        get() =
            categories.size +
                tags.size +
                (if (maxMinutes != null) 1 else 0) +
                (if (minRating != null) 1 else 0) +
                (if (favoritesOf != null) 1 else 0)

    fun filter(): String? = buildList {
        where
            ?.takeIf { it.isNotBlank() }
            ?.let { add(if (" OR " in it.uppercase()) "($it)" else it) }
        maxMinutes?.let { add("total_time_seconds <= ${it * 60}") }
        minRating?.let { add("rating >= $it") }
        favoritesOf?.let { ids ->
            if (ids.isEmpty()) add("""slug = "-"""")
            else add("id IN [${ids.joinToString(",") { "\"$it\"" }}]")
        }
    }
        .takeIf { it.isNotEmpty() }
        ?.joinToString(" AND ")
}
