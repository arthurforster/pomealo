package app.mealie.client.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mealie.client.R
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.motion.Spinner
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead
import app.mealie.client.ui.screens.MenuRow
import app.mealie.client.ui.screens.TrayTitle
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Asks before anything that cannot be undone. [text] says what exactly will happen. Stays open and
 * shows the error if the server refuses.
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
                try {
                    attempt { run() }
                        .onSuccess {
                            when {
                                back != null && tray.isOpen -> back()
                                danger -> tray.drop()
                                else -> tray.close()
                            }
                        }
                        .onFailure { error = it.readable() }
                } finally {
                    busy = false
                }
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
 * Picks one of [options]; null means they are still loading. Longer lists get a search field, and
 * with [create] a missing entry can be added right here. [none] offers picking nothing.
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
    val query = text.trim()
    val all = options.orEmpty()
    val shown =
        remember(options, query) {
            all.filter { query.isEmpty() || matches(it, query) }
                .sortedBy { if (query.isNotEmpty() && label(it).startsWith(query, true)) 0 else 1 }
        }
    val canCreate =
        create != null && query.isNotEmpty() && all.none { label(it).equals(query, true) }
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
            if (none != null && query.isEmpty())
                item("none") {
                    MenuRow(
                        null,
                        none,
                        c.onSurfaceVariant,
                        trailing = {
                            if (all.none(selected))
                                Icon(Ic.Check, null, Modifier.size(20.dp), c.primary)
                        },
                    ) {
                        onPick(null)
                    }
                }
            if (canCreate)
                item("new") {
                    MenuRow(Ic.Plus, stringResource(R.string.choose_create, query), c.primary) {
                        create(query)
                    }
                }
            items(shown) { option ->
                MenuRow(
                    null,
                    label(option),
                    sub = sub(option),
                    trailing = {
                        if (selected(option))
                            Icon(
                                Ic.Check,
                                stringResource(R.string.choose_selected),
                                Modifier.size(20.dp),
                                c.primary,
                            )
                    },
                ) {
                    onPick(option)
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

/** Pages within a tray: deeper ones slide in from the side, the height follows softly. */
@Composable
fun <T> TrayPages(page: T, depth: (T) -> Int, content: @Composable (T) -> Unit) =
    AnimatedContent(
        page,
        Modifier.fillMaxWidth(),
        label = "pages",
        transitionSpec = {
            val side = if (depth(targetState) >= depth(initialState)) ahead else -ahead
            (slideInHorizontally(Springs.offset) { side * it / 4 } +
                fadeIn(Springs.fade())) togetherWith
                (slideOutHorizontally(Springs.offset) { -side * it / 4 } +
                    fadeOut(Springs.fade())) using
                SizeTransform(false) { _, _ -> Springs.size }
        },
    ) {
        content(it)
    }

/** Header of a deeper tray page, with the way back. */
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
