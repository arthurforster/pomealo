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

/** Server address, token (encrypted with the Android Keystore) and settings. */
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
        // commit instead of apply: the token has to be on disk even if the process dies right
        // after.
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

    /** The server's version as it calls itself. Kept so that the app starts with the right look. */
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

    /** First day of the week, 0 is Sunday. */
    var weekStart: Int
        get() = prefs.getInt("week", 1).coerceIn(0, 6)
        set(v) = prefs.edit { putInt("week", v) }

    /** Mealie's default is Sunday. It only counts once somebody has chosen it here. */
    var weekChosen: Boolean
        get() = prefs.getBoolean("weekChosen", false)
        set(v) = prefs.edit { putBoolean("weekChosen", v) }

    /** OIDC goes through the browser. The process may die meanwhile, so its state is stored. */
    var pendingOidc: String?
        get() = prefs.getString("oidc", null)
        set(v) = prefs.edit { putString("oidc", v) }

    /**
     * On some devices the keystore is not ready right after booting; one failed attempt must not
     * sign anybody out.
     */
    private fun unlock(stored: String): String? {
        repeat(4) { round ->
            runCatching {
                return decrypt(stored)
            }
            Thread.sleep(60L * (round + 1))
        }
        return null
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey(ALIAS, null) as? SecretKey ?: newKey()
    }

    private fun newKey(): SecretKey {
        val spec =
            KeyGenParameterSpec.Builder(
                    ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply { init(spec) }
            .generateKey()
    }

    private fun encrypt(s: String): String {
        val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.encodeToString(cipher.iv + cipher.doFinal(s.toByteArray()), Base64.NO_WRAP)
    }

    private fun decrypt(s: String): String {
        val bytes = Base64.decode(s, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_BYTES))
        return String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES))
    }

    private companion object {
        const val ALIAS = "mealie-token"
        const val TRANSFORM = "AES/GCM/NoPadding"

        /** The keystore picks the IV; it is stored in front of the encrypted text. */
        const val IV_BYTES = 12
    }
}
