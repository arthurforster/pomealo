package app.mealie.client.ui

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import app.mealie.client.data.SessionStore
import app.mealie.client.data.ThemeMode
import kotlin.coroutines.resume
import kotlin.math.hypot
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/** Changes the appearance with a circular reveal that starts under the finger. */
@Stable
class ThemeSwitch {
    var request: ((ThemeMode, Offset) -> Unit)? = null
}

val LocalThemeSwitch = staticCompositionLocalOf { ThemeSwitch() }

/** The reveal in progress: a picture of the old appearance in which a growing circle is cut out. */
@Stable
internal class ThemeReveal(var wanted: ThemeMode) {
    var old by mutableStateOf<ImageBitmap?>(null)
    var origin by mutableStateOf(Offset.Zero)
    val progress = Animatable(0f)
    var job: Job? = null
}

/** Connects [switch] to the session. Draw the result on top of everything with [OldAppearance]. */
@Composable
internal fun rememberThemeReveal(
    session: SessionStore,
    mode: ThemeMode,
    switch: ThemeSwitch,
): ThemeReveal {
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val system = isSystemInDarkTheme()
    val reveal = remember { ThemeReveal(mode) }
    fun dark(mode: ThemeMode) =
        when (mode) {
            ThemeMode.System -> system
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }
    switch.request = { wanted, at ->
        // Every tap counts, even in the middle of a reveal: the next one then starts from whatever
        // is visible right now.
        if (wanted != reveal.wanted) {
            reveal.wanted = wanted
            if (dark(wanted) == dark(session.theme.value)) session.setTheme(wanted)
            else {
                reveal.job?.cancel()
                reveal.job = scope.launch {
                    reveal.old = activity?.window?.snapshot()
                    reveal.origin = at
                    reveal.progress.snapTo(0f)
                    session.setTheme(reveal.wanted)
                    reveal.progress.animateTo(1f, tween(460, easing = FastOutSlowInEasing))
                    reveal.old = null
                }
            }
        }
    }
    return reveal
}

@Composable
internal fun OldAppearance(reveal: ThemeReveal) {
    val picture = reveal.old ?: return
    val hole = remember { Path() }
    Image(
        picture,
        null,
        Modifier.fillMaxSize().drawWithContent {
            val origin = reveal.origin
            val farthestCorner =
                hypot(
                    maxOf(origin.x, size.width - origin.x),
                    maxOf(origin.y, size.height - origin.y),
                )
            hole.rewind()
            hole.addOval(Rect(origin, farthestCorner * reveal.progress.value))
            clipPath(hole, ClipOp.Difference) { this@drawWithContent.drawContent() }
        },
    )
}

private suspend fun Window.snapshot(): ImageBitmap? = suspendCancellableCoroutine { continuation ->
    val bitmap = Bitmap.createBitmap(decorView.width, decorView.height, Bitmap.Config.ARGB_8888)
    PixelCopy.request(
        this,
        bitmap,
        { result ->
            continuation.resume(if (result == PixelCopy.SUCCESS) bitmap.asImageBitmap() else null)
        },
        Handler(Looper.getMainLooper()),
    )
}
