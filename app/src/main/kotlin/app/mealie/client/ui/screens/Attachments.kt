package app.mealie.client.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.Upload
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.UUID
import kotlin.math.max

/** A file picked for an import. */
internal data class Attachment(val uri: Uri, val name: String, val mime: String) {
    val isImage
        get() = mime.startsWith("image/")
}

internal fun attachmentOf(context: Context, uri: Uri): Attachment {
    val resolver = context.contentResolver
    val name = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }
        .getOrNull()
    return Attachment(
        uri,
        name ?: uri.lastPathSegment ?: context.getString(R.string.create_file),
        resolver.getType(uri)
            ?: if (name?.endsWith(".md") == true) "text/markdown" else "application/octet-stream",
    )
}

internal fun readForUpload(app: MealieApp, file: Attachment): Upload =
    if (file.isImage) photoUpload(app, file.uri)
    else
        Upload(
            file.name,
            file.mime,
            app.contentResolver.openInputStream(file.uri)!!.use { it.readBytes() },
        )

/** Shrinks photos before uploading: 2048 pixels are enough to read and save time and money. */
fun photoUpload(context: Context, uri: Uri, limit: Int = 2048): Upload {
    val bitmap =
        if (Build.VERSION.SDK_INT >= 28) decode(context, uri, limit)
        else decodeLegacy(context, uri, limit)
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
    return Upload(
        "photo-${UUID.randomUUID().toString().take(8)}.jpg",
        "image/jpeg",
        out.toByteArray(),
    )
}

/** No larger than [limit] on the long side, already turned upright. */
@RequiresApi(28)
private fun decode(context: Context, uri: Uri, limit: Int): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) {
        decoder,
        info,
        _ ->
        val width = info.size.width
        val height = info.size.height
        val longest = max(width, height)
        if (longest > limit)
            decoder.setTargetSize(
                (width.toLong() * limit / longest).toInt().coerceAtLeast(1),
                (height.toLong() * limit / longest).toInt().coerceAtLeast(1),
            )
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }

/**
 * Before Android 9: can only shrink by powers of two, so the result may be up to twice [limit], and
 * does not know about the rotation in the EXIF data.
 */
private fun decodeLegacy(context: Context, uri: Uri, limit: Int): Bitmap {
    fun <T> read(block: (InputStream) -> T) =
        context.contentResolver.openInputStream(uri)!!.use(block)

    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    read { BitmapFactory.decodeStream(it, null, options) }
    val longest = max(options.outWidth, options.outHeight)
    options.inSampleSize = generateSequence(1) { it * 2 }.first { longest / (it * 2) < limit }
    options.inJustDecodeBounds = false
    val raw = read { BitmapFactory.decodeStream(it, null, options)!! }
    val orientation = runCatching {
        read { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
    }
        .getOrDefault(1)
    val degrees =
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return raw
        }
    val turn = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, turn, true)
}
