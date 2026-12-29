package app.mealie.client.data

import android.os.Build
import java.util.Base64
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Keeps people signed in for good. Mealie issues device tokens for five years; the app renews its
 * own every year. If signing in only got a short-lived token, a device token is fetched here.
 */
class StaySignedIn(private val api: MealieApi, private val session: SessionStore) {
    private val lock = Mutex()

    suspend fun check(now: Long = System.currentTimeMillis() / 1000) = lock.withLock {
        val base = session.baseUrl ?: return@withLock
        val token = session.token ?: return@withLock
        val info = TokenInfo.read(token) ?: return@withLock
        if (info.device && info.expires - now > FOUR_YEARS) return@withLock
        attempt { api.createLongLivedToken(base, token, deviceName()) }
            .onSuccess { replace(base, token, info, it) }
            .onFailure { if (!info.device) refresh(base, token) }
    }

    /** The new token has to prove that it works before it replaces the old one. */
    private suspend fun replace(base: String, old: String, oldInfo: TokenInfo, new: DeviceToken) {
        val oldId = session.tokenId
        val works = attempt { api.self(base, new.token) }.isSuccess
        if (!works || session.token != old) return
        session.signIn(base, new.token, new.id)
        if (oldInfo.device && oldId != null) attempt { api.revokeToken(base, new.token, oldId) }
    }

    private suspend fun refresh(base: String, old: String) {
        attempt { api.refreshSession() }
            .onSuccess { if (session.token == old) session.signIn(base, it, null) }
    }

    companion object {
        const val FOUR_YEARS = 4L * 365 * 24 * 3600

        fun deviceName() = "Pomealo (${Build.MODEL})"
    }
}

/** What a token says about itself. [expires] is in seconds since 1970. */
internal data class TokenInfo(val expires: Long, val device: Boolean) {
    companion object {
        /** Null if [jwt] is not a token of Mealie. */
        fun read(jwt: String): TokenInfo? = runCatching {
            val payload = String(Base64.getUrlDecoder().decode(jwt.split('.')[1]))
            val claims = MealieJson.parseToJsonElement(payload).jsonObject
            TokenInfo(
                expires = claims["exp"]!!.jsonPrimitive.longOrNull!!,
                device = claims["long_token"]?.jsonPrimitive?.booleanOrNull == true,
            )
        }
            .getOrNull()
    }
}
