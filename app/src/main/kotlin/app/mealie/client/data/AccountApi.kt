package app.mealie.client.data

import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import okhttp3.FormBody
import okhttp3.Request

/** Signing in and staying signed in. `base` is a server the app may not be signed in to yet. */
interface AccountApi : DirectApi {
    suspend fun probe(base: String): AppInfo =
        net.parse(net.execute(Request.Builder().url(net.url("app/about", base = base)).build()))

    suspend fun login(base: String, user: String, password: String): String {
        val form =
            FormBody.Builder()
                .add("username", user)
                .add("password", password)
                .add("remember_me", "true")
                .build()
        val answer =
            net.execute(
                Request.Builder().url(net.url("auth/token", base = base)).post(form).build()
            )
        return net.parse<AuthToken>(answer).accessToken
    }

    /** Calls that need no account: signing up, forgotten password. */
    suspend fun open(base: String, path: String, body: JsonObject): String =
        net.execute(Request.Builder().url(net.url(path, base = base)).post(body.toBody()).build())

    suspend fun oidcConfig(base: String): OidcConfig =
        net.parse(
            net.execute(
                Request.Builder().url(net.url("auth/oauth/native/config", base = base)).build()
            )
        )

    suspend fun oidcToken(
        base: String,
        code: String,
        verifier: String,
        redirect: String,
        nonce: String,
    ): String {
        val body =
            json(
                "code" to code,
                "code_verifier" to verifier,
                "redirect_uri" to redirect,
                "nonce" to nonce,
            )
        return net.parse<AuthToken>(open(base, "auth/oauth/native/token", body)).accessToken
    }

    suspend fun self(base: String? = null, token: String? = null): User {
        val request = Request.Builder().url(net.url("users/self", base = base))
        if (token != null) request.header("Authorization", "Bearer $token")
        return net.parse(net.execute(request.build()))
    }

    /**
     * Double check after a 401: the token only counts as invalid if Mealie itself refuses it twice.
     * Answers of a reverse proxy, network errors and a restarting server do not count.
     */
    suspend fun isRejected(): Boolean {
        repeat(2) { round ->
            if (round > 0) delay(1500)
            val request = Request.Builder().url(net.url("users/self")).build()
            if (!net.isDenied(request)) return false
        }
        return true
    }

    suspend fun refreshSession(): String =
        net.parse<AuthToken>(net.send("POST", "auth/refresh")).accessToken

    /** A token valid for years, so that people stay signed in on their phone. */
    suspend fun createLongLivedToken(base: String, token: String, name: String): DeviceToken =
        net.parse(
            net.execute(
                Request.Builder()
                    .url(net.url("users/api-tokens", base = base))
                    .header("Authorization", "Bearer $token")
                    .post(json("name" to name).toBody())
                    .build()
            )
        )

    /** Removes the device token from the server when signing out. */
    suspend fun revokeToken(base: String, token: String, id: Int) {
        net.execute(
            Request.Builder()
                .url(net.url("users/api-tokens/$id", base = base))
                .header("Authorization", "Bearer $token")
                .header(MealieHttp.PROBE, "1")
                .delete()
                .build()
        )
    }
}
