package app.mealie.client.data

import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import app.mealie.client.R
import app.mealie.client.ui.LocalApp
import java.io.File
import java.io.OutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Asks where to save and writes straight to that place. Call it with a file name and the writer.
 */
@Composable
fun rememberSaveAs(
    mime: String,
    onDone: () -> Unit = {},
): (String, suspend (OutputStream) -> Unit) -> Unit {
    val app = LocalApp.current
    val ctx = LocalContext.current
    // Holds the writer while the system asks for the place.
    val pending = remember { arrayOfNulls<suspend (OutputStream) -> Unit>(1) }

    suspend fun save(to: Uri, write: suspend (OutputStream) -> Unit) {
        attempt {
            withContext(Dispatchers.IO) {
                ctx.contentResolver.openOutputStream(to, "wt")!!.use { write(it) }
            }
        }
            .onSuccess { app.store.say(R.string.file_saved) }
            .onFailure {
                // Don't leave half a file behind.
                runCatching { DocumentsContract.deleteDocument(ctx.contentResolver, to) }
                app.store.fail(it)
            }
    }

    val launcher =
        rememberLauncherForActivityResult(
            remember(mime) { ActivityResultContracts.CreateDocument(mime) }
        ) { to ->
            val write = pending[0]
            if (to != null && write != null) {
                app.store.say(R.string.file_saving)
                onDone()
                app.scope.launch { save(to, write) }
            }
        }
    return { name, write ->
        pending[0] = write
        runCatching { launcher.launch(name) }.onFailure { app.store.say(R.string.file_no_app) }
    }
}

/** Lets people choose a file, for archives and attachments. */
@Composable
fun rememberPickFile(onPick: (PickedFile) -> Unit): (Array<String>) -> Unit {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            if (it != null) onPick(PickedFile(ctx.applicationContext, it))
        }
    return { types ->
        runCatching { launcher.launch(types) }.onFailure { app.store.say(R.string.file_no_app) }
    }
}

class PhotoPicker(val gallery: () -> Unit, val camera: () -> Unit)

/** A photo from the gallery or fresh from the camera. */
@Composable
fun rememberPhotoPicker(onPick: (Uri) -> Unit): PhotoPicker {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val shot = rememberSaveable {
        mutableStateOf<Uri?>(null)
    }
    val gallery =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
            if (it != null) onPick(it)
        }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            if (ok) shot.value?.let(onPick)
        }
    return PhotoPicker(
        gallery = {
            gallery.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        camera = {
            val file =
                File(ctx.cacheDir, "shots").apply { mkdirs() }.resolve("${UUID.randomUUID()}.jpg")
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
            shot.value = uri
            runCatching { camera.launch(uri) }.onFailure { app.store.say(R.string.file_no_camera) }
        },
    )
}
