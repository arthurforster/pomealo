package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Feature
import app.mealie.client.data.Files
import app.mealie.client.data.attempt
import app.mealie.client.data.flag
import app.mealie.client.data.id
import app.mealie.client.data.json
import app.mealie.client.data.name
import app.mealie.client.data.obj
import app.mealie.client.data.rememberSaveAs
import app.mealie.client.data.str
import app.mealie.client.data.supports
import app.mealie.client.data.toJson
import app.mealie.client.data.txt
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Caption
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Group
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.SaveButton
import app.mealie.client.ui.components.SwitchRow
import app.mealie.client.ui.components.TextRow
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.theme.Ic
import java.io.OutputStream
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Sort and edit one's own cookbooks. Those of other households are only there to read. */
@Composable
fun BooksScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val haptics = LocalHapticFeedback.current
    val c = MaterialTheme.colorScheme
    val user by app.store.user.collectAsStateWithLifecycle()
    val load =
        rememberLoad("books") {
            all("households/cookbooks", "orderBy" to "position", "orderDirection" to "asc")
        }
    fun isOwn(book: JsonObject) = book.str("householdId") == user?.householdId
    val list = rememberLazyListState()
    val own = load.value.orEmpty().filter(::isOwn)
    val reorder =
        rememberReorderableLazyListState(list) { from, to ->
            val books = load.value.orEmpty().toMutableList()
            val fromIndex = books.indexOfFirst { it.id == from.key }
            val toIndex = books.indexOfFirst { it.id == to.key }
            if (fromIndex >= 0 && toIndex >= 0 && isOwn(books[toIndex])) {
                books.add(toIndex, books.removeAt(fromIndex))
                load.show(books)
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
        }
    fun saveOrder() {
        val sorted = own.mapIndexed { i, book -> book.with("position" to i + 1) }
        app.scope.launch {
            attempt { app.api.call("PUT", "households/cookbooks", sorted.toJson()) }
                .onSuccess { app.store.touchRecipes() }
                .onFailure {
                    app.store.fail(it)
                    load.reload()
                }
        }
    }
    LoadPage(
        stringResource(R.string.books_title),
        load,
        list,
        actions = {
            RoundButton(Ic.Plus, stringResource(R.string.books_new)) {
                nav.go(Route.Panel(Route.Sub.Book))
            }
        },
    ) { all ->
        val others = all.filterNot(::isOwn)
        if (own.isEmpty())
            item("empty") {
                Empty(
                    Ic.Library,
                    stringResource(R.string.books_empty),
                    stringResource(R.string.books_empty_text),
                    action = stringResource(R.string.books_create),
                ) {
                    nav.go(Route.Panel(Route.Sub.Book))
                }
            }
        itemsIndexed(own, key = { _, book -> book.id }) { i, book ->
            ReorderableItem(reorder, book.id) {
                GroupLine(
                    i == 0,
                    i == own.lastIndex,
                    onClick = { nav.go(Route.Panel(Route.Sub.Book, book.id, book.name)) },
                ) {
                    Lines(book.name, book.str("description"))
                    if (book.flag("public"))
                        Icon(
                            Ic.Globe,
                            stringResource(R.string.books_public),
                            Modifier.size(16.dp),
                            c.onSurfaceVariant,
                        )
                    Icon(
                        Ic.GripVertical,
                        stringResource(R.string.books_move),
                        Modifier.draggableHandle(
                                onDragStarted = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragStopped = { saveOrder() },
                            )
                            .size(20.dp),
                        c.outline,
                    )
                }
            }
        }
        if (others.isNotEmpty()) {
            item("c") {
                Caption(stringResource(R.string.books_others), Modifier.padding(top = 14.dp))
            }
            itemsIndexed(others, key = { _, book -> book.id }) { i, book ->
                OtherBook(book, i == 0, i == others.lastIndex)
            }
        }
    }
}

/** A cookbook of another household. */
@Composable
private fun OtherBook(book: JsonObject, first: Boolean, last: Boolean) {
    val nav = LocalNav.current
    GroupLine(
        first,
        last,
        onClick = { nav.go(Route.Book(book.str("slug"), book.name, book.str("description"))) },
    ) {
        Lines(book.name, book.obj("household")?.name)
        Icon(Ic.ChevronRight, null, Modifier.size(17.dp), MaterialTheme.colorScheme.outline)
    }
}

private val NewBook =
    json("name" to "", "description" to "", "public" to false, "queryFilterString" to "")

/** A cookbook: name, description and the conditions by which it fills up. */
@Composable
fun BookEditScreen(id: String) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val load =
        rememberLoad("book-$id") { if (id.isEmpty()) NewBook else one("households/cookbooks/$id") }
    val loaded = load.value
    var draft by remember { mutableStateOf<JsonObject?>(null) }
    var saved by remember { mutableStateOf<JsonObject?>(null) }
    var filter by remember { mutableStateOf<FilterState?>(null) }
    if (draft == null && loaded != null) {
        draft = loaded
        saved = loaded
        filter = FilterState(loaded.str("queryFilterString"))
    }
    var busy by remember { mutableStateOf(false) }
    // Up here, so that it survives scrolling.
    var creatingPdf by remember { mutableStateOf(false) }
    val savePdf = rememberSaveAs("application/pdf")
    val now = draft
    val conditions = filter
    val dirty =
        now != null &&
            conditions != null &&
            (now != saved || conditions.value != saved?.str("queryFilterString"))
    val leave = leaveOrAsk(dirty)
    fun save(book: JsonObject) =
        app.scope.launchBusy({ busy = it }) {
            attempt {
                    if (id.isEmpty()) {
                        val position = app.api.cookbooks().size + 1
                        app.api.call(
                            "POST",
                            "households/cookbooks",
                            book.with("position" to position),
                        )
                    } else app.api.call("PUT", "households/cookbooks/$id", book)
                }
                .onSuccess {
                    app.store.touchRecipes()
                    nav.back()
                }
                .onFailure(app.store::fail)
        }
    LoadPage(
        if (id.isEmpty()) stringResource(R.string.books_new)
        else stringResource(R.string.book_title),
        load,
        onBack = leave,
        actions = {
            SaveButton(dirty && !now?.name.isNullOrBlank(), busy) {
                save(
                    now!!.with(
                        "name" to now.name.trim(),
                        "queryFilterString" to conditions!!.value,
                    )
                )
            }
        },
    ) { _ ->
        if (now == null || conditions == null) return@LoadPage
        item("main") { BookFields(now) { draft = it } }
        item("rules") {
            Caption(stringResource(R.string.book_recipes), Modifier.padding(top = 14.dp))
            FilterEditor(conditions)
        }
        if (id.isNotEmpty())
            item("more") {
                Group(Modifier.padding(top = 24.dp)) {
                    MenuRow(
                        Ic.BookOpen,
                        stringResource(R.string.book_open),
                        chevron = true,
                        divider = true,
                    ) {
                        nav.go(Route.Book(now.str("slug"), now.name, now.str("description")))
                    }
                    if (app.session.server supports Feature.PdfExport)
                        PdfRow(id, now.name, savePdf, creatingPdf) { creatingPdf = it }
                    DeleteBook(id, now.name) { draft = saved }
                }
            }
    }
}

@Composable
private fun BookFields(book: JsonObject, onChange: (JsonObject) -> Unit) = Group {
    TextRow(
        stringResource(R.string.word_name),
        book.name,
        { onChange(book.with("name" to it)) },
        hint = stringResource(R.string.book_name_hint),
        divider = true,
        keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
    )
    TextRow(
        stringResource(R.string.word_description),
        book.str("description"),
        { onChange(book.with("description" to it)) },
        singleLine = false,
        divider = true,
        keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
    )
    SwitchRow(
        stringResource(R.string.books_public),
        book.flag("public"),
        sub = stringResource(R.string.books_public_sub),
    ) {
        onChange(book.with("public" to it))
    }
}

/** Opens the cookbook as a PDF, or saves it with the button at the end. */
@Composable
private fun PdfRow(
    id: String,
    name: String,
    save: (String, suspend (OutputStream) -> Unit) -> Unit,
    busy: Boolean,
    onBusy: (Boolean) -> Unit,
) {
    val app = LocalApp.current
    val context = LocalContext.current
    val path = "households/cookbooks/$id/pdf?include_images=true"
    fun open() {
        if (busy) return
        app.scope.launchBusy(onBusy) {
            attempt { app.api.download(path, Files.temp(context, "$name.pdf")) }
                .onSuccess { Files.open(context, it) }
                .onFailure(app.store::fail)
        }
    }
    MenuRow(
        Ic.Printer,
        stringResource(R.string.book_pdf),
        sub =
            if (busy) stringResource(R.string.book_pdf_busy)
            else stringResource(R.string.book_pdf_sub),
        divider = true,
        trailing = {
            Icon(
                Ic.Download,
                stringResource(R.string.book_pdf_save),
                pressIcon { save("$name.pdf") { app.api.download(path, it) } }.size(20.dp),
                MaterialTheme.colorScheme.primary,
            )
        },
        onClick = ::open,
    )
}

@Composable
private fun DeleteBook(id: String, name: String, discard: () -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val anchor = remember { Anchor() }
    MenuRow(
        Ic.Trash,
        stringResource(R.string.book_delete),
        MaterialTheme.colorScheme.error,
        modifier = Modifier.anchor(anchor),
    ) {
        tray.confirm(
            anchor.rect,
            txt(R.string.book_delete_title, name),
            txt(R.string.book_delete_text),
            txt(R.string.action_delete),
        ) {
            app.api.call("DELETE", "households/cookbooks/$id")
            discard()
            app.store.touchRecipes()
            nav.back()
        }
    }
}
