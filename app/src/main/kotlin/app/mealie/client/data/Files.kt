package app.mealie.client.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import app.mealie.client.R
import app.mealie.client.ui.LocalApp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source

/**
 * Eine ausgewählte Datei. Sie wird beim Hochladen durchgereicht und landet nie ganz im
 * Arbeitsspeicher.
 */
class PickedFile(private val ctx: Context, val uri: Uri) {
    val name: String
    private val size: Long
    val mime: String

    init {
        var n: String? = null
        var s = -1L
        runCatching {
            ctx.contentResolver
                .query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null,
                )
                ?.use {
                    if (it.moveToFirst()) {
                        n = it.getString(0)
                        if (!it.isNull(1)) s = it.getLong(1)
                    }
                }
        }
        name = n ?: uri.lastPathSegment?.substringAfterLast('/') ?: "file"
        size = s
        mime = ctx.contentResolver.getType(uri) ?: mimeOf(name)
    }

    val base
        get() = name.substringBeforeLast('.')

    val extension
        get() =
            name.substringAfterLast('.', "").lowercase().ifEmpty {
                MimeTypeMap.getSingleton().getExtensionFromMimeType(mime).orEmpty()
            }

    fun body(): RequestBody =
        object : RequestBody() {
            override fun contentType() = mime.toMediaTypeOrNull()

            override fun contentLength() = size

            override fun writeTo(sink: BufferedSink) {
                ctx.contentResolver.openInputStream(uri)!!.source().use { sink.writeAll(it) }
            }
        }
}

fun mimeOf(name: String): String =
    MimeTypeMap.getSingleton()
        .getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
        ?: "application/octet-stream"

object Files {
    /**
     * Platz für Dateien auf dem Weg in eine andere App. Der letzte Stand wird beim nächsten Mal
     * überschrieben.
     */
    fun temp(ctx: Context, name: String): File =
        File(ctx.cacheDir, "files")
            .apply { mkdirs() }
            .resolve(name.replace(Regex("""[/\\:*?"<>|]"""), "-"))

    private fun uri(ctx: Context, f: File) =
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)

    fun share(ctx: Context, f: File) {
        val i =
            Intent(Intent.ACTION_SEND)
                .setType(mimeOf(f.name))
                .putExtra(Intent.EXTRA_STREAM, uri(ctx, f))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = android.content.ClipData.newRawUri(null, uri(ctx, f))
        ctx.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Öffnet die Datei in der passenden App; gibt es keine, wird sie zum Teilen angeboten. */
    fun open(ctx: Context, f: File) {
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri(ctx, f), mimeOf(f.name))
                    .addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
                    )
            )
        } catch (_: ActivityNotFoundException) {
            share(ctx, f)
        }
    }
}

fun shareText(ctx: Context, text: String) =
    ctx.startActivity(
        Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                null,
            )
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

fun copyText(ctx: Context, text: String) =
    ctx.getSystemService(android.content.ClipboardManager::class.java)
        .setPrimaryClip(android.content.ClipData.newPlainText(null, text))

/**
 * Fragt nach einem Speicherort und schreibt direkt dorthin. Aufruf mit Dateiname und dem, was
 * geschrieben wird.
 */
@Composable
fun rememberSaveAs(
    mime: String,
    onDone: () -> Unit = {},
): (String, suspend (java.io.OutputStream) -> Unit) -> Unit {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val job =
        androidx.compose.runtime.remember {
            arrayOfNulls<suspend (java.io.OutputStream) -> Unit>(1)
        }
    val l =
        rememberLauncherForActivityResult(
            androidx.compose.runtime.remember(mime) { ActivityResultContracts.CreateDocument(mime) }
        ) { to ->
            val write = job[0]
            if (to != null && write != null) {
                app.store.say(R.string.file_saving)
                onDone()
                app.scope.launch {
                    runCatching {
                            withContext(Dispatchers.IO) {
                                ctx.contentResolver.openOutputStream(to, "wt")!!.use { write(it) }
                            }
                        }
                        .onSuccess { app.store.say(R.string.file_saved) }
                        .onFailure { e ->
                            runCatching {
                                android.provider.DocumentsContract.deleteDocument(
                                    ctx.contentResolver,
                                    to,
                                )
                            }
                            app.store.fail(e)
                        }
                }
            }
        }
    return { name, write ->
        job[0] = write
        runCatching { l.launch(name) }.onFailure { app.store.say(R.string.file_no_app) }
    }
}

/** Dateiauswahl für Archive und Anhänge. */
@Composable
fun rememberPickFile(onPick: (PickedFile) -> Unit): (Array<String>) -> Unit {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val l =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            if (it != null) onPick(PickedFile(ctx.applicationContext, it))
        }
    return { types ->
        runCatching { l.launch(types) }.onFailure { app.store.say(R.string.file_no_app) }
    }
}

class PhotoPicker(val gallery: () -> Unit, val camera: () -> Unit)

/** Ein Foto aus der Galerie oder frisch aus der Kamera. */
@Composable
fun rememberPhotoPicker(onPick: (Uri) -> Unit): PhotoPicker {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val shot =
        androidx.compose.runtime.saveable.rememberSaveable {
            androidx.compose.runtime.mutableStateOf<Uri?>(null)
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
                androidx.activity.result.PickVisualMediaRequest(
                    ActivityResultContracts.PickVisualMedia.ImageOnly
                )
            )
        },
        camera = {
            val f =
                File(ctx.cacheDir, "shots")
                    .apply { mkdirs() }
                    .resolve("${java.util.UUID.randomUUID()}.jpg")
            val u = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
            shot.value = u
            runCatching { camera.launch(u) }.onFailure { app.store.say(R.string.file_no_camera) }
        },
    )
}
