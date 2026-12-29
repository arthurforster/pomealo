package app.mealie.client.data

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

/** Adds the language and, for the user's own server only, the token to every request. */
class SessionInterceptor(private val session: SessionStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val builder =
            request
                .newBuilder()
                .header("Accept-Language", Language.forServer())
                .removeHeader(MealieHttp.PROBE)
        val token = session.token
        if (
            token != null &&
                request.header("Authorization") == null &&
                request.url.isOn(session.baseUrl)
        )
            builder.header("Authorization", "Bearer $token")
        return chain.proceed(builder.build())
    }
}

/** Recipes may link pictures anywhere on the web; the token must never go there. */
internal fun HttpUrl.isOn(server: String?): Boolean {
    val own = server?.toHttpUrlOrNull() ?: return false
    return scheme == own.scheme && host == own.host && port == own.port
}
