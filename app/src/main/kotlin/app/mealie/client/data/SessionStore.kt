package app.mealie.client.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.annotation.StringRes
import androidx.core.content.edit
import app.mealie.client.R
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode(@param:StringRes val label: Int) {
    System(R.string.theme_system),
    Light(R.string.theme_light),
    Dark(R.string.theme_dark),
}

/** Server-Adresse, Token (mit Android-Keystore verschlüsselt) und Einstellungen. */
class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    @Volatile
    var baseUrl: String? = prefs.getString("base", null)
        private set

    @Volatile
    var token: String? = prefs.getString("token", null)?.let(::unlock)
        private set

    var tokenId: Int? = prefs.getInt("tokenId", -1).takeIf { it >= 0 }
        private set

    private val _loggedIn = MutableStateFlow(baseUrl != null && token != null)
    val loggedIn: StateFlow<Boolean> = _loggedIn

    private val _theme =
        MutableStateFlow(ThemeMode.entries[prefs.getInt("theme", 0).coerceIn(0, 2)])
    val theme: StateFlow<ThemeMode> = _theme

    fun signIn(base: String, token: String, id: Int?) {
        baseUrl = base
        this.token = token
        tokenId = id
        // commit statt apply: Der Token soll auch dann auf der Platte sein, wenn der Prozess gleich
        // danach stirbt.
        prefs.edit(commit = true) {
            putString("base", base)
            putString("token", encrypt(token))
            putInt("tokenId", id ?: -1)
        }
        _loggedIn.value = true
    }

    fun signOut() {
        token = null
        tokenId = null
        prefs.edit {
            remove("token")
            remove("tokenId")
        }
        _loggedIn.value = false
    }

    fun setTheme(mode: ThemeMode) {
        _theme.value = mode
        prefs.edit { putInt("theme", mode.ordinal) }
    }

    private val _serverText = MutableStateFlow(prefs.getString("server", null).orEmpty())
    /**
     * Version des Servers, wie er sie nennt. Bleibt gespeichert, damit beim Start sofort das
     * Richtige erscheint.
     */
    val serverText: StateFlow<String> = _serverText
    val server
        get() = ServerVersion.parse(_serverText.value)

    fun setServer(version: String) {
        _serverText.value = version
        prefs.edit { putString("server", version) }
    }

    var lastShoppingList: String?
        get() = prefs.getString("list", null)
        set(v) = prefs.edit { putString("list", v) }

    /** Erster Tag der Woche, 0 ist Sonntag. */
    var weekStart: Int
        get() = prefs.getInt("week", 1).coerceIn(0, 6)
        set(v) = prefs.edit { putInt("week", v) }

    /**
     * Mealie liefert ab Werk Sonntag. Der gilt erst, wenn ihn jemand hier ausdrücklich gewählt hat.
     */
    var weekChosen: Boolean
        get() = prefs.getBoolean("weekChosen", false)
        set(v) = prefs.edit { putBoolean("weekChosen", v) }

    // OIDC läuft über den Browser – dazwischen kann der Prozess sterben, deshalb wird der Zustand
    // abgelegt.
    var pendingOidc: String?
        get() = prefs.getString("oidc", null)
        set(v) = prefs.edit { putString("oidc", v) }

    /**
     * Der Keystore ist auf manchen Geräten kurz nach dem Start nicht bereit; ein Fehlversuch darf
     * niemanden abmelden.
     */
    private fun unlock(stored: String): String? {
        repeat(4) { n ->
            runCatching {
                return decrypt(stored)
            }
            Thread.sleep(60L * (n + 1))
        }
        return null
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let {
            return it
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply {
                init(
                    KeyGenParameterSpec.Builder(
                            ALIAS,
                            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                        )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build()
                )
            }
            .generateKey()
    }

    private fun encrypt(s: String): String {
        val c = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.encodeToString(c.iv + c.doFinal(s.toByteArray()), Base64.NO_WRAP)
    }

    private fun decrypt(s: String): String {
        val b = Base64.decode(s, Base64.NO_WRAP)
        val c =
            Cipher.getInstance(TRANSFORM).apply {
                init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12))
            }
        return String(c.doFinal(b, 12, b.size - 12))
    }

    private companion object {
        const val ALIAS = "mealie-token"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }
}
