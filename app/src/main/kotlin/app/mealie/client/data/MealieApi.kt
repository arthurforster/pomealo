package app.mealie.client.data

import app.mealie.client.R
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/** Ein Fehler, der schon sagt, was los ist. Die Oberfläche zeigt [text] in der Sprache der App. */
open class TellingException(val text: Txt) : IOException()

class ApiException(val code: Int, text: Txt) : TellingException(text)

@OptIn(ExperimentalSerializationApi::class)
val MealieJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = true
}

sealed interface ImportEvent {
    data class Progress(val message: String) : ImportEvent

    data class Done(val slug: String) : ImportEvent

    data class Failed(val message: Txt) : ImportEvent
}

class Upload(val name: String, val mime: String, val bytes: ByteArray)

class MealieApi(private val session: SessionStore) {
    val http: OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request()
                val base = session.baseUrl?.toHttpUrlOrNull()
                // Der Token geht ausschließlich an den eigenen Mealie-Server.
                val own =
                    base != null &&
                        req.url.host == base.host &&
                        req.url.port == base.port &&
                        req.url.scheme == base.scheme
                val b =
                    req.newBuilder()
                        .header("Accept-Language", Language.forServer())
                        .removeHeader(PROBE)
                val token = session.token
                if (own && token != null && req.header("Authorization") == null)
                    b.header("Authorization", "Bearer $token")
                chain.proceed(b.build())
            }
            .build()

    /** KI-Importe (besonders Videos) dürfen lange dauern. */
    private val longHttp =
        http
            .newBuilder()
            .readTimeout(10, TimeUnit.MINUTES)
            .writeTimeout(5, TimeUnit.MINUTES)
            .build()

    /**
     * Meldet einen 401. Ob wirklich abgemeldet wird, entscheidet [isRejected] nach einer
     * Gegenprobe.
     */
    var onUnauthorized: () -> Unit = {}

    private fun url(
        path: String,
        query: List<Pair<String, String?>> = emptyList(),
        base: String? = session.baseUrl,
    ): HttpUrl {
        val root = base?.toHttpUrlOrNull() ?: throw TellingException(txt(R.string.error_address))
        return root
            .newBuilder()
            .addPathSegments("api/$path")
            .apply {
                query.forEach { (k, v) -> if (v != null) addQueryParameter(k, v) }
            }
            .build()
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { c ->
        c.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!c.isCancelled) c.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    if (c.isActive) c.resume(response) else response.close()
                }
            }
        )
    }

    private suspend fun raw(req: Request, client: OkHttpClient = http): String =
        withContext(Dispatchers.IO) {
            client.newCall(req).await().use { r ->
                val body = r.body.string()
                if (!r.isSuccessful) {
                    if (
                        r.code == 401 &&
                            session.token != null &&
                            req.header(PROBE) == null &&
                            !req.url.encodedPath.contains("/auth/")
                    )
                        onUnauthorized()
                    throw ApiException(r.code, errorText(r.code, body))
                }
                body
            }
        }

    private fun errorText(code: Int, body: String): Txt {
        val detail = runCatching {
            when (val d = MealieJson.parseToJsonElement(body).jsonObject["detail"]) {
                is JsonObject -> d["message"]?.jsonPrimitive?.contentOrNull
                is JsonPrimitive -> d.contentOrNull
                else -> null
            }
        }
            .getOrNull()
            ?.let {
                when (it) {
                    "Invalid group token" -> txt(R.string.error_invitation_expired)
                    "Invalid token" -> txt(R.string.error_link_expired)
                    else -> plain(it)
                }
            }
        return when (code) {
            401 -> txt(R.string.error_401)
            403 -> txt(R.string.error_403)
            404 -> txt(R.string.error_404)
            413 -> txt(R.string.error_413)
            422 -> detail ?: txt(R.string.error_422)
            429 -> txt(R.string.error_429)
            in 500..599 -> detail ?: txt(R.string.error_500, code)
            else -> detail ?: txt(R.string.error_code, code)
        }
    }

    private suspend inline fun <reified T> parse(body: String): T =
        withContext(Dispatchers.Default) { MealieJson.decodeFromString<T>(body) }

    private suspend inline fun <reified T> get(path: String, vararg q: Pair<String, String?>): T =
        parse(raw(Request.Builder().url(url(path, q.toList())).build()))

    private suspend fun send(
        method: String,
        path: String,
        body: JsonElement? = null,
        vararg q: Pair<String, String?>,
    ): String {
        val rb =
            (body?.toString() ?: if (method == "DELETE") null else "{}")?.toRequestBody(jsonType)
        return raw(Request.Builder().url(url(path, q.toList())).method(method, rb).build())
    }

    private suspend fun multipart(method: String, path: String, body: MultipartBody): String =
        raw(Request.Builder().url(url(path)).method(method, body).build(), longHttp)

    // ---- Anmeldung ----------------------------------------------------------------------------

    suspend fun probe(base: String): AppInfo =
        parse(raw(Request.Builder().url(url("app/about", base = base)).build()))

    suspend fun login(base: String, user: String, password: String): String {
        val form =
            FormBody.Builder()
                .add("username", user)
                .add("password", password)
                .add("remember_me", "true")
                .build()
        return parse<AuthToken>(
                raw(Request.Builder().url(url("auth/token", base = base)).post(form).build())
            )
            .accessToken
    }

    /** Aufrufe ohne Anmeldung: Konto anlegen, Passwort vergessen. */
    suspend fun open(base: String, path: String, body: JsonObject): String =
        raw(
            Request.Builder()
                .url(url(path, base = base))
                .post(body.toString().toRequestBody(jsonType))
                .build()
        )

    suspend fun oidcConfig(base: String): OidcConfig =
        parse(raw(Request.Builder().url(url("auth/oauth/native/config", base = base)).build()))

    suspend fun oidcToken(
        base: String,
        code: String,
        verifier: String,
        redirect: String,
        nonce: String,
    ): String {
        val body = buildJsonObject {
            put("code", code)
            put("code_verifier", verifier)
            put("redirect_uri", redirect)
            put("nonce", nonce)
        }
            .toString()
            .toRequestBody(jsonType)
        return parse<AuthToken>(
                raw(
                    Request.Builder()
                        .url(url("auth/oauth/native/token", base = base))
                        .post(body)
                        .build()
                )
            )
            .accessToken
    }

    suspend fun self(base: String? = session.baseUrl, token: String? = null): User {
        val r = Request.Builder().url(url("users/self", base = base))
        if (token != null) r.header("Authorization", "Bearer $token")
        return parse(raw(r.build()))
    }

    /**
     * Gegenprobe nach einem 401: Nur wenn Mealie selbst den Token zweimal ablehnt, ist er wirklich
     * ungültig. Antworten eines Reverse-Proxys, Netzfehler oder ein neu startender Server zählen
     * nicht.
     */
    suspend fun isRejected(): Boolean {
        repeat(2) { n ->
            if (n > 0) kotlinx.coroutines.delay(1500)
            val req = Request.Builder().url(url("users/self")).header(PROBE, "1").build()
            val rejected =
                withContext(Dispatchers.IO) {
                    runCatching {
                            http.newCall(req).await().use { r ->
                                r.code == 401 &&
                                    runCatching {
                                            "detail" in
                                                MealieJson.parseToJsonElement(r.body.string())
                                                    .jsonObject
                                        }
                                        .getOrDefault(false)
                            }
                        }
                        .getOrDefault(false)
                }
            if (!rejected) return false
        }
        return true
    }

    suspend fun refreshSession(): String =
        parse<AuthToken>(send("POST", "auth/refresh")).accessToken

    /** Räumt den Geräte-Token beim Abmelden auf dem Server auf. */
    suspend fun revokeToken(base: String, token: String, id: Int) {
        raw(
            Request.Builder()
                .url(url("users/api-tokens/$id", base = base))
                .header("Authorization", "Bearer $token")
                .header(PROBE, "1")
                .delete()
                .build()
        )
    }

    /** Langlebiger Token, damit man auf dem Handy angemeldet bleibt. */
    suspend fun createLongLivedToken(base: String, token: String, name: String): DeviceToken {
        val body = buildJsonObject { put("name", name) }.toString().toRequestBody(jsonType)
        val res =
            raw(
                Request.Builder()
                    .url(url("users/api-tokens", base = base))
                    .header("Authorization", "Bearer $token")
                    .post(body)
                    .build()
            )
        return parse(res)
    }

    // ---- Rezepte ------------------------------------------------------------------------------

    suspend fun recipes(query: RecipeQuery, page: Int, perPage: Int = 30): Page<RecipeSummary> {
        val q = buildList {
            add("page" to "$page")
            add("perPage" to "$perPage")
            if (query.search.isNotBlank()) add("search" to query.search.trim())
            else {
                add("orderBy" to query.sort.field)
                add("orderDirection" to query.sort.direction)
                add("orderByNullPosition" to "last")
                if (query.sort == Sort.Random) add("paginationSeed" to query.seed)
            }
            query.categories.forEach { add("categories" to it) }
            query.tags.forEach { add("tags" to it) }
            query.cookbook?.let { add("cookbook" to it) }
            query.filter()?.let { add("queryFilter" to it) }
        }
        return get("recipes", *q.toTypedArray())
    }

    suspend fun recipe(slug: String): Recipe = get("recipes/$slug")

    suspend fun recipeRaw(slug: String): JsonObject = get("recipes/$slug")

    suspend fun createRecipe(name: String): String =
        parse(send("POST", "recipes", buildJsonObject { put("name", name) }))

    suspend fun updateRecipe(slug: String, body: JsonObject): Recipe =
        parse(send("PUT", "recipes/$slug", body))

    suspend fun deleteRecipe(slug: String) {
        send("DELETE", "recipes/$slug")
    }

    suspend fun duplicateRecipe(slug: String, name: String): Recipe =
        parse(send("POST", "recipes/$slug/duplicate", buildJsonObject { put("name", name) }))

    suspend fun setLastMade(slug: String, timestamp: String) {
        send("PATCH", "recipes/$slug/last-made", buildJsonObject { put("timestamp", timestamp) })
    }

    suspend fun timelinePhoto(event: String, photo: Upload) =
        upload(
            "PUT",
            "recipes/timeline/events/$event/image",
            "image",
            photo.name,
            photo.bytes.toRequestBody(photo.mime.toMediaType()),
            "extension" to "jpg",
        )

    /** Freigabe-Link mit Ablauf in [days] Tagen. */
    suspend fun share(recipeId: String, days: Long): String =
        (call(
                "POST",
                "shared/recipes",
                app.mealie.client.data.json(
                    "recipeId" to recipeId,
                    "expiresAt" to java.time.Instant.now().plusSeconds(days * 86400).toString(),
                ),
            )
                as JsonObject)
            .id

    /** Das Archiv gibt es nur über einen Freigabe-Link; der wird danach gleich wieder gelöscht. */
    suspend fun recipeZip(recipeId: String, to: java.io.OutputStream) {
        val token = share(recipeId, 1)
        try {
            download("recipes/shared/$token/zip", to)
        } finally {
            withContext(kotlinx.coroutines.NonCancellable) {
                runCatching { call("DELETE", "shared/recipes/$token") }
            }
        }
    }

    fun importCode(data: String, link: String?, tags: Boolean): Flow<ImportEvent> {
        val body =
            json("data" to data, "url" to link, "includeTags" to tags, "includeCategories" to tags)
        if (session.server supports Feature.LinkProgress)
            return sse(
                "recipes/create/html-or-json/stream",
                body.toString().toRequestBody(jsonType),
            )
        return kotlinx.coroutines.flow.flow {
            emit(
                ImportEvent.Done(
                    (callLong("POST", "recipes/create/html-or-json", body) as JsonPrimitive).content
                )
            )
        }
    }

    fun importZip(file: PickedFile): Flow<ImportEvent> =
        kotlinx.coroutines.flow.flow {
            emit(
                ImportEvent.Done(
                    (upload("POST", "recipes/create/zip", "archive", file.name, file.body())
                            as JsonPrimitive)
                        .content
                )
            )
        }

    suspend fun setImage(slug: String, image: Upload) {
        val ext = image.mime.substringAfter('/', "jpeg").replace("jpeg", "jpg")
        multipart(
            "PUT",
            "recipes/$slug/image",
            MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "image",
                    image.name,
                    image.bytes.toRequestBody(image.mime.toMediaType()),
                )
                .addFormDataPart("extension", ext)
                .build(),
        )
    }

    suspend fun suggestions(foods: List<String>, maxMissing: Int): List<SuggestionItem> =
        get<SuggestionResponse>(
                "recipes/suggestions",
                *(foods.map { "foods" to it } +
                        listOf(
                            "limit" to "30",
                            "maxMissingFoods" to "$maxMissing",
                            "maxMissingTools" to "20",
                            "includeSubstitutions" to "true",
                        ))
                    .toTypedArray(),
            )
            .items

    suspend fun ratings(): List<UserRating> = get<UserRatings>("users/self/ratings").ratings

    suspend fun rate(userId: String, slug: String, rating: Double) {
        send(
            "POST",
            "users/$userId/ratings/$slug",
            buildJsonObject {
                put("rating", rating)
                put("isFavorite", JsonNull)
            },
        )
    }

    suspend fun favorite(userId: String, slug: String, on: Boolean) {
        send(if (on) "POST" else "DELETE", "users/$userId/favorites/$slug")
    }

    suspend fun comment(recipeId: String, text: String): Comment =
        parse(
            send(
                "POST",
                "comments",
                buildJsonObject {
                    put("recipeId", recipeId)
                    put("text", text)
                },
            )
        )

    suspend fun editComment(id: String, text: String): Comment =
        parse(send("PUT", "comments/$id", json("id" to id, "text" to text)))

    suspend fun deleteComment(id: String) {
        send("DELETE", "comments/$id")
    }

    suspend fun categories(): List<Organizer> =
        get<Page<Organizer>>(
                "organizers/categories",
                "perPage" to "-1",
                "orderBy" to "name",
                "orderDirection" to "asc",
            )
            .items

    suspend fun tags(): List<Organizer> =
        get<Page<Organizer>>(
                "organizers/tags",
                "perPage" to "-1",
                "orderBy" to "name",
                "orderDirection" to "asc",
            )
            .items

    suspend fun createOrganizer(kind: String, name: String): JsonObject =
        parse(send("POST", "organizers/$kind", buildJsonObject { put("name", name) }))

    suspend fun organizersRaw(kind: String): List<JsonObject> =
        get<Page<JsonObject>>("organizers/$kind", "perPage" to "-1").items

    suspend fun cookbooks(): List<Cookbook> =
        get<Page<Cookbook>>(
                "households/cookbooks",
                "perPage" to "-1",
                "orderBy" to "position",
                "orderDirection" to "asc",
            )
            .items

    suspend fun foods(): List<Food> =
        get<Page<Food>>("foods", "perPage" to "-1", "orderBy" to "name", "orderDirection" to "asc")
            .items

    suspend fun statistics(): Statistics = get("households/statistics")

    // ---- Import -------------------------------------------------------------------------------

    fun importAi(
        text: String?,
        link: String?,
        images: List<Upload>,
        documents: List<Upload>,
        language: String?,
        newOrganizers: Boolean,
    ): Flow<ImportEvent> {
        val mb = MultipartBody.Builder().setType(MultipartBody.FORM)
        text?.takeIf { it.isNotBlank() }?.let { mb.addFormDataPart("content", it) }
        link?.takeIf { it.isNotBlank() }?.let { mb.addFormDataPart("url", it) }
        language?.let { mb.addFormDataPart("translateLanguage", it) }
        mb.addFormDataPart("createNewOrganizers", newOrganizers.toString())
        images.forEach {
            mb.addFormDataPart("images", it.name, it.bytes.toRequestBody(it.mime.toMediaType()))
        }
        documents.forEach {
            mb.addFormDataPart("documents", it.name, it.bytes.toRequestBody(it.mime.toMediaType()))
        }
        return sse("recipes/create/ai/stream", mb.build())
    }

    fun importUrl(link: String, tags: Boolean): Flow<ImportEvent> {
        val body = buildJsonObject {
            put("url", link)
            put("includeTags", tags)
            put("includeCategories", tags)
        }.toString().toRequestBody(jsonType)
        if (session.server supports Feature.LinkProgress)
            return sse("recipes/create/url/stream", body)
        return flow {
            emit(
                ImportEvent.Done(
                    parse(
                        raw(
                            Request.Builder().url(url("recipes/create/url")).post(body).build(),
                            longHttp,
                        )
                    )
                )
            )
        }
    }

    private fun sse(path: String, body: RequestBody): Flow<ImportEvent> = callbackFlow {
        val call =
            longHttp.newCall(
                Request.Builder()
                    .url(url(path))
                    .header("Accept", "text/event-stream")
                    .post(body)
                    .build()
            )
        call.enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    close(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        response.use { r ->
                            if (!r.isSuccessful)
                                throw ApiException(r.code, errorText(r.code, r.body.string()))
                            val src = r.body.source()
                            var event = ""
                            val data = StringBuilder()
                            while (true) {
                                val line = src.readUtf8Line() ?: break
                                when {
                                    line.startsWith("event:") -> event = line.substring(6).trim()
                                    line.startsWith("data:") ->
                                        data.append(line.substring(5).trim())
                                    line.isEmpty() && data.isNotEmpty() -> {
                                        toEvent(event, data.toString())?.let { trySendBlocking(it) }
                                        event = ""
                                        data.clear()
                                    }
                                }
                            }
                        }
                        close()
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        close(e)
                    }
                }
            }
        )
        awaitClose { call.cancel() }
    }
        .buffer(64)
        .flowOn(Dispatchers.IO)

    private fun toEvent(event: String, data: String): ImportEvent? {
        val o =
            runCatching { MealieJson.parseToJsonElement(data).jsonObject }.getOrNull()
                ?: return null
        fun s(k: String) = o[k]?.jsonPrimitive?.contentOrNull.orEmpty()
        return when (event) {
            "progress" -> ImportEvent.Progress(s("message"))
            "done" -> ImportEvent.Done(s("slug"))
            "error" ->
                ImportEvent.Failed(
                    s("message").takeIf { it.isNotBlank() }?.let(::plain)
                        ?: txt(R.string.import_failed_generic)
                )
            else -> null
        }
    }

    // ---- KI-Anbieter --------------------------------------------------------------------------

    suspend fun aiSettings(): AiSettings = get("groups/ai-providers/settings")

    suspend fun saveAiSettings(s: AiSettings): AiSettings =
        parse(
            send(
                "PUT",
                "groups/ai-providers/settings",
                buildJsonObject {
                    put("defaultProviderId", s.defaultProviderId)
                    put("audioProviderId", s.audioProviderId)
                    put("imageProviderId", s.imageProviderId)
                    put("enrichNonAiImports", s.enrichNonAiImports)
                },
            )
        )

    private fun providerBody(name: String, baseUrl: String?, key: String, model: String) =
        buildJsonObject {
            put("name", name)
            put("baseUrl", baseUrl)
            put("apiKey", key)
            put("model", model)
            put("timeout", 300)
            putJsonObject("requestHeaders") {}
            putJsonObject("requestParams") {}
        }

    /**
     * Ältere Server können nicht vorab testen; dort zeigt sich ein Fehler erst beim ersten Rezept.
     */
    suspend fun testAiProvider(
        name: String,
        baseUrl: String?,
        key: String,
        model: String,
    ): AiTestResult =
        if (!(session.server supports Feature.AiProviderTest)) AiTestResult(true)
        else
            parse(
                raw(
                    Request.Builder()
                        .url(url("groups/ai-providers/providers/test"))
                        .post(
                            providerBody(name, baseUrl, key, model)
                                .toString()
                                .toRequestBody(jsonType)
                        )
                        .build(),
                    longHttp,
                )
            )

    suspend fun createAiProvider(
        name: String,
        baseUrl: String?,
        key: String,
        model: String,
    ): AiProviderSummary =
        parse(
            send("POST", "groups/ai-providers/providers", providerBody(name, baseUrl, key, model))
        )

    /** Ohne Schlüssel; den gibt Mealie nie heraus. */
    suspend fun aiProvider(id: String): JsonObject = one("groups/ai-providers/providers/$id")

    /**
     * Prüft einen gespeicherten Anbieter mit den Angaben aus [body]. Fehlt dort „apiKey“, gilt der
     * gespeicherte.
     */
    suspend fun testAiProvider(id: String, body: JsonObject): AiTestResult =
        MealieJson.decodeFromJsonElement(
            AiTestResult.serializer(),
            callLong("POST", "groups/ai-providers/providers/$id/test", body),
        )

    suspend fun saveAiProvider(id: String, body: JsonObject) {
        call("PUT", "groups/ai-providers/providers/$id", body)
    }

    suspend fun deleteAiProvider(id: String) {
        send("DELETE", "groups/ai-providers/providers/$id")
    }

    // ---- Essensplan ---------------------------------------------------------------------------

    /** [weeks] holt auch, was für eine ganze Woche geplant ist. */
    suspend fun plan(start: String, end: String, weeks: Boolean = false): List<PlanEntry> =
        get<Page<PlanEntry>>(
                "households/mealplans",
                "start_date" to start,
                "end_date" to end,
                "include_week_entries" to "$weeks",
                "perPage" to "-1",
            )
            .items

    suspend fun addPlan(
        date: String,
        type: MealType,
        recipeId: String?,
        title: String,
        end: String? = null,
        scale: Double = 1.0,
    ): PlanEntry =
        parse(
            send(
                "POST",
                "households/mealplans",
                buildJsonObject {
                    put("date", date)
                    put("entryType", type.name.lowercase())
                    put("title", title)
                    put("recipeId", recipeId)
                    put("endDate", end)
                    put("recipeScale", scale)
                },
            )
        )

    suspend fun randomPlan(date: String, type: MealType, end: String? = null): PlanEntry =
        parse(
            send(
                "POST",
                "households/mealplans/random",
                buildJsonObject {
                    put("date", date)
                    put("entryType", type.name.lowercase())
                    put("endDate", end)
                },
            )
        )

    suspend fun updatePlan(e: PlanEntry): PlanEntry =
        parse(
            send(
                "PUT",
                "households/mealplans/${e.id}",
                buildJsonObject {
                    put("id", e.id)
                    put("date", e.date)
                    put("endDate", e.endDate)
                    put("entryType", e.entryType.name.lowercase())
                    put("title", e.title)
                    put("text", e.text)
                    put("recipeId", e.recipeId)
                    put("recipeScale", e.recipeScale)
                    put("groupId", e.groupId)
                    put("userId", e.userId)
                },
            )
        )

    suspend fun deletePlan(id: Int) {
        send("DELETE", "households/mealplans/$id")
    }

    // ---- Einkaufsliste ------------------------------------------------------------------------

    suspend fun shoppingLists(): List<ShoppingListSummary> =
        get<Page<ShoppingListSummary>>(
                "households/shopping/lists",
                "perPage" to "-1",
                "orderBy" to "created_at",
                "orderDirection" to "asc",
            )
            .items

    suspend fun shoppingList(id: String): ShoppingList = get("households/shopping/lists/$id")

    suspend fun createShoppingList(name: String): ShoppingListSummary =
        parse(send("POST", "households/shopping/lists", buildJsonObject { put("name", name) }))

    suspend fun deleteShoppingList(id: String) {
        send("DELETE", "households/shopping/lists/$id")
    }

    suspend fun labels(): List<MLabel> =
        get<Page<MLabel>>(
                "groups/labels",
                "perPage" to "-1",
                "orderBy" to "name",
                "orderDirection" to "asc",
            )
            .items

    /** Ohne Kennung wird die Kategorie neu angelegt. */
    suspend fun saveLabel(l: MLabel) {
        val new = l.id.isEmpty()
        send(
            if (new) "POST" else "PUT",
            if (new) "groups/labels" else "groups/labels/${l.id}",
            buildJsonObject {
                put("name", l.name)
                put("color", l.color)
                if (!new) {
                    put("id", l.id)
                    put("groupId", l.groupId)
                }
            },
        )
    }

    suspend fun deleteLabel(id: String) {
        send("DELETE", "groups/labels/$id")
    }

    suspend fun addShoppingItem(listId: String, parsed: Ingredient?, text: String): ShoppingChange {
        val food = parsed?.food?.takeIf { it.id != null }
        return parse(
            send(
                "POST",
                "households/shopping/items",
                buildJsonObject {
                    put("shoppingListId", listId)
                    if (food != null) {
                        put("quantity", parsed.quantity?.takeIf { it > 0 } ?: 1.0)
                        put("foodId", food.id)
                        put("unitId", parsed.unit?.id)
                        put("labelId", food.labelId ?: food.label?.id)
                        put("note", parsed.note.orEmpty())
                    } else {
                        put("quantity", if (text.any(Char::isDigit)) 0.0 else 1.0)
                        put("note", text)
                    }
                },
            )
        )
    }

    /** Aktualisiert Einträge auf Basis des Server-Objekts, damit keine Felder verloren gehen. */
    suspend fun setShoppingChecked(items: List<ShoppingItem>, checked: Boolean) {
        if (items.isEmpty()) return
        send(
            "PUT",
            "households/shopping/items",
            buildJsonArray {
                items.forEach { i ->
                    add(
                        buildJsonObject {
                            put("id", i.id)
                            put("shoppingListId", i.shoppingListId)
                            put("quantity", i.quantity)
                            put("note", i.note)
                            put("foodId", i.foodId)
                            put("unitId", i.unitId)
                            put("labelId", i.labelId)
                            put("position", i.position)
                            put("checked", checked)
                        }
                    )
                }
            },
        )
    }

    suspend fun saveShoppingItem(i: ShoppingItem) {
        send(
            "PUT",
            "households/shopping/items/${i.id}",
            buildJsonObject {
                put("shoppingListId", i.shoppingListId)
                put("quantity", i.quantity)
                put("note", i.note.orEmpty())
                put("foodId", i.foodId)
                put("unitId", i.unitId)
                put("labelId", i.labelId)
                put("position", i.position)
                put("checked", i.checked)
            },
        )
    }

    suspend fun deleteShoppingItems(ids: List<String>) {
        if (ids.isEmpty()) return
        ids.chunked(40).forEach { chunk ->
            send(
                "DELETE",
                "households/shopping/items",
                null,
                *chunk.map { "ids" to it }.toTypedArray(),
            )
        }
    }

    /**
     * [only] nennt je Rezept die gewünschten Zutaten; ohne Angabe kommen alle, die nicht im Haus
     * sind.
     */
    suspend fun addRecipesToShopping(
        listId: String,
        recipes: List<Pair<String, Double>>,
        only: Map<String, List<JsonObject>>? = null,
    ) {
        send(
            "POST",
            "households/shopping/lists/$listId/recipe",
            buildJsonArray {
                recipes.forEach { (id, scale) ->
                    add(
                        buildJsonObject {
                            put("recipeId", id)
                            put("recipeIncrementQuantity", scale)
                            only?.get(id)?.let { put("recipeIngredients", JsonArray(it)) }
                        }
                    )
                }
            },
        )
    }

    suspend fun parseIngredients(lines: List<String>): List<JsonObject> =
        parse(
            send(
                "POST",
                "parser/ingredients",
                buildJsonObject {
                    put("parser", "nlp")
                    put("ingredients", JsonArray(lines.map { JsonPrimitive(it) }))
                },
            )
        )

    // ---- Verwaltung: direkter Zugriff auf alles, was Mealie anbietet ----------------------------

    /** Eine leere Antwort (204) wird zu JsonNull. */
    suspend fun call(
        method: String,
        path: String,
        body: JsonElement? = null,
        vararg q: Pair<String, String?>,
    ): JsonElement {
        val text =
            if (method == "GET") raw(Request.Builder().url(url(path, q.toList())).build())
            else send(method, path, body, *q)
        return if (text.isBlank()) JsonNull else parse(text)
    }

    suspend fun one(path: String, vararg q: Pair<String, String?>): JsonObject = get(path, *q)

    /** Alle Einträge einer Liste, egal ob Mealie sie in Seiten oder am Stück liefert. */
    suspend fun all(path: String, vararg q: Pair<String, String?>): List<JsonObject> =
        when (val r = call("GET", path, null, "page" to "1", "perPage" to "-1", *q)) {
            is JsonObject -> r.list("items")
            is JsonArray -> r.mapNotNull { it as? JsonObject }
            else -> emptyList()
        }

    /** Wie [call], darf aber lange dauern. */
    suspend fun callLong(method: String, path: String, body: JsonElement? = null): JsonElement {
        val text =
            raw(
                Request.Builder()
                    .url(url(path))
                    .method(method, (body?.toString() ?: "{}").toRequestBody(jsonType))
                    .build(),
                longHttp,
            )
        return if (text.isBlank()) JsonNull else parse(text)
    }

    suspend fun upload(
        method: String,
        path: String,
        field: String,
        name: String,
        file: RequestBody,
        vararg more: Pair<String, String>,
    ): JsonElement {
        val mb =
            MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart(field, name, file)
        more.forEach { (k, v) -> mb.addFormDataPart(k, v) }
        val text = multipart(method, path, mb.build())
        return if (text.isBlank()) JsonNull else parse(text)
    }

    /** [path] darf eine Abfrage enthalten. Der Inhalt fließt direkt nach [to]. */
    suspend fun download(path: String, to: java.io.OutputStream) =
        withContext(Dispatchers.IO) {
            val u =
                url(path.substringBefore('?'))
                    .newBuilder()
                    .apply { if ('?' in path) encodedQuery(path.substringAfter('?')) }
                    .build()
            longHttp.newCall(Request.Builder().url(u).build()).await().use { r ->
                if (!r.isSuccessful) throw ApiException(r.code, errorText(r.code, r.body.string()))
                r.body.byteStream().use { it.copyTo(to) }
            }
            Unit
        }

    suspend fun download(path: String, to: java.io.File): java.io.File {
        to.outputStream().use { download(path, it) }
        return to
    }

    // ---- Medien -------------------------------------------------------------------------------

    enum class ImageSize(val file: String) {
        Tiny("tiny-original.webp"),
        Card("min-original.webp"),
        Full("original.webp"),
    }

    fun image(recipeId: String, version: String?, size: ImageSize): String? {
        val base = session.baseUrl ?: return null
        if (version.isNullOrBlank()) return null
        return "$base/api/media/recipes/$recipeId/images/${size.file}?v=$version"
    }

    private companion object {
        const val PROBE = "X-Mealie-App-Probe"
        val jsonType = "application/json".toMediaType()
    }
}
