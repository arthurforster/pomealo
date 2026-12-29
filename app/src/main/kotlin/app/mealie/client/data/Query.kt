package app.mealie.client.data

enum class Sort(val label: String, val field: String, val direction: String) {
    Newest("Neueste zuerst", "created_at", "desc"),
    Name("Alphabetisch", "name", "asc"),
    Rating("Beste Bewertung", "rating", "desc"),
    LastMade("Zuletzt gekocht", "last_made", "desc"),
    Random("Überrasch mich", "random", "asc"),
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
        get() = categories.size + tags.size + (if (maxMinutes != null) 1 else 0) + (if (minRating != null) 1 else 0) + (if (favoritesOf != null) 1 else 0)

    fun filter(): String? = buildList {
        where?.takeIf { it.isNotBlank() }?.let { add(if (" OR " in it.uppercase()) "($it)" else it) }
        maxMinutes?.let { add("total_time_seconds <= ${it * 60}") }
        minRating?.let { add("rating >= $it") }
        favoritesOf?.let { ids ->
            if (ids.isEmpty()) add("""slug = "-"""") else add("id IN [${ids.joinToString(",") { "\"$it\"" }}]")
        }
    }.takeIf { it.isNotEmpty() }?.joinToString(" AND ")
}
