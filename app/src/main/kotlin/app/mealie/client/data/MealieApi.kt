package app.mealie.client.data

import okhttp3.OkHttpClient

/**
 * Everything the app asks a Mealie server for. The calls are grouped by topic into interfaces, each
 * in its own file ending in `Api.kt`; all of them go through [net]. `tools/check_api.py` reads the
 * paths from the code, so write them as plain text right at the call.
 */
class MealieApi(private val session: SessionStore) :
    AccountApi, RecipeApi, ImportApi, AiApi, PlanApi, ShoppingApi {
    override val net = MealieHttp(session)

    /** Also loads the pictures. */
    val http: OkHttpClient
        get() = net.client

    var onUnauthorized: () -> Unit by net::onUnauthorized

    enum class ImageSize(val file: String) {
        Tiny("tiny-original.webp"),
        Card("min-original.webp"),
        Full("original.webp"),
    }

    fun image(recipeId: String, version: String?, size: ImageSize): String? {
        val base = session.baseUrl ?: return null
        if (version.isNullOrBlank()) return null
        return "$base/api/media/recipes/$recipeId/images/${size.file}?v=$version"
    }
}
