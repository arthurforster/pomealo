package app.mealie.client.data

import java.io.OutputStream
import java.time.Instant
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

/** Recipes, what people do with them, and what they are sorted by. */
interface RecipeApi : DirectApi {
    suspend fun recipes(query: RecipeQuery, page: Int, perPage: Int = 30): Page<RecipeSummary> {
        val q = buildList {
            add("page" to "$page")
            add("perPage" to "$perPage")
            if (query.search.isNotBlank()) add("search" to query.search.trim())
            else {
                add("orderBy" to query.sort.field)
                add("orderDirection" to query.sort.direction)
                add("orderByNullPosition" to "last")
                if (query.sort == Sort.Random) add("paginationSeed" to query.seed)
            }
            query.categories.forEach { add("categories" to it) }
            query.tags.forEach { add("tags" to it) }
            query.cookbook?.let { add("cookbook" to it) }
            query.filter()?.let { add("queryFilter" to it) }
        }
        return net.get("recipes", *q.toTypedArray())
    }

    suspend fun recipe(slug: String): Recipe = net.get("recipes/$slug")

    suspend fun recipeRaw(slug: String): JsonObject = net.get("recipes/$slug")

    suspend fun createRecipe(name: String): String =
        net.parse(net.send("POST", "recipes", json("name" to name)))

    suspend fun updateRecipe(slug: String, body: JsonObject): Recipe =
        net.parse(net.send("PUT", "recipes/$slug", body))

    suspend fun deleteRecipe(slug: String) {
        net.send("DELETE", "recipes/$slug")
    }

    suspend fun duplicateRecipe(slug: String, name: String): Recipe =
        net.parse(net.send("POST", "recipes/$slug/duplicate", json("name" to name)))

    suspend fun setLastMade(slug: String, timestamp: String) {
        net.send("PATCH", "recipes/$slug/last-made", json("timestamp" to timestamp))
    }

    suspend fun setImage(slug: String, image: Upload) {
        val extension = image.mime.substringAfter('/', "jpeg").replace("jpeg", "jpg")
        upload(
            "PUT",
            "recipes/$slug/image",
            "image",
            image.name,
            image.body(),
            "extension" to extension,
        )
    }

    suspend fun timelinePhoto(event: String, photo: Upload) {
        upload(
            "PUT",
            "recipes/timeline/events/$event/image",
            "image",
            photo.name,
            photo.body(),
            "extension" to "jpg",
        )
    }

    /** Creates a share link that expires in [days] days and returns its token. */
    suspend fun share(recipeId: String, days: Long): String {
        val expires = Instant.now().plusSeconds(days * 86400).toString()
        val link =
            call("POST", "shared/recipes", json("recipeId" to recipeId, "expiresAt" to expires))
        return (link as JsonObject).id
    }

    /** Mealie only hands out the archive through a share link, which is deleted right after. */
    suspend fun recipeZip(recipeId: String, to: OutputStream) {
        val token = share(recipeId, 1)
        try {
            download("recipes/shared/$token/zip", to)
        } finally {
            withContext(NonCancellable) { attempt { call("DELETE", "shared/recipes/$token") } }
        }
    }

    suspend fun suggestions(foods: List<String>, maxMissing: Int): List<SuggestionItem> =
        net.get<SuggestionResponse>(
                "recipes/suggestions",
                *foods.map { "foods" to it }.toTypedArray(),
                "limit" to "30",
                "maxMissingFoods" to "$maxMissing",
                "maxMissingTools" to "20",
                "includeSubstitutions" to "true",
            )
            .items

    suspend fun ratings(): List<UserRating> = net.get<UserRatings>("users/self/ratings").ratings

    suspend fun rate(userId: String, slug: String, rating: Double) {
        net.send(
            "POST",
            "users/$userId/ratings/$slug",
            json("rating" to rating, "isFavorite" to null),
        )
    }

    suspend fun favorite(userId: String, slug: String, on: Boolean) {
        net.send(if (on) "POST" else "DELETE", "users/$userId/favorites/$slug")
    }

    suspend fun comment(recipeId: String, text: String): Comment =
        net.parse(net.send("POST", "comments", json("recipeId" to recipeId, "text" to text)))

    suspend fun editComment(id: String, text: String): Comment =
        net.parse(net.send("PUT", "comments/$id", json("id" to id, "text" to text)))

    suspend fun deleteComment(id: String) {
        net.send("DELETE", "comments/$id")
    }

    suspend fun categories(): List<Organizer> =
        net.get<Page<Organizer>>("organizers/categories", *AllByName).items

    suspend fun tags(): List<Organizer> =
        net.get<Page<Organizer>>("organizers/tags", *AllByName).items

    /** [kind] is `categories`, `tags` or `tools`. */
    suspend fun createOrganizer(kind: String, name: String): JsonObject =
        net.parse(net.send("POST", "organizers/$kind", json("name" to name)))

    suspend fun organizersRaw(kind: String): List<JsonObject> =
        net.get<Page<JsonObject>>("organizers/$kind", "perPage" to "-1").items

    suspend fun cookbooks(): List<Cookbook> =
        net.get<Page<Cookbook>>(
                "households/cookbooks",
                "perPage" to "-1",
                "orderBy" to "position",
                "orderDirection" to "asc",
            )
            .items

    suspend fun foods(): List<Food> = net.get<Page<Food>>("foods", *AllByName).items

    suspend fun parseIngredients(lines: List<String>): List<JsonObject> =
        net.parse(
            net.send("POST", "parser/ingredients", json("parser" to "nlp", "ingredients" to lines))
        )

    suspend fun statistics(): Statistics = net.get("households/statistics")
}
