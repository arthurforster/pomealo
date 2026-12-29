package app.mealie.client.ui.screens

import app.mealie.client.ui.theme.Tile
import app.mealie.client.ui.theme.IconTile
import app.mealie.client.ui.theme.CardShape
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.MealieApp
import app.mealie.client.data.Feature
import app.mealie.client.data.ImportState
import app.mealie.client.data.MealieApi
import app.mealie.client.data.json
import app.mealie.client.data.rememberPickFile
import app.mealie.client.data.str
import app.mealie.client.ui.components.BackTitle
import kotlinx.serialization.json.JsonObject
import app.mealie.client.data.ServerVersion
import app.mealie.client.data.Upload
import app.mealie.client.data.supports
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.DishImage
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.motion.Confetti
import app.mealie.client.ui.motion.LightOrb
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.route
import app.mealie.client.ui.theme.Ic
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max

data class SharedInput(val text: String?, val uris: List<Uri>)

private data class Attachment(val uri: Uri, val name: String, val mime: String) { val isImage get() = mime.startsWith("image/") }

private enum class Mode(val title: String, val hint: String) {
    Link("Link oder Video", "https://…"), Photo("Foto", "Hinweis für die KI (optional)"), Doc("Dokument", "Hinweis für die KI (optional)"),
    Text("Rezepttext", "Rezept hier einfügen, egal wie unordentlich. Mealie liest Zutaten und Schritte aus."), Blank("Eigenes Rezept", "Wie heißt dein Gericht?"),
    Links("Viele Links", "Ein Link pro Zeile"), Code("HTML oder JSON", "Quelltext der Seite oder Rezept als JSON"),
}

private sealed interface Page { data object Menu : Page; data object More : Page; data class Compose(val mode: Mode) : Page; data class Run(val s: ImportState) : Page }

private val URL = Regex("""https?://\S+""")

@Composable
fun CreateTray(input: SharedInput?) {
    val app = LocalApp.current
    val state by app.imports.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var mode by rememberSaveable { mutableStateOf<Mode?>(input?.let { if (it.uris.isNotEmpty()) Mode.Photo else if (it.text?.contains(URL) == true) Mode.Link else Mode.Text }) }
    var files by remember { mutableStateOf(input?.uris.orEmpty().map { describe(ctx, it) }) }
    var more by rememberSaveable { mutableStateOf(false) }
    // Hinter dem Tray läuft der Import weiter – beim Öffnen landet man direkt beim Stand der Dinge.
    val page: Page = if (state !is ImportState.Idle) Page.Run(state) else mode?.let { Page.Compose(it) } ?: if (more) Page.More else Page.Menu
    // Wer ein Ergebnis oder einen Fehler gesehen und geschlossen hat, startet beim nächsten Mal frisch.
    DisposableEffect(Unit) { onDispose { if (!app.imports.busy) app.imports.reset() } }
    fun depth(p: Page) = when (p) { Page.Menu -> 0; Page.More -> 1; is Page.Compose -> 2; is Page.Run -> 3 }

    AnimatedContent(
        page, Modifier.fillMaxWidth(), contentKey = { p -> if (p is Page.Run) p.s::class else p }, label = "create",
        transitionSpec = {
            val d = if (depth(targetState) >= depth(initialState)) 1 else -1
            (slideInHorizontally(Springs.offset) { d * it / 4 } + fadeIn(Springs.fade()) + scaleIn(Springs.smooth(), 0.96f)) togetherWith
                (slideOutHorizontally(Springs.offset) { -d * it / 4 } + fadeOut(Springs.fade()) + scaleOut(Springs.smooth(), 0.96f)) using SizeTransform(false) { _, _ -> Springs.size }
        },
    ) { p ->
        when (p) {
            Page.Menu -> Menu({ more = true }) { m, f -> files = f; mode = m }
            Page.More -> More({ more = false }) { mode = it }
            is Page.Compose -> Compose(p.mode, files, { files = it }, input?.text.orEmpty()) { mode = null; files = emptyList() }
            is Page.Run -> Run(p.s) { mode = null; files = emptyList(); app.imports.reset() }
        }
    }
}

private val AI_LATER = "Fotos, Texte und Dokumente liest Mealie ab Version ${Feature.AiImport.since}. Aktualisiere deinen Server, dann geht es auch hier."

@Composable
private fun canImportWithAi(): Boolean {
    val server by LocalApp.current.session.serverText.collectAsStateWithLifecycle()
    return ServerVersion.parse(server) supports Feature.AiImport
}

@Composable
private fun Menu(more: () -> Unit, pick: (Mode, List<Attachment>) -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val ai by app.store.ai.collectAsStateWithLifecycle()
    val canAi = canImportWithAi()
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(24.dp)) {
        TrayTitle("Neues Rezept")
        // Ohne KI-Import bleiben Link und Selbstschreiben; die übrigen Kacheln würden nur ins Leere führen.
        if (!canAi) {
            BigTile(Ic.Link, "Link", "Rezept von einer Webseite", Tile.Blue, Modifier.padding(bottom = 8.dp)) { pick(Mode.Link, emptyList()) }
            MenuRow(Ic.Pencil, "Selbst schreiben", chevron = true) { pick(Mode.Blank, emptyList()) }
            Text(AI_LATER, Modifier.padding(top = 10.dp), c.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigTile(Ic.Camera, "Foto", "Kochbuch, Zettel", Tile.Orange, Modifier.weight(1f)) { pick(Mode.Photo, emptyList()) }
            BigTile(Ic.Link, "Link, Video", "Webseite, TikTok", Tile.Blue, Modifier.weight(1f)) { pick(Mode.Link, emptyList()) }
        }
        Row(Modifier.padding(top = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigTile(Ic.WandSparkles, "Text", "Rezept einfügen", Tile.Violet, Modifier.weight(1f)) { pick(Mode.Text, emptyList()) }
            BigTile(Ic.FileText, "Dokument", "PDF, Word, Text", Tile.Green, Modifier.weight(1f)) { pick(Mode.Doc, emptyList()) }
        }
        MenuRow(Ic.Pencil, "Selbst schreiben", chevron = true) { pick(Mode.Blank, emptyList()) }
        MenuRow(Ic.FolderOpen, "Weitere Wege", sub = "Viele Links, Quelltext, Mealie-Archiv", chevron = true, onClick = more)
        if (ai?.aiEnabled == false) MenuRow(Ic.Sparkles, "KI einrichten", c.primary, "Für Fotos, Texte und Videos braucht Mealie einen Anbieter") { tray.close(); nav.go(Route.Ai) }
    }
}

@Composable
private fun More(back: () -> Unit, pick: (Mode) -> Unit) {
    val app = LocalApp.current
    val zip = rememberPickFile { f -> app.imports.start("Archiv wird eingelesen") { app.api.importZip(f) } }
    Column(Modifier.padding(24.dp)) {
        BackTitle("Weitere Wege", back)
        MenuRow(Ic.ListPlus, "Viele Links auf einmal", sub = "Mealie holt sie nacheinander im Hintergrund", chevron = true) { pick(Mode.Links) }
        MenuRow(Ic.Code, "HTML oder JSON", sub = "Wenn eine Seite sich nicht per Link holen lässt", chevron = true) { pick(Mode.Code) }
        MenuRow(Ic.FileArchive, "Mealie-Archiv", sub = "Ein Rezept als Zip-Datei", chevron = true) { zip(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }
    }
}

@Composable
private fun BigTile(icon: ImageVector, text: String, sub: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(modifier.pressable(scale = 0.94f, onClick = onClick).background(c.surfaceContainer, CardShape).fillMaxWidth().padding(16.dp)) {
        IconTile(icon, color)
        Text(text, Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleMedium)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    }
}

@Composable
private fun Compose(mode: Mode, files: List<Attachment>, setFiles: (List<Attachment>) -> Unit, prefill: String, back: () -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    val ai by app.store.ai.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf(if (mode == Mode.Link) URL.find(prefill)?.value.orEmpty() else prefill) }
    var translate by rememberSaveable { mutableStateOf(true) }
    var organize by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    fun add(uris: List<Uri>) = setFiles((files + uris.map { describe(ctx, it) }).distinctBy { it.uri }.take(10))

    var shot by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) shot?.let { add(listOf(it)) } }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { add(it) }
    val docs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { add(it) }
    fun photo() {
        val f = File(ctx.cacheDir, "shots").apply { mkdirs() }.resolve("${UUID.randomUUID()}.jpg")
        val u = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f); shot = u
        runCatching { camera.launch(u) }.onFailure { app.store.say("Keine Kamera-App gefunden") }
    }
    LaunchedEffect(Unit) { if (mode != Mode.Photo && mode != Mode.Doc && text.isEmpty()) { delay(260); runCatching { focus.requestFocus() } } }

    // Reine Links holt Mealie auch ohne KI; mit Übersetzung oder Anhängen übernimmt die KI.
    val url = if (mode == Mode.Link) URL.find(text.trim())?.value ?: text.trim().takeIf { it.contains('.') && !it.contains(' ') }?.let { "https://$it" } else null
    val canAi = canImportWithAi()
    val aiOn = ai?.aiEnabled == true && canAi
    val links = if (mode == Mode.Links) URL.findAll(text).map { it.value.trimEnd(',', ';') }.distinct().toList() else emptyList()
    val sort = remember { Sorting() }
    val source = rememberPickFile { f -> scope.launch { runCatching { withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(f.uri)!!.use { it.readBytes().decodeToString() } } }.onSuccess { text = it }.onFailure { app.store.say("Die Datei ließ sich nicht öffnen") } } }
    val needsAi = mode == Mode.Photo || mode == Mode.Doc || mode == Mode.Text
    val ready = when (mode) {
        Mode.Link -> url != null; Mode.Photo, Mode.Doc -> files.isNotEmpty(); Mode.Text, Mode.Blank -> text.trim().length > 2; Mode.Links -> links.isNotEmpty(); Mode.Code -> text.trim().length > 20
    } && (!needsAi || aiOn)

    fun go() {
        busy = true
        when (mode) {
            Mode.Blank -> app.scope.launch {
                runCatching { app.api.createRecipe(text.trim()) }
                    .onSuccess { slug -> app.store.touchRecipes(); tray.close(); nav.go(Route.Edit(slug)) }
                    .onFailure { app.store.fail(it); busy = false }
            }
            Mode.Links -> app.scope.launch {
                runCatching {
                    app.api.call("POST", "recipes/create/url/bulk", json("imports" to links.map { json("url" to it, "categories" to sort.categories.toList(), "tags" to sort.tags.toList()) })) as JsonObject
                }.onSuccess { r -> tray.close(); app.store.say("Mealie holt ${links.size} ${if (links.size == 1) "Rezept" else "Rezepte"}"); nav.go(Route.Panel(Route.Sub.Report, r.str("reportId"))) }
                    .onFailure { app.store.fail(it); busy = false }
            }
            Mode.Code -> app.imports.start("Quelltext wird gelesen") { app.api.importCode(text, null, organize) }
            Mode.Link -> app.imports.start("Seite wird geöffnet") { app.api.importUrl(url!!, organize) }
            else -> {
                val list = files; val note = text; val lang = if (translate) "Deutsch" else null; val org = organize
                app.imports.start(if (list.any { it.isImage }) "Fotos werden vorbereitet" else "Rezept wird vorbereitet") {
                    val up = withContext(Dispatchers.IO) { list.map { it.isImage to load(app, it) } }
                    app.api.importAi(note, null, up.filter { it.first }.map { it.second }, up.filterNot { it.first }.map { it.second }, lang, org)
                }
            }
        }
    }

    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RoundButton(Ic.ArrowLeft, "Zurück", size = 42.dp, onClick = back)
            Text(mode.title, style = MaterialTheme.typography.headlineMedium)
        }
        if (mode == Mode.Photo) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Aufnehmen", Modifier.weight(1f), Ic.Camera, container = c.primaryContainer, content = c.onPrimaryContainer) { photo() }
            PillButton("Galerie", Modifier.weight(1f), Ic.Image, container = c.surfaceContainerHigh, content = c.onSurface) { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        }
        if (mode == Mode.Doc) PillButton("Datei auswählen", Modifier.fillMaxWidth(), Ic.FileText, container = c.primaryContainer, content = c.onPrimaryContainer) { docs.launch(DOC_TYPES) }
        if (mode == Mode.Code) PillButton("Datei auswählen", Modifier.fillMaxWidth(), Ic.FileText, container = c.primaryContainer, content = c.onPrimaryContainer) { source(arrayOf("text/*", "application/json", "application/xhtml+xml")) }
        AnimatedVisibility(files.isNotEmpty(), enter = expandVertically(Springs.size) + fadeIn(), exit = shrinkVertically(Springs.size) + fadeOut()) {
            LazyRow(Modifier.bleed(24), contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(files, key = { it.uri.toString() }) { f ->
                    Box(Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade()).size(104.dp)) {
                        if (f.isImage) AsyncImage(f.uri, null, Modifier.size(104.dp).clip(RoundedCornerShape(16.dp)).background(c.surfaceContainerHigh), contentScale = ContentScale.Crop)
                        else Column(Modifier.size(104.dp).clip(RoundedCornerShape(16.dp)).background(c.surfaceContainerHigh).padding(12.dp), Arrangement.SpaceBetween) {
                            Icon(Ic.FileText, null, Modifier.size(22.dp), c.primary)
                            Text(f.name, style = MaterialTheme.typography.labelSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        RoundButton(Ic.X, "Entfernen", Modifier.align(Alignment.TopEnd).padding(6.dp), container = c.inverseSurface, tint = c.inverseOnSurface, size = 26.dp) { setFiles(files - f) }
                    }
                }
            }
        }
        Field(
            text, { text = it }, mode.hint, Modifier.focusRequester(focus), icon = when (mode) { Mode.Link -> Ic.Link; Mode.Blank -> Ic.CookingPot; else -> null },
            singleLine = mode == Mode.Link || mode == Mode.Blank, minLines = if (mode == Mode.Text || mode == Mode.Links || mode == Mode.Code) 4 else 1, maxLines = if (mode == Mode.Link || mode == Mode.Blank) 1 else 8,
            trailing = if ((mode == Mode.Link || mode == Mode.Text || mode == Mode.Links || mode == Mode.Code) && text.isEmpty()) { {
                Text("Einfügen", pressIcon {
                    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()?.let { text = if (mode == Mode.Link) URL.find(it)?.value ?: it else it }
                }, c.primary, style = MaterialTheme.typography.labelLarge)
            } } else null,
        )
        if (mode == Mode.Link) Text(
            if (ai?.audioProviderEnabled == true || aiOn) "Rezeptseiten, YouTube, TikTok und Instagram. Fehlen strukturierte Daten, liest die KI mit." else "Klappt mit den meisten Rezeptseiten. Für Videos braucht Mealie einen KI-Anbieter.",
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
        )
        if (mode == Mode.Links) SortingChips(sort)
        if (mode != Mode.Blank && mode != Mode.Links && (aiOn || mode == Mode.Link || mode == Mode.Code)) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mode != Mode.Link && mode != Mode.Code) Chip("Auf Deutsch", translate, icon = Ic.Languages) { translate = !translate }
            Chip("Tags anlegen", organize, icon = Ic.Tags) { organize = !organize }
        }
        if (needsAi && !canAi) Text(AI_LATER, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        else if (needsAi && ai != null && !aiOn) AiHint { tray.close(); nav.go(Route.Ai) }
        PillButton(if (mode == Mode.Blank) "Rezept anlegen" else if (mode == Mode.Links) (if (links.size < 2) "Rezepte holen" else "${links.size} Rezepte holen") else if (mode == Mode.Link || mode == Mode.Code) "Rezept holen" else "Rezept erstellen", Modifier.fillMaxWidth(), if (needsAi) Ic.Sparkles else null, ready, busy) { go() }
    }
}

@Composable
private fun AiHint(onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().pressable(onClick = onClick).clip(RoundedCornerShape(16.dp)).background(c.tertiaryContainer).padding(18.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Icon(Ic.Plug, null, Modifier.size(22.dp), c.onTertiaryContainer)
        Text("Dafür braucht dein Mealie einen KI-Anbieter. Jetzt einrichten.", Modifier.weight(1f), c.onTertiaryContainer, style = MaterialTheme.typography.bodyMedium)
        Icon(Ic.ChevronRight, null, Modifier.size(20.dp), c.onTertiaryContainer)
    }
}

@Composable
private fun Run(s: ImportState, again: () -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    Box {
        Column(Modifier.fillMaxWidth().padding(24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            when (s) {
                is ImportState.Working -> {
                    LightOrb(Modifier.padding(vertical = 6.dp).size(210.dp))
                    MorphText(s.message.trimEnd('.', '…'), style = MaterialTheme.typography.titleLarge)
                    Text("Du kannst weiterstöbern. Sobald es fertig ist, bekommst du Bescheid.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
                    PillButton("Im Hintergrund lassen", Modifier.fillMaxWidth(), container = c.surfaceContainerHigh, content = c.onSurface) { tray.close() }
                }
                is ImportState.Done -> {
                    val r = s.recipe
                    val pop = remember { Animatable(0.6f) }
                    LaunchedEffect(Unit) { pop.animateTo(1f, Springs.bouncy()) }
                    Box(Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value; rotationZ = (1f - pop.value) * -12f }.fillMaxWidth().aspectRatio(1.35f).clip(CardShape)) {
                        DishImage(r.id, r.image, Modifier.matchParentSize(), MealieApi.ImageSize.Full, r.name)
                    }
                    Text(r.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    Text("${r.recipeIngredient.size} Zutaten, ${r.recipeInstructions.size} Schritte", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    PillButton("Rezept ansehen", Modifier.fillMaxWidth()) { tray.close(); app.imports.reset(); nav.go(r.route("new")) }
                    PillButton("Noch eins", Modifier.fillMaxWidth(), container = c.surfaceContainerHigh, content = c.onSurface, onClick = again)
                }
                is ImportState.Failed -> {
                    val shake = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { shake.animateTo(0f, androidx.compose.animation.core.spring(0.18f, 900f), 900f) }
                    Box(Modifier.padding(top = 10.dp).graphicsLayer { translationX = shake.value }.size(92.dp).clip(CircleShape).background(c.tertiaryContainer), Alignment.Center) { Icon(Ic.TriangleAlert, null, Modifier.size(38.dp), c.onTertiaryContainer) }
                    Text("Das hat nicht geklappt", style = MaterialTheme.typography.headlineSmall)
                    Text(s.message, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
                    PillButton("Neuer Versuch", Modifier.fillMaxWidth(), onClick = again)
                }
                ImportState.Idle -> {}
            }
        }
        if (s is ImportState.Done) Confetti(1, listOf(c.primary, c.secondary, c.tertiary, c.tertiaryContainer), Modifier.matchParentSize())
    }
}

private val DOC_TYPES = arrayOf(
    "application/pdf", "text/plain", "text/markdown", "text/html", "application/rtf", "text/rtf", "application/msword",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/vnd.oasis.opendocument.text",
)

private fun describe(ctx: Context, u: Uri): Attachment {
    val name = runCatching { ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } }.getOrNull()
    return Attachment(u, name ?: u.lastPathSegment ?: "Datei", ctx.contentResolver.getType(u) ?: if (name?.endsWith(".md") == true) "text/markdown" else "application/octet-stream")
}

private fun load(app: MealieApp, a: Attachment): Upload =
    if (a.isImage) photoUpload(app, a.uri) else Upload(a.name, a.mime, app.contentResolver.openInputStream(a.uri)!!.use { it.readBytes() })

/** Verkleinert Fotos vor dem Hochladen: 2048 Pixel reichen zum Lesen und sparen Zeit und Kosten. */
fun photoUpload(ctx: Context, u: Uri, limit: Int = 2048): Upload {
    val bmp: Bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, u)) { d, info, _ ->
            val m = max(info.size.width, info.size.height)
            if (m > limit) d.setTargetSize((info.size.width.toLong() * limit / m).toInt().coerceAtLeast(1), (info.size.height.toLong() * limit / m).toInt().coerceAtLeast(1))
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(u)!!.use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
        o.inSampleSize = generateSequence(1) { it * 2 }.first { max(o.outWidth, o.outHeight) / (it * 2) < limit }; o.inJustDecodeBounds = false
        val raw = ctx.contentResolver.openInputStream(u)!!.use { android.graphics.BitmapFactory.decodeStream(it, null, o)!! }
        val turn = runCatching { ctx.contentResolver.openInputStream(u)!!.use { android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1) } }.getOrDefault(1)
        val deg = when (turn) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f }
        if (deg == 0f) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, android.graphics.Matrix().apply { postRotate(deg) }, true)
    }
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
    return Upload("foto-${UUID.randomUUID().toString().take(8)}.jpg", "image/jpeg", out.toByteArray())
}
