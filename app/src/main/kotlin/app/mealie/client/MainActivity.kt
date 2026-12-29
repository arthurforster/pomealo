package app.mealie.client

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.core.content.IntentCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.splashscreen.SplashScreenViewProvider
import androidx.core.view.WindowCompat
import app.mealie.client.data.Language
import app.mealie.client.ui.Root
import app.mealie.client.ui.motion.reading
import app.mealie.client.ui.screens.Oidc
import app.mealie.client.ui.screens.SharedInput
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var shared by mutableStateOf<SharedInput?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setOnExitAnimationListener(::openCurtain)
        super.onCreate(savedInstanceState)
        Language.apply(resources)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        useHighestRefreshRate()
        if (savedInstanceState == null) handle(intent)
        setContent {
            // If the app lacks the phone's language, the texts are English and then also run from
            // left to right.
            CompositionLocalProvider(LocalLayoutDirection provides reading) {
                Root(application as MealieApp, shared) { shared = null }
            }
        }
    }

    /** The icon grows for a moment and then clears the view. */
    private fun openCurtain(splash: SplashScreenViewProvider) {
        splash.view
            .animate()
            .alpha(0f)
            .setDuration(260)
            .withEndAction { removeKeepingBars(splash) }
            .start()
        splash.iconView.animate().scaleX(1.5f).scaleY(1.5f).alpha(0f).setDuration(260).start()
    }

    /** remove() resets the system bars to the theme, but what the screen has set should stay. */
    private fun removeKeepingBars(splash: SplashScreenViewProvider) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val lightStatus = bars.isAppearanceLightStatusBars
        val lightNavigation = bars.isAppearanceLightNavigationBars
        splash.remove()
        bars.isAppearanceLightStatusBars = lightStatus
        bars.isAppearanceLightNavigationBars = lightNavigation
    }

    override fun onStart() {
        super.onStart()
        val app = application as MealieApp
        app.scope.launch { app.staySignedIn.check() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    /** Without this wish some devices keep apps at 60 Hz. */
    private fun useHighestRefreshRate() {
        val screen = runCatching {
            if (Build.VERSION.SDK_INT >= 30) display
            else @Suppress("DEPRECATION") windowManager.defaultDisplay
        }
            .getOrNull()
        val now = screen?.mode ?: return
        val best =
            screen.supportedModes
                .filter {
                    it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight
                }
                .maxByOrNull { it.refreshRate } ?: return
        if (best.refreshRate > now.refreshRate + 1)
            window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    }

    private fun handle(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW ->
                intent.data
                    ?.takeIf { it.scheme == Oidc.SCHEME }
                    ?.let { Oidc.finish(application as MealieApp, it) }
            Intent.ACTION_SEND -> {
                val uri =
                    IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                shared = SharedInput(intent.getStringExtra(Intent.EXTRA_TEXT), listOfNotNull(uri))
            }
            Intent.ACTION_SEND_MULTIPLE ->
                shared =
                    SharedInput(
                        intent.getStringExtra(Intent.EXTRA_TEXT),
                        IntentCompat.getParcelableArrayListExtra(
                                intent,
                                Intent.EXTRA_STREAM,
                                Uri::class.java,
                            )
                            .orEmpty(),
                    )
        }
    }
}
