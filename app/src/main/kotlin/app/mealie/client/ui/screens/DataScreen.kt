package app.mealie.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mealie.client.R
import app.mealie.client.data.Language
import app.mealie.client.data.MLabel
import app.mealie.client.data.Quantities
import app.mealie.client.data.Txt
import app.mealie.client.data.attempt
import app.mealie.client.data.comma
import app.mealie.client.data.id
import app.mealie.client.data.int
import app.mealie.client.data.joined
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.listed
import app.mealie.client.data.name
import app.mealie.client.data.number
import app.mealie.client.data.obj
import app.mealie.client.data.plural
import app.mealie.client.data.str
import app.mealie.client.data.strOrNull
import app.mealie.client.data.supports
import app.mealie.client.data.txt
import app.mealie.client.data.with
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.CheckMark
import app.mealie.client.ui.components.Choose
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.Dot
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.GroupLine
import app.mealie.client.ui.components.Hint
import app.mealie.client.ui.components.Lines
import app.mealie.client.ui.components.Load
import app.mealie.client.ui.components.LoadPage
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.confirm
import app.mealie.client.ui.components.rememberLoad
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** Bar at the bottom edge while something is selected. */
@Composable
internal fun BoxScope.SelectBar(
    show: Boolean,
    text: String,
    content: @Composable RowScope.() -> Unit,
) =
    AnimatedVisibility(
        show,
        Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(Springs.offset) { it * 2 } + fadeIn(Springs.fade()),
        exit = slideOutVertically(Springs.offset) { it * 2 } + fadeOut(Springs.fade()),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            Text(
                text,
                Modifier.weight(1f)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
            )
            content()
        }
    }

@Composable
fun DataScreen(kind: DataKind) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val user by app.store.user.collectAsStateWithLifecycle()
    val canOrganize = user?.canOrganize == true
    val load = rememberLoad("data-${kind.name}") { all(kind.path).sortedBy { it.name.lowercase() } }
    var search by rememberSaveable { mutableStateOf("") }
    var selecting by remember { mutableStateOf(false) }
    val picked = remember { mutableStateListOf<String>() }
    fun stop() {
        selecting = false
        picked.clear()
    }
    BackHandler(selecting && !tray.isOpen) { stop() }

    LoadPage(
        stringResource(kind.title),
        load,
        actions = {
            when {
                !canOrganize -> {}
                selecting -> RoundButton(Ic.X, stringResource(R.string.data_select_stop)) { stop() }
                else -> DataActions(kind, load) { selecting = true }
            }
        },
        overlay = {
            SelectBar(
                selecting && picked.isNotEmpty(),
                pluralStringResource(R.plurals.data_selected, picked.size, picked.size),
            ) {
                SelectionActions(kind, picked, load, ::stop)
            }
        },
        bottom = 110.dp,
    ) { all ->
        val term = search.trim()
        val shown = all.filter { term.isEmpty() || partMatches(it, term) }
        item("search") { ListSearch(search) { search = it } }
        if (all.isEmpty())
            item("empty") {
                Empty(
                    Ic.Tags,
                    stringResource(R.string.data_empty),
                    if (canOrganize) stringResource(R.string.data_empty_can)
                    else stringResource(R.string.data_empty_cannot),
                )
            }
        else if (shown.isEmpty())
            item("none") { Hint(stringResource(R.string.choose_nothing_found)) }
        itemsIndexed(shown, key = { _, entry -> entry.id }) { i, entry ->
            val anchor = remember { Anchor() }
            GroupLine(
                i == 0,
                i == shown.lastIndex,
                Modifier.anchor(anchor),
                {
                    if (!selecting) tray.open(anchor.rect) { DataTray(kind, entry, load) }
                    else if (!picked.remove(entry.id)) picked += entry.id
                },
            ) {
                DataLine(kind, entry, if (selecting) entry.id in picked else null)
            }
        }
    }
}

@Composable
private fun DataActions(kind: DataKind, load: Load<List<JsonObject>>, select: () -> Unit) {
    val tray = LocalTray.current
    val more = remember { Anchor() }
    val plus = remember { Anchor() }
    RoundButton(Ic.Ellipsis, stringResource(R.string.action_more), Modifier.anchor(more)) {
        tray.open(more.rect) { DataMenu(kind, load, select) }
    }
    RoundButton(Ic.Plus, stringResource(kind.article), Modifier.anchor(plus)) {
        tray.open(plus.rect) { DataTray(kind, null, load) }
    }
}

/** What can be done with the entries [picked] in the list. */
@Composable
private fun SelectionActions(
    kind: DataKind,
    picked: List<String>,
    load: Load<List<JsonObject>>,
    stop: () -> Unit,
) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val delete = remember { Anchor() }
    if (kind == DataKind.Foods)
        RoundButton(Ic.Tag, stringResource(R.string.data_assign_label), size = 50.dp) {
            val foods = picked.toList()
            tray.open { LabelForAll(foods, load, stop) }
        }
    RoundButton(
        Ic.Trash,
        stringResource(R.string.action_delete),
        Modifier.anchor(delete),
        tint = MaterialTheme.colorScheme.error,
        size = 50.dp,
    ) {
        val entries = load.value.orEmpty().filter { it.id in picked }
        tray.confirm(
            delete.rect,
            plural(R.plurals.data_delete_many, entries.size),
            listOf(preview(entries), txt(kind.stays)).joined("\n"),
            txt(R.string.action_delete),
        ) {
            entries.forEach { app.api.call("DELETE", "${kind.path}/${it.id}") }
            stop()
            app.dataChanged(kind, load)
        }
    }
}

/** One entry in the list. [picked] is null while nothing is being selected. */
@Composable
private fun RowScope.DataLine(kind: DataKind, entry: JsonObject, picked: Boolean?) {
    val c = MaterialTheme.colorScheme
    if (picked != null) CheckMark(picked, color = c.primary, tick = c.onPrimary, size = 23.dp)
    if (kind == DataKind.Labels) Dot(MLabel(color = entry.str("color")).tint(), size = 12.dp)
    Lines(entry.name, subtitle(kind, entry))
    if ("recipeCount" in entry)
        Text(
            Quantities.number(entry.int("recipeCount").toDouble(), 0),
            style = MaterialTheme.typography.bodyMedium,
            color = c.onSurfaceVariant,
        )
}

private fun subtitle(kind: DataKind, entry: JsonObject): String? =
    when (kind) {
        DataKind.Foods -> {
            val aliases = entry.list("aliases").joinToString(comma) { it.name }
            listOfNotNull(entry.obj("label")?.name, aliases.takeIf { it.isNotEmpty() })
                .joinToString(" · ")
        }
        DataKind.Units ->
            listOfNotNull(entry.strOrNull("abbreviation"), entry.strOrNull("pluralName"))
                .joinToString(" · ")
        else -> null
    }

private fun preview(entries: List<JsonObject>): Txt =
    entries.map { it.name }.listed(6, R.plurals.recipe_list_and_more)

/** The menu behind the dots: select many, delete what is unused, add the usual entries. */
@Composable
private fun DataMenu(kind: DataKind, load: Load<List<JsonObject>>, select: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var unused by remember { mutableStateOf<List<JsonObject>?>(null) }
    var seeding by remember { mutableStateOf(false) }
    val found = unused
    if (!found.isNullOrEmpty()) {
        ConfirmUnused(kind, found, load) { unused = null }
        return
    }
    if (kind.seed != null && seeding) {
        ConfirmSeed(kind, kind.seed, load) { seeding = false }
        return
    }
    val canFindUnused =
        kind.unused && (kind.unusedSince == null || app.session.server supports kind.unusedSince)
    Column(Modifier.padding(24.dp)) {
        MenuRow(Ic.ListChecks, stringResource(R.string.data_select_many)) {
            tray.close()
            select()
        }
        if (canFindUnused)
            MenuRow(
                Ic.Eraser,
                stringResource(R.string.data_unused_delete),
                MaterialTheme.colorScheme.error,
            ) {
                app.scope.launch {
                    attempt { app.api.all("${kind.path}/empty") }
                        .onSuccess {
                            if (it.isEmpty()) {
                                tray.close()
                                app.store.say(R.string.data_unused_none)
                            } else unused = it
                        }
                        .onFailure(app.store::fail)
                }
            }
        if (kind.seed != null)
            MenuRow(
                Ic.Package,
                stringResource(R.string.seed_row),
                sub = stringResource(kind.seed.sub),
            ) {
                seeding = true
            }
    }
}

@Composable
private fun ConfirmUnused(
    kind: DataKind,
    entries: List<JsonObject>,
    load: Load<List<JsonObject>>,
    back: () -> Unit,
) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val count = entries.size
    Confirm(
        pluralStringResource(R.plurals.data_unused_title, count, count),
        pluralStringResource(R.plurals.data_unused_text, count, count, preview(entries).text()),
        stringResource(R.string.action_delete),
        back = back,
    ) {
        entries.forEach { app.api.call("DELETE", "${kind.path}/${it.id}") }
        tray.close()
        app.dataChanged(kind, load)
        app.store.say(plural(R.plurals.data_unused_done, count))
    }
}

@Composable
private fun ConfirmSeed(
    kind: DataKind,
    seed: Seed,
    load: Load<List<JsonObject>>,
    back: () -> Unit,
) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val present = load.value?.size ?: 0
    val text = stringResource(seed.text)
    Confirm(
        stringResource(R.string.seed_title),
        if (present == 0) text
        else
            stringResource(
                R.string.join_sentences,
                text,
                pluralStringResource(R.plurals.seed_doubles, present, present),
            ),
        stringResource(R.string.seed_action),
        danger = false,
        back = back,
    ) {
        app.api.callLong(
            "POST",
            "groups/seeders/${seed.path}",
            json("locale" to Language.forServer()),
        )
        tray.close()
        app.dataChanged(kind, load)
        app.store.say(seed.done)
    }
}

/** Puts the same label on every food in [ids]. */
@Composable
private fun LabelForAll(ids: List<String>, load: Load<List<JsonObject>>, done: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    var labels by remember { mutableStateOf<List<JsonObject>?>(null) }
    LaunchedEffect(Unit) {
        attempt { app.api.all("groups/labels") }
            .onSuccess { all -> labels = all.sortedBy { it.name.lowercase() } }
            .onFailure(app.store::fail)
    }
    Choose(
        pluralStringResource(R.plurals.data_label_for, ids.size, ids.size),
        labels,
        { false },
        { it.name },
        none = stringResource(R.string.data_label_clear),
    ) { label ->
        tray.close()
        app.scope.launch {
            val foods = load.value.orEmpty().filter { it.id in ids }
            attempt {
                    foods.forEach {
                        app.api.call("PUT", "foods/${it.id}", it.with("labelId" to label?.id))
                    }
                }
                .onSuccess {
                    app.store.say(plural(R.plurals.data_changed, ids.size))
                    done()
                }
                .onFailure(app.store::fail)
            app.dataChanged(DataKind.Foods, load)
        }
    }
}
