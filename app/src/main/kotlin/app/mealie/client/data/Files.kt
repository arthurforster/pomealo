package app.mealie.client.data

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source

/** A file in memory, ready to be sent. */
class Upload(val name: String, val mime: String, val bytes: ByteArray) {
    fun body(): RequestBody = bytes.toRequestBody(mime.toMediaType())
}

/** A file somebody chose. Uploading passes it through, it is never in memory as a whole. */
class PickedFile(private val ctx: Context, val uri: Uri) {
    val name: String
    private val size: Long
    val mime: String

    init {
        var shownName: String? = null
        var bytes = -1L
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
                        shownName = it.getString(0)
                        if (!it.isNull(1)) bytes = it.getLong(1)
                    }
                }
        }
        name = shownName ?: uri.lastPathSegment?.substringAfterLast('/') ?: "file"
        size = bytes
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
    /** A place for files on their way to another app. The next one of that name replaces it. */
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
        i.clipData = ClipData.newRawUri(null, uri(ctx, f))
        ctx.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Opens the file in a suitable app; if there is none, it is offered for sharing. */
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
    ctx.getSystemService(ClipboardManager::class.java)
        .setPrimaryClip(ClipData.newPlainText(null, text))
