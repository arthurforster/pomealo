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
        installSplashScreen().setOnExitAnimationListener { s ->
            // Das Icon springt kurz an und gibt dann den Blick frei.
            s.view
                .animate()
                .alpha(0f)
                .setDuration(260)
                .withEndAction {
                    // remove() stellt die Farbe der Systemleisten auf das Thema zurück. Gelten
                    // soll, was die Seite gesetzt hat.
                    val bars = WindowCompat.getInsetsController(window, window.decorView)
                    val status = bars.isAppearanceLightStatusBars
                    val nav = bars.isAppearanceLightNavigationBars
                    s.remove()
                    bars.isAppearanceLightStatusBars = status
                    bars.isAppearanceLightNavigationBars = nav
                }
                .start()
            s.iconView.animate().scaleX(1.5f).scaleY(1.5f).alpha(0f).setDuration(260).start()
        }
        super.onCreate(savedInstanceState)
        Language.apply(resources)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        useHighestRefreshRate()
        if (savedInstanceState == null) handle(intent)
        setContent {
            // Fehlt die Sprache des Handys, sind die Texte englisch und laufen dann auch von links
            // nach rechts.
            CompositionLocalProvider(LocalLayoutDirection provides reading) {
                Root(application as MealieApp, shared) { shared = null }
            }
        }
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

    /** Manche Geräte halten Apps ohne diesen Wunsch bei 60 Hz. */
    private fun useHighestRefreshRate() {
        val d = runCatching {
            if (Build.VERSION.SDK_INT >= 30) display
            else @Suppress("DEPRECATION") windowManager.defaultDisplay
        }.getOrNull()
        val now = d?.mode ?: return
        val best =
            d.supportedModes
                .filter {
                    it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight
                }
                .maxByOrNull { it.refreshRate } ?: return
        if (best.refreshRate > now.refreshRate + 1)
            window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    }

    private fun handle(i: Intent?) {
        when (i?.action) {
            Intent.ACTION_VIEW ->
                i.data
                    ?.takeIf { it.scheme == Oidc.SCHEME }
                    ?.let { Oidc.finish(application as MealieApp, it) }
            Intent.ACTION_SEND -> {
                val uri = IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java)
                shared = SharedInput(i.getStringExtra(Intent.EXTRA_TEXT), listOfNotNull(uri))
            }
            Intent.ACTION_SEND_MULTIPLE ->
                shared =
                    SharedInput(
                        i.getStringExtra(Intent.EXTRA_TEXT),
                        IntentCompat.getParcelableArrayListExtra(
                                i,
                                Intent.EXTRA_STREAM,
                                Uri::class.java,
                            )
                            .orEmpty(),
                    )
        }
    }
}
