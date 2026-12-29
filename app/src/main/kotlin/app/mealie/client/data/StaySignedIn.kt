package app.mealie.client.data

import android.os.Build
import android.util.Base64
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Hält die Anmeldung dauerhaft gültig. Mealie stellt Geräte-Tokens für fünf Jahre aus; die App
 * erneuert ihren jedes Jahr. Konnte beim Anmelden nur ein kurzlebiger Token geholt werden, wird das
 * hier nachgeholt.
 */
class StaySignedIn(private val api: MealieApi, private val session: SessionStore) {
    private val lock = Mutex()

    suspend fun check(now: Long = System.currentTimeMillis() / 1000) = lock.withLock {
        val base = session.baseUrl ?: return@withLock
        val token = session.token ?: return@withLock
        val info = read(token) ?: return@withLock
        val left = info.expires - now
        if (info.device && left > FOUR_YEARS) return@withLock
        val oldId = session.tokenId
        runCatching { api.createLongLivedToken(base, token, deviceName()) }
            .onSuccess { t ->
                // Erst der neue Token muss nachweislich funktionieren, dann ersetzt er den alten.
                if (runCatching { api.self(base, t.token) }.isSuccess && session.token == token) {
                    session.signIn(base, t.token, t.id)
                    if (info.device && oldId != null)
                        runCatching { api.revokeToken(base, t.token, oldId) }
                }
            }
            .onFailure {
                if (!info.device)
                    runCatching { api.refreshSession() }
                        .onSuccess { if (session.token == token) session.signIn(base, it, null) }
            }
    }

    private class Info(val expires: Long, val device: Boolean)

    private fun read(jwt: String): Info? = runCatching {
        val o =
            MealieJson.parseToJsonElement(
                    String(
                        Base64.decode(
                            jwt.split('.')[1],
                            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP,
                        )
                    )
                )
                .jsonObject
        Info(
            o["exp"]!!.jsonPrimitive.longOrNull!!,
            o["long_token"]?.jsonPrimitive?.booleanOrNull == true,
        )
    }
        .getOrNull()

    companion object {
        const val FOUR_YEARS = 4L * 365 * 24 * 3600

        fun deviceName() = "Pomealo (${Build.MODEL})"
    }
}
