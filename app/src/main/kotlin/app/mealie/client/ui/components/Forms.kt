package app.mealie.client.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.MealieApi
import app.mealie.client.data.Store
import app.mealie.client.data.Txt
import app.mealie.client.data.readable
import app.mealie.client.data.resolve
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.screens.MenuRow
import app.mealie.client.ui.screens.Toggle
import app.mealie.client.ui.screens.TrayTitle
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import app.mealie.client.ui.theme.LocalOnCard
import app.mealie.client.ui.theme.divider
import app.mealie.client.ui.theme.groupShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** Der Text in der Sprache der App. */
@Composable fun Txt.text(): String = resolve(LocalResources.current)

/** Weiße Karte, in der mehrere Zeilen zusammengehören. */
@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .background(
                if (LocalOnCard.current) c.surfaceContainer else c.surfaceContainerLowest,
                CardShape,
            )
            .padding(horizontal = 16.dp),
        content = content,
    )
}

/** Erklärender Satz unter oder über einer Karte. */
@Composable
fun Hint(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) =
    Text(
        text,
        modifier.padding(horizontal = 4.dp),
        color,
        style = MaterialTheme.typography.bodySmall,
    )

/** Eingabezeile in einer Karte: kleiner Name oben, Wert darunter. */
@Composable
fun TextRow(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    divider: Boolean = false,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 12,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
    visual: VisualTransformation = VisualTransformation.None,
    focus: FocusRequester? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().divider(divider, 0.dp, 0.dp).padding(vertical = 10.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            BasicTextField(
                value,
                onChange,
                Modifier.fillMaxWidth()
                    .then(if (focus != null) Modifier.focusRequester(focus) else Modifier),
                enabled = enabled,
                textStyle =
                    MaterialTheme.typography.bodyLarge.written.copy(
                        color = if (enabled) LocalContentColor.current else c.onSurfaceVariant
                    ),
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                cursorBrush = SolidColor(c.primary),
                keyboardOptions = keyboard,
                keyboardActions = actions,
                visualTransformation = visual,
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty() && hint.isNotEmpty())
                            Text(
                                hint,
                                style = MaterialTheme.typography.bodyLarge.written,
                                color = c.onSurfaceVariant.copy(alpha = 0.6f),
                                maxLines = maxLines,
                                overflow = TextOverflow.Ellipsis,
                            )
                        inner()
                    }
                },
            )
        }
        trailing?.invoke(this)
    }
}

@Composable
fun SwitchRow(
    text: String,
    on: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    duo: Color? = null,
    sub: String? = null,
    divider: Boolean = false,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) =
    MenuRow(
        icon,
        text,
        if (enabled) MaterialTheme.colorScheme.onSurface
        else MaterialTheme.colorScheme.onSurfaceVariant,
        sub,
        modifier,
        duo,
        divider = divider,
        trailing = { Toggle(on) },
    ) {
        if (enabled) onChange(!on)
    }

/** Zeile, die nur etwas zeigt und nicht antippbar ist. */
@Composable
fun InfoRow(
    text: String,
    value: String?,
    divider: Boolean = false,
    sub: String? = null,
    lead: @Composable () -> Unit = {},
) =
    Row(
        Modifier.fillMaxWidth()
            .divider(divider, 0.dp, 0.dp)
            .heightIn(min = 54.dp)
            .padding(vertical = 10.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        lead()
        Lines(text, sub, maxSub = 6)
        if (value != null)
            Text(
                value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
    }

/** Kleiner farbiger Punkt für Zustände. */
@Composable
fun Dot(color: Color, modifier: Modifier = Modifier, size: Dp = 10.dp) =
    Box(modifier.size(size).background(color, androidx.compose.foundation.shape.CircleShape))

/**
 * Rückfrage vor allem, was sich nicht zurückholen lässt. [text] nennt, was genau passiert. Bleibt
 * offen und zeigt den Fehler, wenn der Server ablehnt.
 */
@Composable
fun Confirm(
    title: String,
    text: String?,
    action: String,
    danger: Boolean = true,
    back: (() -> Unit)? = null,
    run: suspend () -> Unit,
) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Txt?>(null) }
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        if (text != null)
            Text(text, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
        AnimatedVisibility(error != null) {
            Text(
                error?.text().orEmpty(),
                color = c.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        PillButton(
            action,
            Modifier.fillMaxWidth(),
            loading = busy,
            container = if (danger) c.error else c.primary,
            content = if (danger) c.onError else c.onPrimary,
        ) {
            busy = true
            error = null
            app.scope.launch {
                runCatching { run() }
                    .onSuccess {
                        if (back != null && tray.isOpen) back()
                        else if (danger) tray.drop() else tray.close()
                    }
                    .onFailure { if (it !is CancellationException) error = it.readable() }
                busy = false
            }
        }
        PillButton(
            stringResource(R.string.action_cancel),
            Modifier.fillMaxWidth(),
            container = c.surfaceContainerHigh,
            content = c.onSurface,
        ) {
            if (back != null) back() else tray.close()
        }
    }
}

fun TrayState.confirm(
    from: Rect?,
    title: Txt,
    text: Txt?,
    action: Txt,
    danger: Boolean = true,
    back: (() -> Unit)? = null,
    run: suspend () -> Unit,
) = open(from) { Confirm(title.text(), text?.text(), action.text(), danger, back, run) }

/**
 * Auswahl aus einer Liste. Ab ein paar Einträgen gibt es ein Suchfeld; mit [create] lässt sich
 * Fehlendes direkt anlegen.
 */
@Composable
fun <T> Choose(
    title: String,
    options: List<T>?,
    selected: (T) -> Boolean,
    label: (T) -> String,
    sub: (T) -> String? = { null },
    none: String? = null,
    search: Boolean = (options?.size ?: 0) > 9,
    matches: (T, String) -> Boolean = { o, q -> label(o).contains(q, true) },
    create: ((String) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onPick: (T?) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var text by remember { mutableStateOf("") }
    val q = text.trim()
    val shown =
        remember(options, q) {
            options
                .orEmpty()
                .filter { q.isEmpty() || matches(it, q) }
                .sortedBy { if (q.isNotEmpty() && label(it).startsWith(q, true)) 0 else 1 }
        }
    Column(Modifier.padding(24.dp)) {
        if (onBack != null) BackTitle(title, onBack) else TrayTitle(title)
        if (search || create != null)
            Field(
                text,
                { text = it },
                if (create != null) stringResource(R.string.choose_search_or_create)
                else stringResource(R.string.action_search),
                Modifier.padding(bottom = 6.dp),
                Ic.Search,
            )
        if (options == null)
            Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                Spinner(Modifier.size(24.dp), c.primary)
            }
        LazyColumn(Modifier.heightIn(max = 380.dp)) {
            if (none != null && q.isEmpty())
                item("none") {
                    MenuRow(
                        null,
                        none,
                        c.onSurfaceVariant,
                        trailing = {
                            if (options.orEmpty().none(selected))
                                Icon(Ic.Check, null, Modifier.size(20.dp), c.primary)
                        },
                    ) {
                        onPick(null)
                    }
                }
            if (
                create != null &&
                    q.isNotEmpty() &&
                    options.orEmpty().none { label(it).equals(q, true) }
            )
                item("new") {
                    MenuRow(Ic.Plus, stringResource(R.string.choose_create, q), c.primary) {
                        create(q)
                    }
                }
            items(shown) { o ->
                MenuRow(
                    null,
                    label(o),
                    sub = sub(o),
                    trailing = {
                        if (selected(o))
                            Icon(
                                Ic.Check,
                                stringResource(R.string.choose_selected),
                                Modifier.size(20.dp),
                                c.primary,
                            )
                    },
                ) {
                    onPick(o)
                }
            }
            if (options != null && shown.isEmpty() && create == null)
                item("empty") {
                    Hint(
                        stringResource(R.string.choose_nothing_found),
                        Modifier.padding(vertical = 14.dp),
                    )
                }
        }
    }
}

/**
 * Inhalt einer Seite, der vom Server kommt. Bleibt stehen, solange die Seite im Stapel liegt, und
 * lädt beim Zurückkommen leise nach.
 */
class Load<T : Any>(private val store: Store, private val fetch: suspend () -> T) : ViewModel() {
    var value by mutableStateOf<T?>(null)
        private set

    var error by mutableStateOf<Throwable?>(null)
        private set

    private var job: Job? = null

    init {
        viewModelScope.launch { store.recipesChanged.drop(1).collect { reload() } }
    }

    fun reload(): Job {
        job?.cancel()
        return viewModelScope
            .launch {
                try {
                    value = fetch()
                    error = null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = e
                }
            }
            .also { job = it }
    }

    fun show(v: T) {
        job?.cancel()
        value = v
    }

    /** Zeigt [now] sofort und kehrt zum alten Stand zurück, falls der Server ablehnt. */
    fun change(now: T?, reload: Boolean = true, work: suspend () -> Unit) {
        val old = value
        if (now != null) show(now)
        viewModelScope.launch {
            runCatching { work() }
                .onSuccess { if (reload) reload() }
                .onFailure {
                    if (it is CancellationException) throw it
                    if (now != null) value = old
                    store.fail(it)
                    reload()
                }
        }
    }
}

@Composable
fun <T : Any> rememberLoad(key: String, fetch: suspend MealieApi.() -> T): Load<T> {
    val app = LocalApp.current
    val l = viewModel(key = "load-$key") { Load(app.store) { app.api.fetch() } }
    LaunchedEffect(l) { l.reload() }
    return l
}

/**
 * Unterseite mit Kopf, Ladezustand und Fehlermeldung. [content] füllt die Liste, sobald die Daten
 * da sind.
 */
@Composable
fun <T : Any> LoadPage(
    title: String,
    load: Load<T>,
    list: LazyListState = rememberLazyListState(),
    space: Dp = 0.dp,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    overlay: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {},
    bottom: Dp = 40.dp,
    content: LazyListScope.(T) -> Unit,
) {
    val nav = LocalNav.current
    Pinned(title, list, onBack = onBack ?: { nav.back() }, actions = actions, overlay = overlay) {
        top ->
        val v = load.value
        AnimatedContent(
            if (v != null) 2 else if (load.error != null) 1 else 0,
            Modifier.fillMaxSize(),
            transitionSpec = { fadeIn(Springs.fade()) togetherWith fadeOut(Springs.fade()) },
            label = "load",
        ) { s ->
            when {
                s == 2 && v != null ->
                    LazyColumn(
                        Modifier.fillMaxSize().imePadding().navigationBarsPadding(),
                        list,
                        PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = bottom),
                        verticalArrangement = Arrangement.spacedBy(space),
                    ) {
                        content(v)
                    }
                s == 1 ->
                    Empty(
                        Ic.CloudOff,
                        stringResource(R.string.state_not_loaded),
                        load.error?.readable()?.text().orEmpty(),
                        Modifier.padding(top = top + 30.dp),
                        stringResource(R.string.action_retry),
                    ) {
                        load.reload()
                    }
                else -> Waiting(Modifier.padding(top = top + 90.dp))
            }
        }
    }
}

/** Erscheint erst, wenn es wirklich dauert, damit nichts aufblitzt. */
@Composable
fun Waiting(modifier: Modifier = Modifier) {
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(350)
        on = true
    }
    Box(modifier.fillMaxWidth(), Alignment.TopCenter) {
        AnimatedVisibility(on, enter = fadeIn(Springs.fade()), exit = fadeOut()) {
            Spinner(Modifier.size(28.dp), MaterialTheme.colorScheme.primary)
        }
    }
}

/**
 * Eine Zeile, die sich mit ihren Nachbarn eine Karte teilt. Für lange Listen, in denen jede Zeile
 * einzeln geladen wird.
 */
@Composable
fun GroupLine(
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
    content: @Composable RowScope.() -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .background(c.surfaceContainerLowest, groupShape(first, last))
            .divider(!last)
            .then(
                if (onClick != null)
                    Modifier.pressable(
                        scale = 0.985f,
                        haptic = HapticFeedbackType.ContextClick,
                        onClick = onClick,
                    )
                else Modifier
            )
            .heightIn(min = 54.dp)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
        content = content,
    )
}

/** Text einer Zeile: Titel und darunter eine leise Erklärung. */
@Composable
fun RowScope.Lines(
    title: String,
    sub: String? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxSub: Int = 2,
) =
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = color)
        if (!sub.isNullOrBlank())
            Text(
                sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = maxSub,
                overflow = TextOverflow.Ellipsis,
            )
    }

/** Taste im Seitenkopf, die nur da ist, solange es etwas zu sichern gibt. */
@Composable
fun SaveButton(
    show: Boolean,
    busy: Boolean,
    text: String = stringResource(R.string.action_save),
    enabled: Boolean = true,
    onClick: () -> Unit,
) =
    AnimatedVisibility(show, enter = fadeIn(Springs.fade()), exit = fadeOut(Springs.fade())) {
        PillButton(text, height = 44.dp, loading = busy, enabled = enabled, onClick = onClick)
    }

/** Klappt Inhalt sanft auf und zu. */
@Composable
fun Fold(open: Boolean, content: @Composable () -> Unit) =
    AnimatedVisibility(
        open,
        enter = expandVertically(Springs.size) + fadeIn(Springs.fade()),
        exit = shrinkVertically(Springs.size) + fadeOut(Springs.fade()),
    ) {
        Column { content() }
    }

/**
 * Seiten innerhalb eines Trays: tiefere schieben sich von rechts herein, die Höhe wächst weich mit.
 */
@Composable
fun <T> TrayPages(page: T, depth: (T) -> Int, content: @Composable (T) -> Unit) =
    AnimatedContent(
        page,
        Modifier.fillMaxWidth(),
        label = "pages",
        transitionSpec = {
            val d = if (depth(targetState) >= depth(initialState)) ahead else -ahead
            (androidx.compose.animation.slideInHorizontally(Springs.offset) { d * it / 4 } +
                fadeIn(Springs.fade())) togetherWith
                (androidx.compose.animation.slideOutHorizontally(Springs.offset) { -d * it / 4 } +
                    fadeOut(Springs.fade())) using
                androidx.compose.animation.SizeTransform(false) { _, _ -> Springs.size }
        },
    ) {
        content(it)
    }

/** Kopf einer tieferen Tray-Seite mit Weg zurück. */
@Composable
fun BackTitle(text: String, onBack: () -> Unit) =
    Row(
        Modifier.fillMaxWidth().padding(bottom = 14.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        RoundButton(
            Ic.ArrowLeft,
            stringResource(R.string.action_back),
            size = 42.dp,
            onClick = onBack,
        )
        Text(
            text,
            Modifier.shrink(),
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
