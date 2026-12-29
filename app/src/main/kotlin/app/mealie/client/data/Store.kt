package app.mealie.client.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.annotation.StringRes
import app.mealie.client.R
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject

/** App-weiter Zustand: alles, was mehrere Screens gleichzeitig zeigen, lebt genau einmal hier. */
class Store(
    private val context: Context,
    val api: MealieApi,
    val session: SessionStore,
    private val scope: CoroutineScope,
) {
    private val dir = File(context.filesDir, "cache").apply { mkdirs() }

    private val _user = MutableStateFlow<User?>(null)
    val user: StateFlow<User?> = _user

    /**
     * Haushalte der Gruppe mit ihren Einstellungen; sie entscheiden, wer wessen Rezepte ändern
     * darf.
     */
    private val _households = MutableStateFlow<List<JsonObject>>(emptyList())
    val households: StateFlow<List<JsonObject>> = _households
    /** Eigener Haushalt mit Einstellungen, etwa dem ersten Tag der Woche. */
    val home: JsonObject?
        get() = _households.value.firstOrNull { it.id == _user.value?.householdId }

    private val _favorites = MutableStateFlow<Set<String>>(emptySet())
    val favorites: StateFlow<Set<String>> = _favorites

    private val _ratings = MutableStateFlow<Map<String, Double>>(emptyMap())
    val ratings: StateFlow<Map<String, Double>> = _ratings

    private val _ai = MutableStateFlow<AiSettings?>(null)
    val ai: StateFlow<AiSettings?> = _ai

    /** Zählt hoch, sobald sich Rezepte geändert haben; Listen laden dann leise neu. */
    private val _recipesChanged = MutableStateFlow(0)
    val recipesChanged: StateFlow<Int> = _recipesChanged
    private val _planChanged = MutableStateFlow(0)
    val planChanged: StateFlow<Int> = _planChanged
    private val _shoppingChanged = MutableStateFlow(0)
    val shoppingChanged: StateFlow<Int> = _shoppingChanged

    private val _messages = MutableSharedFlow<Txt>(extraBufferCapacity = 8)
    val messages: SharedFlow<Txt> = _messages

    private val details = ConcurrentHashMap<String, Recipe>()

    init {
        // Kommt das Netz zurück, holt die App alles nach, was währenddessen fehlte.
        runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            var lost = cm.activeNetwork == null
            cm.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onLost(network: Network) {
                        lost = true
                    }

                    override fun onAvailable(network: Network) {
                        if (!lost) return
                        lost = false
                        scope.launch {
                            delay(600)
                            if (session.loggedIn.value) reloadAll()
                        }
                    }
                }
            )
        }
    }

    fun say(text: Txt) {
        _messages.tryEmit(text)
    }

    fun say(@StringRes id: Int, vararg args: Any?) = say(txt(id, *args))

    fun fail(e: Throwable) = say(e.readable())

    fun touchRecipes() = _recipesChanged.update { it + 1 }

    fun touchPlan() = _planChanged.update { it + 1 }

    fun touchShopping() = _shoppingChanged.update { it + 1 }

    fun reloadAll() {
        refreshProfile()
        touchRecipes()
        touchPlan()
        touchShopping()
    }

    fun refreshProfile() {
        // Der Server kann inzwischen aktualisiert worden sein und mehr können als beim letzten Mal.
        scope.launch {
            runCatching { api.probe(session.baseUrl!!) }.onSuccess { session.setServer(it.version) }
        }
        scope.launch {
            _user.value = _user.value ?: read("user", User.serializer())
            if (_households.value.isEmpty())
                read("households", ListSerializer(JsonObject.serializer()))?.let {
                    _households.value = it
                }
            runCatching { api.self() }
                .onSuccess {
                    _user.value = it
                    write("user", User.serializer(), it)
                }
            launch {
                runCatching { api.all("groups/households") }
                    .onSuccess {
                        _households.value = it
                        write("households", ListSerializer(JsonObject.serializer()), it)
                    }
            }
            runCatching { api.ratings() }
                .onSuccess { list ->
                    _favorites.value =
                        list.filter { it.isFavorite }.mapTo(HashSet()) { it.recipeId }
                    _ratings.value =
                        list
                            .mapNotNull { r ->
                                r.rating?.takeIf { it > 0 }?.let { r.recipeId to it }
                            }
                            .toMap()
                }
        }
        refreshAi()
        refreshActions()
    }

    private val _actions =
        MutableStateFlow<List<kotlinx.serialization.json.JsonObject>>(emptyList())
    /** Eigene Einträge im Menü jedes Rezepts. */
    val actions: StateFlow<List<kotlinx.serialization.json.JsonObject>> = _actions

    fun refreshActions() {
        scope.launch {
            runCatching { api.all("households/recipe-actions") }.onSuccess { _actions.value = it }
        }
    }

    fun refreshAi() {
        scope.launch { runCatching { api.aiSettings() }.onSuccess { _ai.value = it } }
    }

    fun setAi(s: AiSettings) {
        _ai.value = s
    }

    fun toggleFavorite(id: String, slug: String) {
        val uid = _user.value?.id ?: return
        val on = id !in _favorites.value
        _favorites.update { if (on) it + id else it - id }
        scope.launch {
            runCatching { api.favorite(uid, slug, on) }
                .onFailure { e ->
                    _favorites.update { if (on) it - id else it + id }
                    fail(e)
                }
        }
    }

    fun rate(id: String, slug: String, value: Double) {
        val uid = _user.value?.id ?: return
        val old = _ratings.value[id]
        _ratings.update { it + (id to value) }
        scope.launch {
            runCatching { api.rate(uid, slug, value) }
                .onFailure { e ->
                    _ratings.update { if (old != null) it + (id to old) else it - id }
                    fail(e)
                }
        }
    }

    fun setUser(u: User) {
        _user.value = u
    }

    /** Dieselben Regeln wie auf dem Server, damit niemand erst beim Sichern scheitert. */
    fun canEdit(r: Recipe): Boolean {
        val u = _user.value ?: return true
        if (u.admin || u.id == r.userId || r.userId.isEmpty()) return true
        if (r.settings.locked) return false
        if (u.householdId.isEmpty() || r.householdId.isEmpty() || u.householdId == r.householdId)
            return true
        return _households.value
            .firstOrNull { it.id == r.householdId }
            ?.obj("preferences")
            ?.flag("lockRecipeEditsFromOtherHouseholds") != true
    }

    fun canDelete(r: Recipe): Boolean =
        _user.value?.let { it.admin || it.id == r.userId || r.userId.isEmpty() } ?: true

    /** Hält fest, dass gekocht wurde: im Verlauf und als letztes Mal. */
    suspend fun cooked(
        id: String,
        slug: String,
        at: java.time.Instant = java.time.Instant.now(),
        note: String = "",
        photo: Upload? = null,
    ) {
        val e =
            api.call(
                "POST",
                "recipes/timeline/events",
                json(
                    "recipeId" to id,
                    "userId" to _user.value?.id,
                    "subject" to
                        (_user.value?.displayName?.let { txt(R.string.timeline_cooked, it) }
                                ?: txt(R.string.timeline_cooked_someone))
                            .resolve(context.resources),
                    "eventType" to "comment",
                    "eventMessage" to note,
                    "timestamp" to at.toString(),
                ),
            ) as JsonObject
        if (photo != null) api.timelinePhoto(e.id, photo)
        val last = runCatching {
            moment(api.one("households/self/recipes/$slug").str("lastMade"))
        }.getOrNull()
        if (last == null || at > last) api.setLastMade(slug, at.toString())
    }

    fun cachedRecipe(slug: String): Recipe? = details[slug]

    suspend fun recipe(slug: String): Recipe {
        val r = api.recipe(slug)
        remember(r)
        return r
    }

    fun remember(r: Recipe) {
        if (details.size > 60) details.keys.take(20).forEach { details.remove(it) }
        details[r.slug] = r
    }

    fun forget(slug: String) {
        details.remove(slug)
    }

    // Kleiner Platten-Cache, damit die App ohne Wartezeit mit Inhalt startet.
    suspend fun <T> read(key: String, s: KSerializer<T>): T? =
        withContext(Dispatchers.IO) {
            runCatching { MealieJson.decodeFromString(s, File(dir, key).readText()) }.getOrNull()
        }

    suspend fun <T> write(key: String, s: KSerializer<T>, v: T) =
        withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(dir, "$key.tmp")
                tmp.writeText(MealieJson.encodeToString(s, v))
                tmp.renameTo(File(dir, key))
            }
            Unit
        }

    fun signOut() {
        val base = session.baseUrl
        val token = session.token
        val id = session.tokenId
        if (base != null && token != null && id != null)
            scope.launch { runCatching { api.revokeToken(base, token, id) } }
        session.signOut()
        _user.value = null
        _households.value = emptyList()
        _favorites.value = emptySet()
        _ratings.value = emptyMap()
        _ai.value = null
        _actions.value = emptyList()
        details.clear()
        dir.listFiles()?.forEach { it.delete() }
    }
}

fun Throwable.readable(): Txt =
    when (this) {
        is TellingException -> text
        is java.net.UnknownHostException -> txt(R.string.error_unknown_host)
        is java.net.SocketTimeoutException -> txt(R.string.error_timeout)
        is javax.net.ssl.SSLException -> txt(R.string.error_ssl)
        is java.net.ConnectException -> txt(R.string.error_no_connection)
        is java.io.IOException -> txt(R.string.error_interrupted)
        else -> message?.let(::plain) ?: txt(R.string.error_unexpected)
    }
