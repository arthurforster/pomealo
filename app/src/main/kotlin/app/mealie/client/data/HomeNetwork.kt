package app.mealie.client.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import app.mealie.client.R
import java.net.Inet6Address
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Ab Android 17 laufen Verbindungen zu Adressen im Heimnetz ohne Erlaubnis kommentarlos in die
 * Zeitüberschreitung. Das trifft auch öffentliche Namen, die der Router zu Hause auf eine lokale
 * Adresse umbiegt.
 */
object HomeNetwork {
    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"

    fun missing(ctx: Context) =
        Build.VERSION.SDK_INT >= 37 &&
            ctx.checkSelfPermission(PERMISSION) != PackageManager.PERMISSION_GRANTED

    /**
     * Wahr, wenn der Server gerade über eine lokale Adresse erreicht würde und die Erlaubnis dafür
     * fehlt.
     */
    suspend fun blocks(ctx: Context, address: String): Boolean {
        if (!missing(ctx)) return false
        val host = host(address) ?: return false
        return withTimeoutOrNull(5_000) {
            withContext(Dispatchers.IO) {
                runCatching { InetAddress.getAllByName(host).any(::isLocal) }
                    .getOrDefault(host.endsWith(".local"))
            }
        } ?: false
    }

    private fun host(address: String) =
        address.trim().let { if (it.contains("://")) it else "https://$it" }.toHttpUrlOrNull()?.host

    /** Die Adressen, auf die der Name gerade zeigt. Macht Verbindungsfehler nachvollziehbar. */
    suspend fun resolve(address: String): String? =
        withTimeoutOrNull(3_000) {
            withContext(Dispatchers.IO) {
                runCatching {
                        InetAddress.getAllByName(host(address)!!).take(2).joinToString {
                            it.hostAddress.orEmpty()
                        }
                    }
                    .getOrNull()
            }
        }

    fun isLocal(a: InetAddress): Boolean {
        if (a.isLoopbackAddress) return false
        if (a.isSiteLocalAddress || a.isLinkLocalAddress) return true
        val b = a.address
        return if (a is Inet6Address) b[0].toInt() and 0xFE == 0xFC // fc00::/7
        else b[0].toInt() and 0xFF == 100 && b[1].toInt() and 0xC0 == 64 // 100.64.0.0/10
    }
}

class HomeNetworkDenied : TellingException(txt(R.string.error_home_network))
