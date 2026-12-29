package app.mealie.client

import android.app.Application
import android.content.res.Configuration
import app.mealie.client.data.ImportCenter
import app.mealie.client.data.Language
import app.mealie.client.data.MealieApi
import app.mealie.client.data.SessionStore
import app.mealie.client.data.StaySignedIn
import app.mealie.client.data.Store
import app.mealie.client.data.TimerCenter
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MealieApp : Application(), SingletonImageLoader.Factory {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val session by lazy { SessionStore(this) }
    val api by lazy { MealieApi(session).also { it.onUnauthorized = ::doubtSession } }
    val staySignedIn by lazy { StaySignedIn(api, session) }
    val store: Store by lazy { Store(this, api, session, scope) }
    val imports by lazy { ImportCenter(store, scope) }
    val timers by lazy { TimerCenter(this) }

    override fun onCreate() {
        super.onCreate()
        Language.apply(resources)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Language.apply(resources)
        timers.nameChannels()
    }

    private var doubt: Job? = null

    /** Abgemeldet wird nur, wenn der Server den Token nachweislich nicht mehr kennt. */
    private fun doubtSession() {
        scope.launch {
            if (doubt?.isActive == true || session.token == null) return@launch
            doubt = launch {
                if (api.isRejected()) {
                    store.signOut()
                    store.say(R.string.error_signed_out)
                }
            }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { api.http })) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.3).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("images"))
                    .maxSizeBytes(300L * 1024 * 1024)
                    .build()
            }
            .crossfade(220)
            .build()
}
