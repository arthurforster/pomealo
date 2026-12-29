package app.mealie.client.ui.screens

import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.layout.size
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.StaySignedIn
import app.mealie.client.data.attempt
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.launch

/**
 * Signing in through the identity provider (OIDC with PKCE) in the system browser, Mealie 3.23+.
 */
object Oidc {
    const val SCHEME = "mealieapp"
    private const val REDIRECT = "$SCHEME://oauth"
    private val random = SecureRandom()

    private fun token() = base64(ByteArray(48).also(random::nextBytes))

    private fun base64(bytes: ByteArray) =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    suspend fun authUrl(app: MealieApp, base: String): Uri {
        val config = app.api.oidcConfig(base)
        val state = token()
        val verifier = token()
        val nonce = token()
        app.session.pendingOidc = listOf(base, state, verifier, nonce).joinToString("\n")
        return Uri.parse(config.endpoint)
            .buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", config.client)
            .appendQueryParameter("redirect_uri", REDIRECT)
            .appendQueryParameter("scope", config.scope)
            .appendQueryParameter("state", state)
            .appendQueryParameter("nonce", nonce)
            .appendQueryParameter(
                "code_challenge",
                base64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray())),
            )
            .appendQueryParameter("code_challenge_method", "S256")
            .build()
    }

    /** Called with the address the browser returns to the app. */
    fun finish(app: MealieApp, uri: Uri) {
        val (base, state, verifier, nonce) =
            app.session.pendingOidc?.split("\n")?.takeIf { it.size == 4 } ?: return
        app.session.pendingOidc = null
        val code = uri.getQueryParameter("code")
        if (code == null || uri.getQueryParameter("state") != state) {
            app.store.say(R.string.login_canceled)
            return
        }
        app.scope.launch {
            attempt {
                    app.finishLogin(base, app.api.oidcToken(base, code, verifier, REDIRECT, nonce))
                }
                .onFailure(app.store::fail)
        }
    }
}

/** Trades the short-lived login for a long-lived device token. */
suspend fun MealieApp.finishLogin(base: String, token: String) {
    api.self(base, token)
    val device = attempt {
        api.createLongLivedToken(base, token, StaySignedIn.deviceName())
    }
        .getOrNull()
    session.signIn(base, device?.token ?: token, device?.id)
}
