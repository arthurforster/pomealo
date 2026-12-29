package app.mealie.client.ui.screens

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
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.ImportState
import app.mealie.client.data.MealieApi
import app.mealie.client.data.ServerVersion
import app.mealie.client.data.Upload
import app.mealie.client.data.json
import app.mealie.client.data.plural
import app.mealie.client.data.rememberPickFile
import app.mealie.client.data.str
import app.mealie.client.data.supports
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.DishImage
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Confetti
import app.mealie.client.ui.motion.LightOrb
import app.mealie.client.ui.motion.MorphText
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.route
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.IconTile
import app.mealie.client.ui.theme.Tile
import coil3.compose.AsyncImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

data class SharedInput(val text: String?, val uris: List<Uri>)

private data class Attachment(val uri: Uri, val name: String, val mime: String) {
    val isImage
        get() = mime.startsWith("image/")
}

private enum class Mode(@param:StringRes val title: Int, @param:StringRes val hint: Int?) {
    Link(R.string.create_link, null),
    Photo(R.string.create_photo, R.string.create_ai_hint),
    Doc(R.string.create_document, R.string.create_ai_hint),
    Text(R.string.create_text, R.string.create_text_hint),
    Blank(R.string.create_blank, R.string.create_blank_hint),
    Links(R.string.create_links, R.string.create_links_hint),
    Code(R.string.create_code, R.string.create_code_hint),
}

private sealed interface Page {
    data object Menu : Page

    data object More : Page

    data class Compose(val mode: Mode) : Page

    data class Run(val s: ImportState) : Page
}

private val URL = Regex("""https?://\S+""")

@Composable
fun CreateTray(input: SharedInput?) {
    val app = LocalApp.current
    val state by app.imports.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var mode by rememberSaveable {
        mutableStateOf<Mode?>(
            input?.let {
                if (it.uris.isNotEmpty()) Mode.Photo
                else if (it.text?.contains(URL) == true) Mode.Link else Mode.Text
            }
        )
    }
    var files by remember { mutableStateOf(input?.uris.orEmpty().map { describe(ctx, it) }) }
    var more by rememberSaveable { mutableStateOf(false) }
    // Hinter dem Tray läuft der Import weiter – beim Öffnen landet man direkt beim Stand der Dinge.
    val page: Page =
        if (state !is ImportState.Idle) Page.Run(state)
        else mode?.let { Page.Compose(it) } ?: if (more) Page.More else Page.Menu
    // Wer ein Ergebnis oder einen Fehler gesehen und geschlossen hat, startet beim nächsten Mal
    // frisch.
    DisposableEffect(Unit) { onDispose { if (!app.imports.busy) app.imports.reset() } }
    fun depth(p: Page) =
        when (p) {
            Page.Menu -> 0
            Page.More -> 1
            is Page.Compose -> 2
            is Page.Run -> 3
        }

    AnimatedContent(
        page,
        Modifier.fillMaxWidth(),
        contentKey = { p -> if (p is Page.Run) p.s::class else p },
        label = "create",
        transitionSpec = {
            val d = if (depth(targetState) >= depth(initialState)) ahead else -ahead
            (slideInHorizontally(Springs.offset) { d * it / 4 } +
                fadeIn(Springs.fade()) +
                scaleIn(Springs.smooth(), 0.96f)) togetherWith
                (slideOutHorizontally(Springs.offset) { -d * it / 4 } +
                    fadeOut(Springs.fade()) +
                    scaleOut(Springs.smooth(), 0.96f)) using
                SizeTransform(false) { _, _ -> Springs.size }
        },
    ) { p ->
        when (p) {
            Page.Menu ->
                Menu({ more = true }) { m, f ->
                    files = f
                    mode = m
                }
            Page.More -> More({ more = false }) { mode = it }
            is Page.Compose ->
                Compose(p.mode, files, { files = it }, input?.text.orEmpty()) {
                    mode = null
                    files = emptyList()
                }
            is Page.Run ->
                Run(p.s) {
                    mode = null
                    files = emptyList()
                    app.imports.reset()
                }
        }
    }
}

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
        TrayTitle(stringResource(R.string.create_title))
        // Ohne KI-Import bleiben Link und Selbstschreiben; die übrigen Kacheln würden nur ins Leere
        // führen.
        if (!canAi) {
            BigTile(
                Ic.Link,
                stringResource(R.string.create_tile_link),
                stringResource(R.string.create_tile_link_sub),
                Tile.Blue,
                Modifier.padding(bottom = 8.dp),
            ) {
                pick(Mode.Link, emptyList())
            }
            MenuRow(Ic.Pencil, stringResource(R.string.create_write), chevron = true) {
                pick(Mode.Blank, emptyList())
            }
            Text(
                stringResource(R.string.create_ai_later, Feature.AiImport.since),
                Modifier.padding(top = 10.dp),
                c.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            return@Column
        }
        Row(
            Modifier.height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BigTile(
                Ic.Camera,
                stringResource(R.string.create_tile_photo),
                stringResource(R.string.create_tile_photo_sub),
                Tile.Orange,
                Modifier.weight(1f).fillMaxHeight(),
            ) {
                pick(Mode.Photo, emptyList())
            }
            BigTile(
                Ic.Link,
                stringResource(R.string.create_tile_video),
                stringResource(R.string.create_tile_video_sub),
                Tile.Blue,
                Modifier.weight(1f).fillMaxHeight(),
            ) {
                pick(Mode.Link, emptyList())
            }
        }
        Row(
            Modifier.padding(top = 12.dp, bottom = 8.dp).height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BigTile(
                Ic.WandSparkles,
                stringResource(R.string.create_tile_text),
                stringResource(R.string.create_tile_text_sub),
                Tile.Violet,
                Modifier.weight(1f).fillMaxHeight(),
            ) {
                pick(Mode.Text, emptyList())
            }
            BigTile(
                Ic.FileText,
                stringResource(R.string.create_tile_document),
                stringResource(R.string.create_tile_document_sub),
                Tile.Green,
                Modifier.weight(1f).fillMaxHeight(),
            ) {
                pick(Mode.Doc, emptyList())
            }
        }
        MenuRow(Ic.Pencil, stringResource(R.string.create_write), chevron = true) {
            pick(Mode.Blank, emptyList())
        }
        MenuRow(
            Ic.FolderOpen,
            stringResource(R.string.create_more),
            sub = stringResource(R.string.create_more_sub),
            chevron = true,
            onClick = more,
        )
        if (ai?.aiEnabled == false)
            MenuRow(
                Ic.Sparkles,
                stringResource(R.string.create_ai_setup),
                c.primary,
                stringResource(R.string.create_ai_setup_sub),
            ) {
                tray.close()
                nav.go(Route.Ai)
            }
    }
}

@Composable
private fun More(back: () -> Unit, pick: (Mode) -> Unit) {
    val app = LocalApp.current
    val zip = rememberPickFile { f ->
        app.imports.start(txt(R.string.import_reading_archive)) { app.api.importZip(f) }
    }
    Column(Modifier.padding(24.dp)) {
        BackTitle(stringResource(R.string.create_more), back)
        MenuRow(
            Ic.ListPlus,
            stringResource(R.string.create_many_links),
            sub = stringResource(R.string.create_many_links_sub),
            chevron = true,
        ) {
            pick(Mode.Links)
        }
        MenuRow(
            Ic.Code,
            stringResource(R.string.create_code_row),
            sub = stringResource(R.string.create_code_row_sub),
            chevron = true,
        ) {
            pick(Mode.Code)
        }
        MenuRow(
            Ic.FileArchive,
            stringResource(R.string.create_archive),
            sub = stringResource(R.string.create_archive_sub),
            chevron = true,
        ) {
            zip(
                arrayOf(
                    "application/zip",
                    "application/x-zip-compressed",
                    "application/octet-stream",
                )
            )
        }
    }
}

@Composable
private fun BigTile(
    icon: ImageVector,
    text: String,
    sub: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier
            .pressable(scale = 0.94f, onClick = onClick)
            .background(c.surfaceContainer, CardShape)
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        IconTile(icon, color)
        Text(text, Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleMedium)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    }
}

@Composable
private fun Compose(
    mode: Mode,
    files: List<Attachment>,
    setFiles: (List<Attachment>) -> Unit,
    prefill: String,
    back: () -> Unit,
) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    val ai by app.store.ai.collectAsStateWithLifecycle()
    var text by rememberSaveable {
        mutableStateOf(if (mode == Mode.Link) URL.find(prefill)?.value.orEmpty() else prefill)
    }
    var translate by rememberSaveable { mutableStateOf(true) }
    var organize by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    fun add(uris: List<Uri>) =
        setFiles((files + uris.map { describe(ctx, it) }).distinctBy { it.uri }.take(10))

    var shot by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            if (ok) shot?.let { add(listOf(it)) }
        }
    val gallery =
        rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) {
            add(it)
        }
    val docs =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
            add(it)
        }
    fun photo() {
        val f = File(ctx.cacheDir, "shots").apply { mkdirs() }.resolve("${UUID.randomUUID()}.jpg")
        val u = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        shot = u
        runCatching { camera.launch(u) }.onFailure { app.store.say(R.string.file_no_camera) }
    }
    LaunchedEffect(Unit) {
        if (mode != Mode.Photo && mode != Mode.Doc && text.isEmpty()) {
            delay(260)
            runCatching { focus.requestFocus() }
        }
    }

    // Reine Links holt Mealie auch ohne KI; mit Übersetzung oder Anhängen übernimmt die KI.
    val url =
        if (mode == Mode.Link)
            URL.find(text.trim())?.value
                ?: text
                    .trim()
                    .takeIf { it.contains('.') && !it.contains(' ') }
                    ?.let { "https://$it" }
        else null
    val canAi = canImportWithAi()
    val aiOn = ai?.aiEnabled == true && canAi
    val links =
        if (mode == Mode.Links)
            URL.findAll(text).map { it.value.trimEnd(',', ';') }.distinct().toList()
        else emptyList()
    val sort = remember { Sorting() }
    val source = rememberPickFile { f ->
        scope.launch {
            runCatching {
                    withContext(Dispatchers.IO) {
                        ctx.contentResolver.openInputStream(f.uri)!!.use {
                            it.readBytes().decodeToString()
                        }
                    }
                }
                .onSuccess { text = it }
                .onFailure { app.store.say(R.string.create_file_unreadable) }
        }
    }
    val language = stringResource(R.string.create_translate_to)
    val needsAi = mode == Mode.Photo || mode == Mode.Doc || mode == Mode.Text
    val ready =
        when (mode) {
            Mode.Link -> url != null
            Mode.Photo,
            Mode.Doc -> files.isNotEmpty()
            Mode.Text,
            Mode.Blank -> text.trim().length > 2
            Mode.Links -> links.isNotEmpty()
            Mode.Code -> text.trim().length > 20
        } && (!needsAi || aiOn)

    fun go() {
        busy = true
        when (mode) {
            Mode.Blank ->
                app.scope.launch {
                    runCatching { app.api.createRecipe(text.trim()) }
                        .onSuccess { slug ->
                            app.store.touchRecipes()
                            tray.close()
                            nav.go(Route.Edit(slug))
                        }
                        .onFailure {
                            app.store.fail(it)
                            busy = false
                        }
                }
            Mode.Links ->
                app.scope.launch {
                    runCatching {
                        app.api.call(
                            "POST",
                            "recipes/create/url/bulk",
                            json(
                                "imports" to
                                    links.map {
                                        json(
                                            "url" to it,
                                            "categories" to sort.categories.toList(),
                                            "tags" to sort.tags.toList(),
                                        )
                                    }
                            ),
                        ) as JsonObject
                    }
                        .onSuccess { r ->
                            tray.close()
                            app.store.say(plural(R.plurals.create_fetching, links.size))
                            nav.go(Route.Panel(Route.Sub.Report, r.str("reportId")))
                        }
                        .onFailure {
                            app.store.fail(it)
                            busy = false
                        }
                }
            Mode.Code ->
                app.imports.start(txt(R.string.import_reading_code)) {
                    app.api.importCode(text, null, organize)
                }
            Mode.Link ->
                app.imports.start(txt(R.string.import_opening_page)) {
                    app.api.importUrl(url!!, organize)
                }
            else -> {
                val list = files
                val note = text
                val lang = if (translate) language else null
                val org = organize
                app.imports.start(
                    txt(
                        if (list.any { it.isImage }) R.string.import_preparing_photos
                        else R.string.import_preparing
                    )
                ) {
                    val up =
                        withContext(Dispatchers.IO) { list.map { it.isImage to load(app, it) } }
                    app.api.importAi(
                        note,
                        null,
                        up.filter { it.first }.map { it.second },
                        up.filterNot { it.first }.map { it.second },
                        lang,
                        org,
                    )
                }
            }
        }
    }

    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            RoundButton(
                Ic.ArrowLeft,
                stringResource(R.string.action_back),
                size = 42.dp,
                onClick = back,
            )
            Text(stringResource(mode.title), style = MaterialTheme.typography.headlineMedium)
        }
        if (mode == Mode.Photo)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    stringResource(R.string.create_take_photo),
                    Modifier.weight(1f),
                    Ic.Camera,
                    container = c.primaryContainer,
                    content = c.onPrimaryContainer,
                ) {
                    photo()
                }
                PillButton(
                    stringResource(R.string.create_gallery),
                    Modifier.weight(1f),
                    Ic.Image,
                    container = c.surfaceContainerHigh,
                    content = c.onSurface,
                ) {
                    gallery.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            }
        if (mode == Mode.Doc)
            PillButton(
                stringResource(R.string.create_choose_file),
                Modifier.fillMaxWidth(),
                Ic.FileText,
                container = c.primaryContainer,
                content = c.onPrimaryContainer,
            ) {
                docs.launch(DOC_TYPES)
            }
        if (mode == Mode.Code)
            PillButton(
                stringResource(R.string.create_choose_file),
                Modifier.fillMaxWidth(),
                Ic.FileText,
                container = c.primaryContainer,
                content = c.onPrimaryContainer,
            ) {
                source(arrayOf("text/*", "application/json", "application/xhtml+xml"))
            }
        AnimatedVisibility(
            files.isNotEmpty(),
            enter = expandVertically(Springs.size) + fadeIn(),
            exit = shrinkVertically(Springs.size) + fadeOut(),
        ) {
            LazyRow(
                Modifier.bleed(24),
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(files, key = { it.uri.toString() }) { f ->
                    Box(
                        Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade())
                            .size(104.dp)
                    ) {
                        if (f.isImage)
                            AsyncImage(
                                f.uri,
                                null,
                                Modifier.size(104.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(c.surfaceContainerHigh),
                                contentScale = ContentScale.Crop,
                            )
                        else
                            Column(
                                Modifier.size(104.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(c.surfaceContainerHigh)
                                    .padding(12.dp),
                                Arrangement.SpaceBetween,
                            ) {
                                Icon(Ic.FileText, null, Modifier.size(22.dp), c.primary)
                                Text(
                                    f.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        RoundButton(
                            Ic.X,
                            stringResource(R.string.action_remove),
                            Modifier.align(Alignment.TopEnd).padding(6.dp),
                            container = c.inverseSurface,
                            tint = c.inverseOnSurface,
                            size = 26.dp,
                        ) {
                            setFiles(files - f)
                        }
                    }
                }
            }
        }
        Field(
            text,
            { text = it },
            mode.hint?.let { stringResource(it) } ?: "https://…",
            Modifier.focusRequester(focus),
            icon =
                when (mode) {
                    Mode.Link -> Ic.Link
                    Mode.Blank -> Ic.CookingPot
                    else -> null
                },
            singleLine = mode == Mode.Link || mode == Mode.Blank,
            minLines = if (mode == Mode.Text || mode == Mode.Links || mode == Mode.Code) 4 else 1,
            maxLines = if (mode == Mode.Link || mode == Mode.Blank) 1 else 8,
            trailing =
                if (
                    (mode == Mode.Link ||
                        mode == Mode.Text ||
                        mode == Mode.Links ||
                        mode == Mode.Code) && text.isEmpty()
                ) {
                    {
                        Text(
                            stringResource(R.string.create_paste),
                            pressIcon {
                                (ctx.getSystemService(Context.CLIPBOARD_SERVICE)
                                        as ClipboardManager)
                                    .primaryClip
                                    ?.getItemAt(0)
                                    ?.coerceToText(ctx)
                                    ?.toString()
                                    ?.let {
                                        text =
                                            if (mode == Mode.Link) URL.find(it)?.value ?: it else it
                                    }
                            },
                            c.primary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else null,
        )
        if (mode == Mode.Link)
            Text(
                if (ai?.audioProviderEnabled == true || aiOn)
                    stringResource(R.string.create_link_ai)
                else stringResource(R.string.create_link_plain),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
            )
        if (mode == Mode.Links) SortingChips(sort)
        if (
            mode != Mode.Blank &&
                mode != Mode.Links &&
                (aiOn || mode == Mode.Link || mode == Mode.Code)
        )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (mode != Mode.Link && mode != Mode.Code)
                    Chip(
                        stringResource(R.string.create_translate),
                        translate,
                        icon = Ic.Languages,
                    ) {
                        translate = !translate
                    }
                Chip(stringResource(R.string.create_with_tags), organize, icon = Ic.Tags) {
                    organize = !organize
                }
            }
        if (needsAi && !canAi)
            Text(
                stringResource(R.string.create_ai_later, Feature.AiImport.since),
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant,
            )
        else if (needsAi && ai != null && !aiOn)
            AiHint {
                tray.close()
                nav.go(Route.Ai)
            }
        PillButton(
            if (mode == Mode.Blank) stringResource(R.string.create_button)
            else if (mode == Mode.Links)
                (if (links.size < 2) stringResource(R.string.create_button_fetch_none)
                else
                    pluralStringResource(
                        R.plurals.create_button_fetch_many,
                        links.size,
                        links.size,
                    ))
            else if (mode == Mode.Link || mode == Mode.Code)
                stringResource(R.string.create_button_fetch)
            else stringResource(R.string.create_button_ai),
            Modifier.fillMaxWidth(),
            if (needsAi) Ic.Sparkles else null,
            ready,
            busy,
        ) {
            go()
        }
    }
}

@Composable
private fun AiHint(onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .pressable(onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(c.tertiaryContainer)
            .padding(18.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Icon(Ic.Plug, null, Modifier.size(22.dp), c.onTertiaryContainer)
        Text(
            stringResource(R.string.create_needs_provider),
            Modifier.weight(1f),
            c.onTertiaryContainer,
            style = MaterialTheme.typography.bodyMedium,
        )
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
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterHorizontally,
        ) {
            when (s) {
                is ImportState.Working -> {
                    LightOrb(Modifier.padding(vertical = 6.dp).size(210.dp))
                    MorphText(
                        s.message.text().trimEnd('.', '…'),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        stringResource(R.string.create_wait),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    PillButton(
                        stringResource(R.string.create_background),
                        Modifier.fillMaxWidth(),
                        container = c.surfaceContainerHigh,
                        content = c.onSurface,
                    ) {
                        tray.close()
                    }
                }
                is ImportState.Done -> {
                    val r = s.recipe
                    val pop = remember { Animatable(0.6f) }
                    LaunchedEffect(Unit) { pop.animateTo(1f, Springs.bouncy()) }
                    Box(
                        Modifier.graphicsLayer {
                                scaleX = pop.value
                                scaleY = pop.value
                                rotationZ = (1f - pop.value) * -12f
                            }
                            .fillMaxWidth()
                            .aspectRatio(1.35f)
                            .clip(CardShape)
                    ) {
                        DishImage(
                            r.id,
                            r.image,
                            Modifier.matchParentSize(),
                            MealieApi.ImageSize.Full,
                            r.name,
                        )
                    }
                    Text(
                        r.name,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(
                            R.string.create_done_counts,
                            pluralStringResource(
                                R.plurals.create_done_ingredients,
                                r.recipeIngredient.size,
                                r.recipeIngredient.size,
                            ),
                            pluralStringResource(
                                R.plurals.create_done_steps,
                                r.recipeInstructions.size,
                                r.recipeInstructions.size,
                            ),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                    )
                    PillButton(stringResource(R.string.create_view), Modifier.fillMaxWidth()) {
                        tray.close()
                        app.imports.reset()
                        nav.go(r.route("new"))
                    }
                    PillButton(
                        stringResource(R.string.create_another),
                        Modifier.fillMaxWidth(),
                        container = c.surfaceContainerHigh,
                        content = c.onSurface,
                        onClick = again,
                    )
                }
                is ImportState.Failed -> {
                    val shake = remember { Animatable(0f) }
                    LaunchedEffect(Unit) {
                        shake.animateTo(
                            0f,
                            androidx.compose.animation.core.spring(0.18f, 900f),
                            900f,
                        )
                    }
                    Box(
                        Modifier.padding(top = 10.dp)
                            .graphicsLayer { translationX = shake.value }
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(c.tertiaryContainer),
                        Alignment.Center,
                    ) {
                        Icon(Ic.TriangleAlert, null, Modifier.size(38.dp), c.onTertiaryContainer)
                    }
                    Text(
                        stringResource(R.string.create_failed),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        s.message.text(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    PillButton(
                        stringResource(R.string.create_try_again),
                        Modifier.fillMaxWidth(),
                        onClick = again,
                    )
                }
                ImportState.Idle -> {}
            }
        }
        if (s is ImportState.Done)
            Confetti(
                1,
                listOf(c.primary, c.secondary, c.tertiary, c.tertiaryContainer),
                Modifier.matchParentSize(),
            )
    }
}

private val DOC_TYPES =
    arrayOf(
        "application/pdf",
        "text/plain",
        "text/markdown",
        "text/html",
        "application/rtf",
        "text/rtf",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.oasis.opendocument.text",
    )

private fun describe(ctx: Context, u: Uri): Attachment {
    val name = runCatching {
        ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull()
    return Attachment(
        u,
        name ?: u.lastPathSegment ?: ctx.getString(R.string.create_file),
        ctx.contentResolver.getType(u)
            ?: if (name?.endsWith(".md") == true) "text/markdown" else "application/octet-stream",
    )
}

private fun load(app: MealieApp, a: Attachment): Upload =
    if (a.isImage) photoUpload(app, a.uri)
    else Upload(a.name, a.mime, app.contentResolver.openInputStream(a.uri)!!.use { it.readBytes() })

/** Verkleinert Fotos vor dem Hochladen: 2048 Pixel reichen zum Lesen und sparen Zeit und Kosten. */
fun photoUpload(ctx: Context, u: Uri, limit: Int = 2048): Upload {
    val bmp: Bitmap =
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, u)) {
                d,
                info,
                _ ->
                val m = max(info.size.width, info.size.height)
                if (m > limit)
                    d.setTargetSize(
                        (info.size.width.toLong() * limit / m).toInt().coerceAtLeast(1),
                        (info.size.height.toLong() * limit / m).toInt().coerceAtLeast(1),
                    )
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(u)!!.use {
                android.graphics.BitmapFactory.decodeStream(it, null, o)
            }
            o.inSampleSize =
                generateSequence(1) { it * 2 }
                    .first { max(o.outWidth, o.outHeight) / (it * 2) < limit }
            o.inJustDecodeBounds = false
            val raw =
                ctx.contentResolver.openInputStream(u)!!.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, o)!!
                }
            val turn = runCatching {
                ctx.contentResolver.openInputStream(u)!!.use {
                    android.media
                        .ExifInterface(it)
                        .getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)
                }
            }.getOrDefault(1)
            val deg =
                when (turn) {
                    6 -> 90f
                    3 -> 180f
                    8 -> 270f
                    else -> 0f
                }
            if (deg == 0f) raw
            else
                Bitmap.createBitmap(
                    raw,
                    0,
                    0,
                    raw.width,
                    raw.height,
                    android.graphics.Matrix().apply { postRotate(deg) },
                    true,
                )
        }
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
    return Upload(
        "photo-${UUID.randomUUID().toString().take(8)}.jpg",
        "image/jpeg",
        out.toByteArray(),
    )
}
