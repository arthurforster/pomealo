package app.mealie.client.ui.screens

import android.net.Uri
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
import app.mealie.client.data.attempt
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

/** Picture of a user. Without one, the first letter of the name shows. */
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

    /** The recipes the events belong to, by id. */
    val recipes = mutableStateMapOf<String, JsonObject>()

    /** Names of the group members, by user id. */
    val people = mutableStateMapOf<String, String>()

    /** Only events of this type, or all of them if null. */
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
            attempt { store.api.all("groups/members") }
                .onSuccess { members ->
                    members.forEach {
                        people[it.id] = it.str("fullName").ifBlank { it.str("username") }
                    }
                }
        }
    }

    fun show(only: String?) {
        type = only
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
            attempt {
                store.api.one(
                    "recipes/timeline/events",
                    "page" to "${page + 1}",
                    "perPage" to "30",
                    "orderBy" to "timestamp",
                    "orderDirection" to "desc",
                    "queryFilter" to filter(),
                )
            }
                .onSuccess { result ->
                    val loadedEvents = result.list("items")
                    if (page == 0) events.clear()
                    // New events shift the pages, so one may arrive twice.
                    val known = events.mapTo(HashSet()) { it.id }
                    events += loadedEvents.filter { it.id !in known }
                    page++
                    pages = result.int("total_pages")
                    loaded = true
                    error = null
                    if (recipeId.isEmpty()) loadRecipes(loadedEvents.map { it.str("recipeId") })
                }
                .onFailure { error = it }
        }
    }

    private fun filter(): String? {
        val recipe = if (recipeId.isEmpty()) null else "recipe_id=\"$recipeId\""
        val kind = type?.let { "event_type=\"$it\"" }
        return listOfNotNull(recipe, kind).joinToString(" AND ").ifEmpty { null }
    }

    private suspend fun loadRecipes(ids: List<String>) {
        val missing = ids.distinct().filter { it !in recipes }
        if (missing.isEmpty()) return
        val list = missing.joinToString { "\"$it\"" }
        attempt { store.api.all("recipes", "queryFilter" to "id IN [$list]") }
            .onSuccess { found -> found.forEach { recipes[it.id] = it } }
    }

    /** Whether the signed-in user may change this event. */
    fun mine(event: JsonObject) =
        store.user.value.let { it?.admin == true || it?.id == event.str("userId") }
}

/** What happened to a recipe, or to all of them if the route names none. */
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
                val anchor = remember { Anchor() }
                RoundButton(
                    Ic.Plus,
                    stringResource(R.string.timeline_add),
                    Modifier.anchor(anchor),
                ) {
                    app.scope.launch {
                        attempt { app.store.recipe(app.api.recipe(route.id).slug) }
                            .onSuccess { recipe -> tray.open(anchor.rect) { CookedTray(recipe) } }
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
                TimelineFilter(route.title, vm.type, vm::show)
            }
            if (!vm.loaded)
                item("wait") {
                    val error = vm.error
                    if (error != null)
                        Empty(
                            Ic.CloudOff,
                            stringResource(R.string.state_not_loaded),
                            error.readable().text(),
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
            items(vm.events, key = { it.id }) { event ->
                EventCard(
                    event,
                    vm.people[event.str("userId")],
                    if (route.id.isEmpty()) vm.recipes[event.str("recipeId")] else null,
                    vm.mine(event),
                    Modifier.animateItem(Springs.fade(), Springs.offset, Springs.fade()),
                ) {
                    vm.reload()
                }
            }
        }
    }
}

/** Name of the recipe, if there is one, and the kinds of events to show. */
@Composable
private fun TimelineFilter(title: String, type: String?, onType: (String?) -> Unit) {
    Column(Modifier.padding(bottom = 6.dp), Arrangement.spacedBy(10.dp)) {
        if (title.isNotEmpty())
            Text(
                title,
                Modifier.padding(horizontal = 4.dp),
                MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Mealie stores "I made this" as a comment and changes to the recipe as system events.
            val all = stringResource(R.string.timeline_all)
            val made = stringResource(R.string.timeline_made)
            val changes = stringResource(R.string.timeline_changes)
            listOf(null to all, "comment" to made, "system" to changes).forEach { (kind, label) ->
                Chip(label, type == kind) { onType(kind) }
            }
        }
    }
}

@Composable
private fun EventCard(
    event: JsonObject,
    who: String?,
    recipe: JsonObject?,
    mine: Boolean,
    modifier: Modifier,
    onChange: () -> Unit,
) {
    val app = LocalApp.current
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
            Avatar(event.str("userId"), who ?: event.str("subject"), 38.dp)
            Column(Modifier.weight(1f)) {
                Text(event.str("subject"), style = MaterialTheme.typography.titleMedium)
                Text(
                    stamp(event.str("timestamp")).text(),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                )
            }
            if (mine) {
                val anchor = remember { Anchor() }
                Icon(
                    Ic.Ellipsis,
                    stringResource(R.string.action_more),
                    Modifier.anchor(anchor)
                        .then(pressIcon { tray.open(anchor.rect) { EventTray(event, onChange) } })
                        .size(22.dp),
                    c.onSurfaceVariant,
                )
            }
        }
        event.strOrNull("eventMessage")?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge.written)
        }
        if (event.str("image") == "has image")
            AsyncImage(
                eventPhoto(app.session.baseUrl, event),
                null,
                Modifier.fillMaxWidth()
                    .aspectRatio(1.4f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surfaceContainerHigh),
                contentScale = ContentScale.Crop,
            )
        if (recipe != null) RecipeLink(recipe, "timeline-${event.id}")
    }
}

/** Leads to the recipe of an event. [source] tells the recipe page which card it came from. */
@Composable
private fun RecipeLink(recipe: JsonObject, source: String) {
    val nav = LocalNav.current
    Row(
        Modifier.fillMaxWidth()
            .pressable(scale = 0.98f) {
                nav.go(
                    Route.Dish(
                        recipe.id,
                        recipe.str("slug"),
                        recipe.name,
                        recipe.strOrNull("image"),
                        source,
                    )
                )
            }
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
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

private fun eventPhoto(base: String?, event: JsonObject): String {
    val folder = "$base/api/media/recipes/${event.str("recipeId")}/images/timeline/${event.id}"
    return "$folder/original.webp?v=${event.str("updatedAt")}"
}

@Composable
private fun EventTray(event: JsonObject, onChange: () -> Unit) {
    val app = LocalApp.current
    val tray = LocalTray.current
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var subject by remember { mutableStateOf(event.str("subject")) }
    var text by remember { mutableStateOf(event.str("eventMessage")) }
    var photo by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    fun save() {
        app.scope.launchBusy({ busy = it }) {
            attempt {
                    app.api.call(
                        "PUT",
                        "recipes/timeline/events/${event.id}",
                        json("subject" to subject.trim(), "eventMessage" to text.trim()),
                    )
                    photo?.let {
                        val upload = withContext(Dispatchers.IO) { photoUpload(ctx, it) }
                        app.api.timelinePhoto(event.id, upload)
                    }
                }
                .onSuccess {
                    tray.close()
                    onChange()
                }
                .onFailure(app.store::fail)
        }
    }
    if (deleting)
        Confirm(
            stringResource(R.string.timeline_delete_title),
            stringResource(
                R.string.timeline_delete_text,
                event.str("subject"),
                stampWritten(event.str("timestamp")),
            ),
            stringResource(R.string.action_delete),
            back = { deleting = false },
        ) {
            app.api.call("DELETE", "recipes/timeline/events/${event.id}")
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
                save()
            }
            MenuRow(Ic.Trash, stringResource(R.string.timeline_delete), c.error) { deleting = true }
        }
}
