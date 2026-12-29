package app.mealie.client.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.MealieApi
import app.mealie.client.data.Store
import app.mealie.client.data.id
import app.mealie.client.data.int
import app.mealie.client.data.json
import app.mealie.client.data.list
import app.mealie.client.data.name
import app.mealie.client.data.readable
import app.mealie.client.data.stamp
import app.mealie.client.data.stampWritten
import app.mealie.client.data.str
import app.mealie.client.data.strOrNull
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.LocalTray
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.Anchor
import app.mealie.client.ui.components.Chip
import app.mealie.client.ui.components.Confirm
import app.mealie.client.ui.components.DishImage
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Field
import app.mealie.client.ui.components.PillButton
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.RoundButton
import app.mealie.client.ui.components.Waiting
import app.mealie.client.ui.components.anchor
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.pressable
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.theme.CardShape
import app.mealie.client.ui.theme.Ic
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

/** Bild eines Nutzers; ohne Bild steht der Anfangsbuchstabe da. */
@Composable
fun Avatar(
    id: String,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
    version: String = "",
) {
    val app = LocalApp.current
    val c = MaterialTheme.colorScheme
    Box(modifier.size(size).clip(CircleShape).background(c.primaryContainer), Alignment.Center) {
        Text(
            name.trim().take(1).uppercase(),
            color = c.onPrimaryContainer,
            fontWeight = FontWeight.W600,
            fontSize = (size.value * 0.42f).sp,
        )
        if (id.isNotEmpty())
            AsyncImage(
                "${app.session.baseUrl}/api/media/users/$id/profile.webp?v=$version",
                null,
                Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
    }
}

private class TimelineVm(private val store: Store, private val recipeId: String) : ViewModel() {
    val events = mutableStateListOf<JsonObject>()
    val recipes = mutableStateMapOf<String, JsonObject>()
    val people = mutableStateMapOf<String, String>()
    /** null zeigt alles, sonst nur diese Art von Einträgen. */
    var type by mutableStateOf<String?>(null)
        private set

    var loaded by mutableStateOf(false)
        private set

    var error by mutableStateOf<Throwable?>(null)
        private set

    private var page = 0
    private var pages by mutableIntStateOf(1)
    private var job: Job? = null
    val more
        get() = page < pages

    init {
        reload()
        viewModelScope.launch { store.recipesChanged.drop(1).collect { reload() } }
        viewModelScope.launch {
            runCatching { store.api.all("groups/members") }
                .onSuccess { l ->
                    l.forEach { people[it.id] = it.str("fullName").ifBlank { it.str("username") } }
                }
        }
    }

    fun show(t: String?) {
        type = t
        reload()
    }

    fun reload() {
        job?.cancel()
        page = 0
        next()
    }

    fun next() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            val filter =
                listOfNotNull(
                        recipeId.takeIf { it.isNotEmpty() }?.let { "recipe_id=\"$it\"" },
                        type?.let { "event_type=\"$it\"" },
                    )
                    .joinToString(" AND ")
                    .ifEmpty { null }
            runCatching {
                store.api.one(
                    "recipes/timeline/events",
                    "page" to "${page + 1}",
                    "perPage" to "30",
                    "orderBy" to "timestamp",
                    "orderDirection" to "desc",
                    "queryFilter" to filter,
                )
            }
                .onSuccess { r ->
                    val l = r.list("items")
                    if (page == 0) events.clear()
                    val known = events.mapTo(HashSet()) { it.id }
                    events += l.filter { it.id !in known }
                    page++
                    pages = r.int("total_pages")
                    loaded = true
                    error = null
                    val need = l.map { it.str("recipeId") }.distinct().filter { it !in recipes }
                    if (recipeId.isEmpty() && need.isNotEmpty())
                        runCatching {
                                store.api.all(
                                    "recipes",
                                    "queryFilter" to "id IN [${need.joinToString { "\"$it\"" }}]",
                                )
                            }
                            .onSuccess { it.forEach { x -> recipes[x.id] = x } }
                }
                .onFailure {
                    if (it is kotlinx.coroutines.CancellationException) throw it
                    error = it
                }
        }
    }

    fun mine(e: JsonObject) =
        store.user.value.let { it?.admin == true || it?.id == e.str("userId") }
}

@Composable
fun TimelineScreen(route: Route.Panel) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val vm = viewModel(key = "timeline-${route.id}") { TimelineVm(app.store, route.id) }
    val list = rememberLazyListState()
    LaunchedEffect(list) {
        snapshotFlow {
                (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >=
                    list.layoutInfo.totalItemsCount - 6
            }
            .collect { if (it && vm.loaded && vm.more) vm.next() }
    }
    Pinned(
        stringResource(R.string.timeline_title),
        list,
        onBack = { nav.back() },
        actions = {
            if (route.id.isNotEmpty()) {
                val a = remember { Anchor() }
                RoundButton(Ic.Plus, stringResource(R.string.timeline_add), Modifier.anchor(a)) {
                    app.scope.launch {
                        runCatching { app.store.recipe(app.api.recipe(route.id).slug) }
                            .onSuccess { r -> tray.open(a.rect) { CookedTray(r) } }
                            .onFailure(app.store::fail)
                    }
                }
            }
        },
    ) { top ->
        LazyColumn(
            Modifier.fillMaxSize(),
            list,
            PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 60.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item("filter") {
                Column(Modifier.padding(bottom = 6.dp), Arrangement.spacedBy(10.dp)) {
                    if (route.title.isNotEmpty())
                        Text(
                            route.title,
                            Modifier.padding(horizontal = 4.dp),
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                                null to stringResource(R.string.timeline_all),
                                "comment" to stringResource(R.string.timeline_made),
                                "system" to stringResource(R.string.timeline_changes),
                            )
                            .forEach { (t, l) -> Chip(l, vm.type == t) { vm.show(t) } }
                    }
                }
            }
            if (!vm.loaded)
                item("wait") {
                    if (vm.error != null)
                        Empty(
                            Ic.CloudOff,
                            stringResource(R.string.state_not_loaded),
                            vm.error!!.readable().text(),
                            action = stringResource(R.string.action_retry),
                        ) {
                            vm.reload()
                        }
                    else Waiting(Modifier.padding(top = 60.dp))
                }
            else if (vm.events.isEmpty())
                item("empty") {
                    Empty(
                        Ic.History,
                        stringResource(R.string.timeline_empty),
                        stringResource(R.string.timeline_empty_text),
                    )
                }
            items(vm.events, key = { it.id }) { e ->
                EventCard(
                    e,
                    vm.people[e.str("userId")],
                    if (route.id.isEmpty()) vm.recipes[e.str("recipeId")] else null,
                    vm.mine(e),
                    Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade()),
                ) {
                    vm.reload()
                }
            }
        }
    }
}

@Composable
private fun EventCard(
    e: JsonObject,
    who: String?,
    recipe: JsonObject?,
    mine: Boolean,
    modifier: Modifier,
    onChange: () -> Unit,
) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val tray = LocalTray.current
    val c = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().background(c.surfaceContainerLowest, CardShape).padding(16.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(e.str("userId"), who ?: e.str("subject"), 38.dp)
            Column(Modifier.weight(1f)) {
                Text(e.str("subject"), style = MaterialTheme.typography.titleMedium)
                Text(
                    stamp(e.str("timestamp")).text(),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                )
            }
            if (mine) {
                val a = remember { Anchor() }
                Icon(
                    Ic.Ellipsis,
                    stringResource(R.string.action_more),
                    Modifier.anchor(a)
                        .then(pressIcon { tray.open(a.rect) { EventTray(e, onChange) } })
                        .size(22.dp),
                    c.onSurfaceVariant,
                )
            }
        }
        e.strOrNull("eventMessage")?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge.written)
        }
        if (e.str("image") == "has image")
            AsyncImage(
                eventPhoto(app.session.baseUrl, e),
                null,
                Modifier.fillMaxWidth()
                    .aspectRatio(1.4f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surfaceContainerHigh),
                contentScale = ContentScale.Crop,
            )
        if (recipe != null)
            Row(
                Modifier.fillMaxWidth()
                    .pressable(scale = 0.98f) {
                        nav.go(
                            Route.Dish(
                                recipe.id,
                                recipe.str("slug"),
                                recipe.name,
                                recipe.strOrNull("image"),
                                "timeline-${e.id}",
                            )
                        )
                    }
                    .background(c.surfaceContainer, RoundedCornerShape(16.dp))
                    .padding(8.dp),
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                DishImage(
                    recipe.id,
                    recipe.strOrNull("image"),
                    Modifier.size(46.dp).clip(RoundedCornerShape(11.dp)),
                    MealieApi.ImageSize.Tiny,
                    recipe.name,
                )
                Text(recipe.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            }
    }
}

private fun eventPhoto(base: String?, e: JsonObject) =
    "$base/api/media/recipes/${e.str("recipeId")}/images/timeline/${e.id}/original.webp?v=${e.str("updatedAt")}"

@Composable
private fun EventTray(e: JsonObject, onChange: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var subject by remember { mutableStateOf(e.str("subject")) }
    var text by remember { mutableStateOf(e.str("eventMessage")) }
    var photo by remember { mutableStateOf<android.net.Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var sure by remember { mutableStateOf(false) }
    if (sure)
        Confirm(
            stringResource(R.string.timeline_delete_title),
            stringResource(
                R.string.timeline_delete_text,
                e.str("subject"),
                stampWritten(e.str("timestamp")),
            ),
            stringResource(R.string.action_delete),
            back = { sure = false },
        ) {
            app.api.call("DELETE", "recipes/timeline/events/${e.id}")
            tray.close()
            onChange()
        }
    else
        Column(
            Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(12.dp),
        ) {
            TrayTitle(stringResource(R.string.timeline_edit))
            Field(
                subject,
                { subject = it },
                stringResource(R.string.word_title),
                keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
            Field(
                text,
                { text = it },
                stringResource(R.string.word_note),
                singleLine = false,
                minLines = 2,
                maxLines = 8,
                keyboard = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
            PhotoLine(photo) { photo = it }
            PillButton(
                stringResource(R.string.action_save),
                Modifier.fillMaxWidth(),
                enabled = subject.isNotBlank(),
                loading = busy,
            ) {
                busy = true
                app.scope.launch {
                    runCatching {
                            app.api.call(
                                "PUT",
                                "recipes/timeline/events/${e.id}",
                                json("subject" to subject.trim(), "eventMessage" to text.trim()),
                            )
                            photo?.let { u ->
                                app.api.timelinePhoto(
                                    e.id,
                                    withContext(Dispatchers.IO) { photoUpload(ctx, u) },
                                )
                            }
                        }
                        .onSuccess {
                            tray.close()
                            onChange()
                        }
                        .onFailure(app.store::fail)
                    busy = false
                }
            }
            MenuRow(Ic.Trash, stringResource(R.string.timeline_delete), c.error) { sure = true }
        }
}
