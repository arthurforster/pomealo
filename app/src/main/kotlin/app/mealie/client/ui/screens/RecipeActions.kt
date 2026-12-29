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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.data.supports
import app.mealie.client.data.Feature
import app.mealie.client.data.Files
import app.mealie.client.data.MealieApi
import app.mealie.client.data.Recipe
import app.mealie.client.data.day
import app.mealie.client.data.friendly
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.moment
import app.mealie.client.data.readable
import app.mealie.client.data.rememberPhotoPicker
import app.mealie.client.data.rememberSaveAs
import app.mealie.client.data.shareText
import app.mealie.client.data.str
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TrayPages
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.theme.Ic
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private enum class DishPage { Main, Share, Export, Copy, Delete }

/** Alles, was sich mit einem Rezept anstellen lässt. */
@Composable
internal fun DishMenu(r: Recipe, scale: Double = 1.0) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val actions by app.store.actions.collectAsStateWithLifecycle()
    var page by remember { mutableStateOf(DishPage.Main) }
    TrayPages(page, { if (it == DishPage.Main) 0 else 1 }) { p ->
        when (p) {
            DishPage.Main -> Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState())) {
                if (app.store.canEdit(r)) MenuRow(Ic.Pencil, "Bearbeiten") { tray.close(); nav.go(Route.Edit(r.slug)) }
                MenuRow(Ic.CircleCheck, "Gekocht", sub = "Mit Notiz und Foto festhalten") { tray.open { CookedTray(r) } }
                MenuRow(Ic.History, "Verlauf") { tray.close(); nav.go(Route.Panel(Route.Sub.Timeline, r.id, r.name)) }
                MenuRow(Ic.Share, "Link teilen", chevron = true) { page = DishPage.Share }
                MenuRow(Ic.Printer, "Drucken und exportieren", chevron = true) { page = DishPage.Export }
                MenuRow(Ic.Copy, "Duplizieren", chevron = true) { page = DishPage.Copy }
                actions.forEach { a -> MenuRow(if (a.str("actionType") == "post") Ic.Send else Ic.ExternalLink, a.str("title")) { tray.close(); app.scope.launch { runCatching { app.runAction(ctx, a, r, scale) }.onFailure(app.store::fail) } } }
                if (app.store.canDelete(r)) MenuRow(Ic.Trash, "Löschen", c.error) { page = DishPage.Delete }
            }
            DishPage.Share -> SharePage(r) { page = DishPage.Main }
            DishPage.Export -> ExportPage(r) { page = DishPage.Main }
            DishPage.Copy -> {
                var name by remember { mutableStateOf("${r.name} (Kopie)") }
                var busy by remember { mutableStateOf(false) }
                Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
                    BackTitle("Duplizieren") { page = DishPage.Main }
                    Field(name, { name = it }, "Name der Kopie", keyboard = KeyboardOptions(KeyboardCapitalization.Sentences))
                    PillButton("Kopie anlegen", Modifier.fillMaxWidth(), enabled = name.isNotBlank(), loading = busy) {
                        busy = true
                        app.scope.launch {
                            runCatching { app.api.duplicateRecipe(r.slug, name.trim()) }.onSuccess { app.store.touchRecipes(); app.store.say("Kopie angelegt"); tray.close() }.onFailure(app.store::fail)
                            busy = false
                        }
                    }
                }
            }
            DishPage.Delete -> Confirm("Rezept löschen?", "„${r.name}“ verschwindet mit Foto, Kommentaren und Verlauf für alle. Das lässt sich nicht zurückholen.", "Löschen", back = { page = DishPage.Main }) {
                app.api.deleteRecipe(r.slug)
                tray.close(); nav.home(); app.store.forget(r.slug); app.store.touchRecipes(); app.store.say("Rezept gelöscht")
            }
        }
    }
}

@Composable
private fun SharePage(r: Recipe, back: () -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val user by app.store.user.collectAsStateWithLifecycle()
    var links by remember { mutableStateOf<List<JsonObject>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var days by remember { mutableStateOf(30L) }
    var busy by remember { mutableStateOf(false) }
    var gone by remember { mutableStateOf<JsonObject?>(null) }
    var round by remember { mutableStateOf(0) }
    LaunchedEffect(round) { runCatching { app.api.all("shared/recipes", "recipe_id" to r.id) }.onSuccess { links = it.sortedBy { l -> l.str("expiresAt") }; error = null }.onFailure { error = it.readable() } }
    fun send(id: String) = shareText(ctx, "${r.name}\n${app.session.baseUrl}/g/${user?.groupSlug ?: "home"}/shared/r/$id")

    val g = gone
    if (g != null) Confirm("Link löschen?", "Wer den Link hat, kommt danach nicht mehr an „${r.name}“.", "Löschen", back = { gone = null }) {
        app.api.call("DELETE", "shared/recipes/${g.id}"); links = links?.minus(g)
    } else Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(14.dp)) {
        BackTitle("Link teilen", back)
        Hint("Wer den Link hat, sieht das Rezept ohne Anmeldung, bis er abläuft.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1L to "1 Tag", 7L to "1 Woche", 30L to "1 Monat", 365L to "1 Jahr").forEach { (d, t) -> Chip(t, d == days) { days = d } }
        }
        PillButton("Link erstellen", Modifier.fillMaxWidth(), Ic.Share, loading = busy) {
            busy = true
            app.scope.launch { runCatching { app.api.share(r.id, days) }.onSuccess { send(it); round++ }.onFailure(app.store::fail); busy = false }
        }
        if (error != null) Hint(error!!, color = c.error)
        links?.takeIf { it.isNotEmpty() }?.let { l ->
            Column {
                Label("Aktive Links")
                l.forEach { t -> key(t.id) {
                    val end = moment(t.str("expiresAt"))
                    val over = end != null && end < Instant.now()
                    MenuRow(Ic.Link, if (over) "Abgelaufen" else "Gültig bis ${end?.day()?.friendly().orEmpty()}", if (over) c.onSurfaceVariant else c.onSurface, "Erstellt: ${moment(t.str("createdAt"))?.day()?.friendly().orEmpty()}",
                        trailing = { Icon(Ic.Trash, "Link löschen", pressIcon { gone = t }.size(20.dp), c.onSurfaceVariant) }) { if (!over) send(t.id) }
                } }
            }
        }
    }
}

private enum class Format(val label: String, val ext: String, val mime: String) { Pdf("PDF", "pdf", "application/pdf"), Zip("Mealie-Archiv", "zip", "application/zip"), Json("JSON", "json", "application/json") }

@Composable
private fun ExportPage(r: Recipe, back: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val activity = LocalActivity.current
    val c = MaterialTheme.colorScheme
    val formats = Format.entries.filter { it != Format.Pdf || app.session.server supports Feature.PdfExport }
    var format by remember { mutableStateOf(formats.first()) }
    var photo by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf("") }
    val save = rememberSaveAs(format.mime) { tray.close() }
    val name = "${r.name}.${format.ext}"
    suspend fun write(to: OutputStream) = when (format) {
        Format.Pdf -> app.api.download("recipes/${r.slug}/exports/pdf?include_images=$photo", to)
        Format.Json -> app.api.download("recipes/${r.slug}/exports?template_name=raw", to)
        Format.Zip -> app.api.recipeZip(r.id, to)
    }
    fun fetch(what: String, use: (File) -> Unit) {
        if (busy.isNotEmpty()) return
        busy = what
        app.scope.launch {
            runCatching { Files.temp(ctx, name).also { f -> withContext(Dispatchers.IO) { f.outputStream().use { write(it) } } } }.onSuccess { tray.close(); use(it) }.onFailure(app.store::fail)
            busy = ""
        }
    }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        BackTitle("Exportieren", back)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { formats.forEach { f -> Chip(f.label, f == format) { format = f } } }
        if (format == Format.Pdf) SwitchRow("Mit Foto", photo) { photo = it }
        else Hint(if (format == Format.Zip) "Mit Foto und Anhängen. Lässt sich in jedem Mealie wieder einlesen." else "Alle Angaben als Text, zum Beispiel für eigene Skripte.")
        if (format == Format.Pdf) PillButton("Drucken", Modifier.fillMaxWidth(), Ic.Printer, loading = busy == "print") { fetch("print") { f -> activity?.let { printPdf(it, r.name, f) } } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Teilen", Modifier.weight(1f), Ic.Share, loading = busy == "share", container = c.surfaceContainerHigh, content = c.onSurface) { fetch("share") { Files.share(ctx, it) } }
            PillButton("Speichern", Modifier.weight(1f), Ic.Download, container = c.surfaceContainerHigh, content = c.onSurface) { save(name) { write(it) } }
        }
    }
}

/** Reicht ein fertiges PDF an den Druckdialog von Android weiter. */
fun printPdf(activity: Activity, title: String, file: File) {
    val adapter = object : PrintDocumentAdapter() {
        override fun onLayout(old: PrintAttributes?, new: PrintAttributes, cancel: CancellationSignal, callback: LayoutResultCallback, extras: Bundle?) {
            if (cancel.isCanceled) callback.onLayoutCancelled()
            else callback.onLayoutFinished(PrintDocumentInfo.Builder(title).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), old != new)
        }
        override fun onWrite(pages: Array<out PageRange>, to: ParcelFileDescriptor, cancel: CancellationSignal, callback: WriteResultCallback) {
            runCatching { file.inputStream().use { i -> ParcelFileDescriptor.AutoCloseOutputStream(to).use { i.copyTo(it) } } }
                .onSuccess { callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) }.onFailure { callback.onWriteFailed(it.message) }
        }
    }
    (activity.getSystemService(Context.PRINT_SERVICE) as PrintManager).print(title, adapter, null)
}

/** Festhalten, dass gekocht wurde. Mit [event] wird ein vorhandener Eintrag geändert. */
@Composable
internal fun CookedTray(r: Recipe) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val days = remember { List(61) { LocalDate.now().minusDays(it.toLong()) } }
    var day by remember { mutableStateOf(days[0]) }
    var note by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<android.net.Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    val parts = remember(r) { r.recipeIngredient.mapNotNull { it.referencedRecipe }.filter { it.id != null }.distinctBy { it.id } }
    val also = remember { mutableStateListOf<String>().apply { addAll(parts.mapNotNull { it.id }) } }
    Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(14.dp)) {
        MorphText("${day.friendly()} gekocht", style = MaterialTheme.typography.headlineMedium)
        DayPicker(day, days) { day = it }
        Field(note, { note = it }, "Wie war es? (optional)", singleLine = false, minLines = 2, maxLines = 6, keyboard = KeyboardOptions(KeyboardCapitalization.Sentences))
        PhotoLine(photo) { photo = it }
        parts.forEach { p -> SwitchRow("Auch „${p.name}“ merken", p.id in also) { on -> if (on) also += p.id!! else also -= p.id!! } }
        PillButton("Festhalten", Modifier.fillMaxWidth(), Ic.CircleCheck, loading = busy) {
            busy = true
            app.scope.launch {
                runCatching {
                    val at = if (day == LocalDate.now()) Instant.now() else day.atTime(LocalTime.of(18, 0)).atZone(ZoneId.systemDefault()).toInstant()
                    val up = photo?.let { withContext(Dispatchers.IO) { photoUpload(ctx, it) } }
                    app.store.cooked(r.id, r.slug, at, note.trim(), up)
                    parts.filter { it.id in also && it.slug.isNotEmpty() }.forEach { p -> runCatching { app.store.cooked(p.id!!, p.slug, at, "Für ${r.name}") } }
                }.onSuccess { app.store.touchRecipes(); app.store.say("Gemerkt, guten Appetit!"); tray.close() }.onFailure(app.store::fail)
                busy = false
            }
        }
    }
}

/** Ein Foto dazulegen: Kamera, Galerie oder das gewählte Bild mit X. */
@Composable
internal fun PhotoLine(photo: Any?, onPick: (android.net.Uri?) -> Unit) {
    val c = MaterialTheme.colorScheme
    val pick = rememberPhotoPicker { onPick(it) }
    if (photo != null) Box(Modifier.fillMaxWidth()) {
        AsyncImage(photo, null, Modifier.fillMaxWidth().heightIn(max = 200.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
        RoundButton(Ic.X, "Foto entfernen", Modifier.align(Alignment.TopEnd).padding(8.dp), container = c.inverseSurface, tint = c.inverseOnSurface, size = 32.dp) { onPick(null) }
    } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PillButton("Kamera", Modifier.weight(1f), Ic.Camera, container = c.surfaceContainerHigh, content = c.onSurface, onClick = pick.camera)
        PillButton("Galerie", Modifier.weight(1f), Ic.Image, container = c.surfaceContainerHigh, content = c.onSurface, onClick = pick.gallery)
    }
}
