package app.mealie.client.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.MealieApp
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.attempt
import app.mealie.client.data.json
import app.mealie.client.data.plural
import app.mealie.client.data.rememberPickFile
import app.mealie.client.data.str
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.Ic
import coil3.compose.AsyncImage
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

/** The page for one way of creating a recipe: input, options and the button that sets it off. */
@Composable
internal fun CreateForm(
    mode: CreateMode,
    files: List<Attachment>,
    setFiles: (List<Attachment>) -> Unit,
    prefill: String,
    back: () -> Unit,
) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val context = LocalContext.current
    val ai by app.store.ai.collectAsStateWithLifecycle()
    val canAi = canImportWithAi()
    val aiOn = ai?.aiEnabled == true && canAi
    var text by rememberSaveable {
        mutableStateOf(
            if (mode == CreateMode.Link) WebAddress.find(prefill)?.value.orEmpty() else prefill
        )
    }
    var translate by rememberSaveable { mutableStateOf(true) }
    var organize by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    val sorting = remember { Sorting() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (mode != CreateMode.Photo && mode != CreateMode.Doc && text.isEmpty()) {
            delay(260)
            runCatching { focus.requestFocus() }
        }
    }
    fun attach(uris: List<Uri>) =
        setFiles((files + uris.map { attachmentOf(context, it) }).distinctBy { it.uri }.take(10))

    // Mealie fetches plain links without AI as well; with attachments the AI takes over.
    val url = if (mode == CreateMode.Link) addressIn(text) else null
    val links = if (mode == CreateMode.Links) addressesIn(text) else emptyList()
    val filled =
        when (mode) {
            CreateMode.Link -> url != null
            CreateMode.Links -> links.isNotEmpty()
            CreateMode.Photo,
            CreateMode.Doc -> files.isNotEmpty()
            CreateMode.Text,
            CreateMode.Blank -> text.trim().length > 2
            CreateMode.Code -> text.trim().length > 20
        }
    val language = stringResource(R.string.create_translate_to)

    fun go() {
        busy = true
        fun failed(e: Throwable) {
            app.store.fail(e)
            busy = false
        }
        when (mode) {
            CreateMode.Blank ->
                app.scope.launch {
                    attempt { app.api.createRecipe(text.trim()) }
                        .onSuccess { slug ->
                            app.store.touchRecipes()
                            tray.close()
                            nav.go(Route.Edit(slug))
                        }
                        .onFailure(::failed)
                }
            CreateMode.Links ->
                app.scope.launch {
                    attempt { importLinks(app, links, sorting) }
                        .onSuccess { report ->
                            tray.close()
                            app.store.say(plural(R.plurals.create_fetching, links.size))
                            nav.go(Route.Panel(Route.Sub.Report, report))
                        }
                        .onFailure(::failed)
                }
            CreateMode.Code ->
                app.imports.start(txt(R.string.import_reading_code)) {
                    app.api.importCode(text, null, organize)
                }
            CreateMode.Link ->
                app.imports.start(txt(R.string.import_opening_page)) {
                    app.api.importUrl(url!!, organize)
                }
            CreateMode.Photo,
            CreateMode.Doc,
            CreateMode.Text ->
                importWithAi(app, text, files, if (translate) language else null, organize)
        }
    }

    Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp)) {
        FormTitle(mode, back)
        when (mode) {
            CreateMode.Photo -> PhotoButtons { attach(it) }
            CreateMode.Doc -> DocumentButton { attach(it) }
            CreateMode.Code -> CodeFileButton { text = it }
            else -> {}
        }
        Attachments(files) { setFiles(files - it) }
        CreateField(mode, text, { text = it }, Modifier.focusRequester(focus))
        if (mode == CreateMode.Link) LinkNote(ai?.audioProviderEnabled == true || aiOn)
        if (mode == CreateMode.Links) SortingChips(sorting)
        val fetches = mode == CreateMode.Link || mode == CreateMode.Code
        if (fetches || mode.needsAi && aiOn)
            ImportOptions(
                if (fetches) null else translate,
                { translate = it },
                organize,
                { organize = it },
            )
        if (mode.needsAi && !canAi)
            Text(
                stringResource(R.string.create_ai_later, Feature.AiImport.since),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        else if (mode.needsAi && ai != null && !aiOn)
            AiHint {
                tray.close()
                nav.go(Route.Ai)
            }
        PillButton(
            buttonText(mode, links.size),
            Modifier.fillMaxWidth(),
            if (mode.needsAi) Ic.Sparkles else null,
            enabled = filled && (!mode.needsAi || aiOn),
            loading = busy,
        ) {
            go()
        }
    }
}

@Composable
private fun FormTitle(mode: CreateMode, back: () -> Unit) =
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

/** What Mealie can fetch from a link depends on whether an AI provider helps. */
@Composable
private fun LinkNote(withAi: Boolean) =
    Text(
        if (withAi) stringResource(R.string.create_link_ai)
        else stringResource(R.string.create_link_plain),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

/** Switches for the import; [translate] is null where only the AI could translate. */
@Composable
private fun ImportOptions(
    translate: Boolean?,
    onTranslate: (Boolean) -> Unit,
    organize: Boolean,
    onOrganize: (Boolean) -> Unit,
) =
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (translate != null)
            Chip(stringResource(R.string.create_translate), translate, icon = Ic.Languages) {
                onTranslate(!translate)
            }
        Chip(stringResource(R.string.create_with_tags), organize, icon = Ic.Tags) {
            onOrganize(!organize)
        }
    }

/** The address in [text], also one typed without https in front. */
private fun addressIn(text: String): String? {
    val typed = text.trim()
    return WebAddress.find(typed)?.value
        ?: typed.takeIf { '.' in it && ' ' !in it }?.let { "https://$it" }
}

private fun addressesIn(text: String): List<String> =
    WebAddress.findAll(text).map { it.value.trimEnd(',', ';') }.distinct().toList()

/** Has Mealie fetch all [links] in the background; returns the id of the report. */
private suspend fun importLinks(app: MealieApp, links: List<String>, sorting: Sorting): String {
    val imports = links.map {
        json(
            "url" to it,
            "categories" to sorting.categories.toList(),
            "tags" to sorting.tags.toList(),
        )
    }
    val answer = app.api.call("POST", "recipes/create/url/bulk", json("imports" to imports))
    return (answer as JsonObject).str("reportId")
}

private fun importWithAi(
    app: MealieApp,
    note: String,
    files: List<Attachment>,
    language: String?,
    organize: Boolean,
) {
    val intro =
        if (files.any { it.isImage }) R.string.import_preparing_photos
        else R.string.import_preparing
    app.imports.start(txt(intro)) {
        val (images, documents) =
            withContext(Dispatchers.IO) {
                files
                    .map { it.isImage to readForUpload(app, it) }
                    .partition { (isImage, _) -> isImage }
            }
        app.api.importAi(
            note,
            null,
            images.map { it.second },
            documents.map { it.second },
            language,
            organize,
        )
    }
}

@Composable
private fun buttonText(mode: CreateMode, links: Int) =
    when (mode) {
        CreateMode.Blank -> stringResource(R.string.create_button)
        CreateMode.Links ->
            if (links < 2) stringResource(R.string.create_button_fetch_none)
            else pluralStringResource(R.plurals.create_button_fetch_many, links, links)
        CreateMode.Link,
        CreateMode.Code -> stringResource(R.string.create_button_fetch)
        else -> stringResource(R.string.create_button_ai)
    }

@Composable
private fun PhotoButtons(onPick: (List<Uri>) -> Unit) {
    val app = LocalApp.current
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    // Where the camera puts its photo; saved because the app may be gone while it is open.
    var shot by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
            if (taken) shot?.let { onPick(listOf(it)) }
        }
    val gallery =
        rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) {
            onPick(it)
        }
    fun takePhoto() {
        val file =
            File(context.cacheDir, "shots").apply { mkdirs() }.resolve("${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        shot = uri
        runCatching { camera.launch(uri) }.onFailure { app.store.say(R.string.file_no_camera) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PillButton(
            stringResource(R.string.create_take_photo),
            Modifier.weight(1f),
            Ic.Camera,
            container = c.primaryContainer,
            content = c.onPrimaryContainer,
        ) {
            takePhoto()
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
}

@Composable
private fun DocumentButton(onPick: (List<Uri>) -> Unit) {
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
            onPick(it)
        }
    ChooseFileButton { picker.launch(DocumentTypes) }
}

/** Reads the source of a page from a file into the text field. */
@Composable
private fun CodeFileButton(onText: (String) -> Unit) {
    val app = LocalApp.current
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val picker = rememberPickFile { file ->
        scope.launch {
            attempt {
                    withContext(Dispatchers.IO) {
                        resolver.openInputStream(file.uri)!!.use {
                            it.readBytes().decodeToString()
                        }
                    }
                }
                .onSuccess(onText)
                .onFailure { app.store.say(R.string.create_file_unreadable) }
        }
    }
    ChooseFileButton { picker(arrayOf("text/*", "application/json", "application/xhtml+xml")) }
}

@Composable
private fun ChooseFileButton(onClick: () -> Unit) =
    PillButton(
        stringResource(R.string.create_choose_file),
        Modifier.fillMaxWidth(),
        Ic.FileText,
        container = MaterialTheme.colorScheme.primaryContainer,
        content = MaterialTheme.colorScheme.onPrimaryContainer,
        onClick = onClick,
    )

@Composable
private fun ColumnScope.Attachments(files: List<Attachment>, onRemove: (Attachment) -> Unit) {
    val c = MaterialTheme.colorScheme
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
            items(files, key = { it.uri.toString() }) { file ->
                Box(
                    Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade())
                        .size(104.dp)
                ) {
                    AttachmentPreview(file)
                    RoundButton(
                        Ic.X,
                        stringResource(R.string.action_remove),
                        Modifier.align(Alignment.TopEnd).padding(6.dp),
                        container = c.inverseSurface,
                        tint = c.inverseOnSurface,
                        size = 26.dp,
                    ) {
                        onRemove(file)
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentPreview(file: Attachment) {
    val c = MaterialTheme.colorScheme
    val tile =
        Modifier.size(104.dp).clip(RoundedCornerShape(16.dp)).background(c.surfaceContainerHigh)
    if (file.isImage) AsyncImage(file.uri, null, tile, contentScale = ContentScale.Crop)
    else
        Column(tile.padding(12.dp), Arrangement.SpaceBetween) {
            Icon(Ic.FileText, null, Modifier.size(22.dp), c.primary)
            Text(
                file.name,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
}

/** The text field every mode has; while empty it offers to paste where that makes sense. */
@Composable
private fun CreateField(
    mode: CreateMode,
    text: String,
    onText: (String) -> Unit,
    modifier: Modifier,
) {
    val oneLine = mode == CreateMode.Link || mode == CreateMode.Blank
    val tall = mode == CreateMode.Text || mode == CreateMode.Links || mode == CreateMode.Code
    val canPaste = text.isEmpty() && (tall || mode == CreateMode.Link)
    Field(
        text,
        onText,
        mode.hint?.let { stringResource(it) } ?: "https://…",
        modifier,
        icon =
            when (mode) {
                CreateMode.Link -> Ic.Link
                CreateMode.Blank -> Ic.CookingPot
                else -> null
            },
        singleLine = oneLine,
        minLines = if (tall) 4 else 1,
        maxLines = if (oneLine) 1 else 8,
        trailing =
            if (!canPaste) null
            else {
                {
                    PasteButton { pasted ->
                        val link =
                            if (mode == CreateMode.Link) WebAddress.find(pasted)?.value else null
                        onText(link ?: pasted)
                    }
                }
            },
    )
}

@Composable
private fun PasteButton(onPaste: (String) -> Unit) {
    val context = LocalContext.current
    Text(
        stringResource(R.string.create_paste),
        pressIcon {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = clipboard.primaryClip?.getItemAt(0)
            clip?.coerceToText(context)?.toString()?.let(onPaste)
        },
        MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.labelLarge,
    )
}

/** Leads to the settings when no AI provider has been set up yet. */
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

private val DocumentTypes =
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
