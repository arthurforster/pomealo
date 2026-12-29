package app.mealie.client.ui.screens

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.Files
import app.mealie.client.data.Recipe
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.id
import app.mealie.client.data.plain
import app.mealie.client.data.rememberSaveAs
import app.mealie.client.data.supports
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.text
import app.mealie.client.ui.theme.Ic
import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class Format(val label: Txt, val ext: String, val mime: String) {
    Pdf(plain("PDF"), "pdf", "application/pdf"),
    Zip(txt(R.string.export_archive), "zip", "application/zip"),
    Json(plain("JSON"), "json", "application/json"),
}

/** What is done with the exported file. */
private enum class Target {
    Print,
    Share,
}

/** Saves, shares or prints a recipe as a file. */
@Composable
internal fun ExportPage(recipe: Recipe, back: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val activity = LocalActivity.current
    val c = MaterialTheme.colorScheme
    val formats =
        Format.entries.filter { it != Format.Pdf || app.session.server supports Feature.PdfExport }
    var format by remember { mutableStateOf(formats.first()) }
    var photo by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf<Target?>(null) }
    val save = rememberSaveAs(format.mime) { tray.close() }
    val name = "${recipe.name}.${format.ext}"
    suspend fun write(to: OutputStream) =
        when (format) {
            Format.Pdf ->
                app.api.download("recipes/${recipe.slug}/exports/pdf?include_images=$photo", to)
            Format.Json -> app.api.download("recipes/${recipe.slug}/exports?template_name=raw", to)
            Format.Zip -> app.api.recipeZip(recipe.id, to)
        }
    fun fetch(target: Target, use: (File) -> Unit) {
        if (busy != null) return
        app.scope.launchBusy({ busy = if (it) target else null }) {
            attempt {
                    val file = Files.temp(ctx, name)
                    withContext(Dispatchers.IO) { file.outputStream().use { write(it) } }
                    file
                }
                .onSuccess {
                    tray.close()
                    use(it)
                }
                .onFailure(app.store::fail)
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        BackTitle(stringResource(R.string.export_title), back)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            formats.forEach { f -> Chip(f.label.text(), f == format) { format = f } }
        }
        when (format) {
            Format.Pdf -> SwitchRow(stringResource(R.string.export_photo), photo) { photo = it }
            Format.Zip -> Hint(stringResource(R.string.export_archive_text))
            Format.Json -> Hint(stringResource(R.string.export_json_text))
        }
        if (format == Format.Pdf)
            PillButton(
                stringResource(R.string.export_print),
                Modifier.fillMaxWidth(),
                Ic.Printer,
                loading = busy == Target.Print,
            ) {
                fetch(Target.Print) { file -> activity?.let { printPdf(it, recipe.name, file) } }
            }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                stringResource(R.string.action_share),
                Modifier.weight(1f),
                Ic.Share,
                loading = busy == Target.Share,
                container = c.surfaceContainerHigh,
                content = c.onSurface,
            ) {
                fetch(Target.Share) { Files.share(ctx, it) }
            }
            PillButton(
                stringResource(R.string.export_save),
                Modifier.weight(1f),
                Ic.Download,
                container = c.surfaceContainerHigh,
                content = c.onSurface,
            ) {
                save(name) { write(it) }
            }
        }
    }
}

/** Hands a finished PDF to Android's print dialog. */
private fun printPdf(activity: Activity, title: String, file: File) {
    val printing = activity.getSystemService(Context.PRINT_SERVICE) as PrintManager
    printing.print(title, PdfPrintAdapter(title, file), null)
}

/** Passes the file through as it is; page size and range are up to the PDF. */
private class PdfPrintAdapter(private val title: String, private val file: File) :
    PrintDocumentAdapter() {
    override fun onLayout(
        old: PrintAttributes?,
        new: PrintAttributes,
        cancel: CancellationSignal,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancel.isCanceled) {
            callback.onLayoutCancelled()
            return
        }
        val info =
            PrintDocumentInfo.Builder(title)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .build()
        callback.onLayoutFinished(info, old != new)
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        to: ParcelFileDescriptor,
        cancel: CancellationSignal,
        callback: WriteResultCallback,
    ) {
        runCatching {
            file.inputStream().use { input ->
                ParcelFileDescriptor.AutoCloseOutputStream(to).use { input.copyTo(it) }
            }
        }
            .onSuccess { callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) }
            .onFailure { callback.onWriteFailed(it.message) }
    }
}
