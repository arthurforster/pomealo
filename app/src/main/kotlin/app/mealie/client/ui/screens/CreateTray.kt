package app.mealie.client.ui.screens

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.ImportState
import app.mealie.client.data.ServerVersion
import app.mealie.client.data.rememberPickFile
import app.mealie.client.data.supports
import app.mealie.client.data.txt
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.BackTitle
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.IconTile
import app.mealie.client.ui.theme.Tile

/** What another app handed over through the share menu. */
data class SharedInput(val text: String?, val uris: List<Uri>)

internal enum class CreateMode(@param:StringRes val title: Int, @param:StringRes val hint: Int?) {
    Link(R.string.create_link, null),
    Photo(R.string.create_photo, R.string.create_ai_hint),
    Doc(R.string.create_document, R.string.create_ai_hint),
    Text(R.string.create_text, R.string.create_text_hint),
    Blank(R.string.create_blank, R.string.create_blank_hint),
    Links(R.string.create_links, R.string.create_links_hint),
    Code(R.string.create_code, R.string.create_code_hint);

    /** Nothing but the AI can read these. */
    val needsAi
        get() = this == Photo || this == Doc || this == Text
}

/** [depth] sets the direction the pages slide in. */
private sealed class CreatePage(val depth: Int) {
    data object Menu : CreatePage(0)

    data object More : CreatePage(1)

    data class Form(val mode: CreateMode) : CreatePage(2)

    data class Progress(val state: ImportState) : CreatePage(3)
}

internal val WebAddress = Regex("""https?://\S+""")

private fun modeFor(input: SharedInput) =
    when {
        input.uris.isNotEmpty() -> CreateMode.Photo
        input.text?.contains(WebAddress) == true -> CreateMode.Link
        else -> CreateMode.Text
    }

/** All ways to a new recipe. [input] is there when another app shared something. */
@Composable
fun CreateTray(input: SharedInput?) {
    val app = LocalApp.current
    val state by app.imports.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var mode by rememberSaveable { mutableStateOf(input?.let(::modeFor)) }
    var files by remember {
        mutableStateOf(input?.uris.orEmpty().map { attachmentOf(context, it) })
    }
    var more by rememberSaveable { mutableStateOf(false) }
    // The import goes on behind the tray; opening it leads straight to how things stand.
    val chosen = mode
    val page =
        when {
            state !is ImportState.Idle -> CreatePage.Progress(state)
            chosen != null -> CreatePage.Form(chosen)
            more -> CreatePage.More
            else -> CreatePage.Menu
        }
    // Whoever has seen a result or an error and closed the tray starts afresh next time.
    DisposableEffect(Unit) { onDispose { if (!app.imports.busy) app.imports.reset() } }
    fun startOver() {
        mode = null
        files = emptyList()
    }

    AnimatedContent(
        page,
        Modifier.fillMaxWidth(),
        contentKey = { if (it is CreatePage.Progress) it.state::class else it },
        label = "create",
        transitionSpec = {
            val d = if (targetState.depth >= initialState.depth) ahead else -ahead
            (slideInHorizontally(Springs.offset) { d * it / 4 } +
                fadeIn(Springs.fade()) +
                scaleIn(Springs.smooth(), 0.96f)) togetherWith
                (slideOutHorizontally(Springs.offset) { -d * it / 4 } +
                    fadeOut(Springs.fade()) +
                    scaleOut(Springs.smooth(), 0.96f)) using
                SizeTransform(false) { _, _ -> Springs.size }
        },
    ) { shown ->
        when (shown) {
            CreatePage.Menu ->
                CreateMenu({ more = true }) {
                    files = emptyList()
                    mode = it
                }
            CreatePage.More -> MoreWays({ more = false }) { mode = it }
            is CreatePage.Form ->
                CreateForm(
                    shown.mode,
                    files,
                    { files = it },
                    input?.text.orEmpty(),
                ) {
                    startOver()
                }
            is CreatePage.Progress ->
                ImportProgress(shown.state) {
                    startOver()
                    app.imports.reset()
                }
        }
    }
}

@Composable
internal fun canImportWithAi(): Boolean {
    val server by LocalApp.current.session.serverText.collectAsStateWithLifecycle()
    return ServerVersion.parse(server) supports Feature.AiImport
}

@Composable
private fun CreateMenu(more: () -> Unit, pick: (CreateMode) -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val ai by app.store.ai.collectAsStateWithLifecycle()
    val canAi = canImportWithAi()
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(24.dp)) {
        TrayTitle(stringResource(R.string.create_title))
        // Without AI import only links and writing remain; the other tiles would lead nowhere.
        if (!canAi) {
            WithoutAi(pick)
            return@Column
        }
        AiTiles(pick)
        MenuRow(Ic.Pencil, stringResource(R.string.create_write), chevron = true) {
            pick(CreateMode.Blank)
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
private fun ColumnScope.WithoutAi(pick: (CreateMode) -> Unit) {
    BigTile(
        Ic.Link,
        stringResource(R.string.create_tile_link),
        stringResource(R.string.create_tile_link_sub),
        Tile.Blue,
        Modifier.padding(bottom = 8.dp),
    ) {
        pick(CreateMode.Link)
    }
    MenuRow(Ic.Pencil, stringResource(R.string.create_write), chevron = true) {
        pick(CreateMode.Blank)
    }
    Text(
        stringResource(R.string.create_ai_later, Feature.AiImport.since),
        Modifier.padding(top = 10.dp),
        MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

/** Photo, link, text and document as four large tiles. */
@Composable
private fun ColumnScope.AiTiles(pick: (CreateMode) -> Unit) {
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
            pick(CreateMode.Photo)
        }
        BigTile(
            Ic.Link,
            stringResource(R.string.create_tile_video),
            stringResource(R.string.create_tile_video_sub),
            Tile.Blue,
            Modifier.weight(1f).fillMaxHeight(),
        ) {
            pick(CreateMode.Link)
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
            pick(CreateMode.Text)
        }
        BigTile(
            Ic.FileText,
            stringResource(R.string.create_tile_document),
            stringResource(R.string.create_tile_document_sub),
            Tile.Green,
            Modifier.weight(1f).fillMaxHeight(),
        ) {
            pick(CreateMode.Doc)
        }
    }
}

/** The less common ways in: many links, page source, recipe archive. */
@Composable
private fun MoreWays(back: () -> Unit, pick: (CreateMode) -> Unit) {
    val app = LocalApp.current
    val zip = rememberPickFile { file ->
        app.imports.start(txt(R.string.import_reading_archive)) { app.api.importZip(file) }
    }
    Column(Modifier.padding(24.dp)) {
        BackTitle(stringResource(R.string.create_more), back)
        MenuRow(
            Ic.ListPlus,
            stringResource(R.string.create_many_links),
            sub = stringResource(R.string.create_many_links_sub),
            chevron = true,
        ) {
            pick(CreateMode.Links)
        }
        MenuRow(
            Ic.Code,
            stringResource(R.string.create_code_row),
            sub = stringResource(R.string.create_code_row_sub),
            chevron = true,
        ) {
            pick(CreateMode.Code)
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
    color: Color,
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
