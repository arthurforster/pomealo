package app.mealie.client.data

import app.mealie.client.R
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

@OptIn(ExperimentalSerializationApi::class)
val MealieJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = true
}

/**
 * The connection to the server: builds addresses, sends requests, reads answers and turns failures
 * into an [ApiException]. It knows no particular call; those are in the files ending in `Api.kt`.
 */
class MealieHttp(private val session: SessionStore) {
    val client: OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .addInterceptor(SessionInterceptor(session))
            .build()

    /** AI imports may take minutes, videos above all. */
    val patientClient: OkHttpClient =
        client
            .newBuilder()
            .readTimeout(10, TimeUnit.MINUTES)
            .writeTimeout(5, TimeUnit.MINUTES)
            .build()

    /** Null for development builds, which count as new enough for everything. */
    val server
        get() = session.server

    /** Reports a 401. [AccountApi.isRejected] double-checks before anyone is signed out. */
    var onUnauthorized: () -> Unit = {}

    /** [path] is relative to `/api/`, [base] a server other than the one signed in to. */
    fun url(
        path: String,
        query: List<Pair<String, String?>> = emptyList(),
        base: String? = null,
    ): HttpUrl {
        val root =
            (base ?: session.baseUrl)?.toHttpUrlOrNull()
                ?: throw TellingException(txt(R.string.error_address))
        val builder = root.newBuilder().addPathSegments("api/$path")
        query.forEach { (key, value) -> if (value != null) builder.addQueryParameter(key, value) }
        return builder.build()
    }

    /** Sends [request] and returns the text of the answer. */
    suspend fun execute(request: Request, client: OkHttpClient = this.client): String =
        withContext(Dispatchers.IO) {
            client.newCall(request).await().use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) {
                    if (response.code == 401 && isAboutSession(request)) onUnauthorized()
                    throw ApiException.of(response.code, body)
                }
                body
            }
        }

    /** A wrong password also ends in a 401 but says nothing about the current session. */
    private fun isAboutSession(request: Request) =
        session.token != null &&
            request.header(PROBE) == null &&
            !request.url.encodedPath.contains("/auth/")

    /** Whether Mealie itself, not a proxy in front of it, refuses [request] with a 401. */
    suspend fun isDenied(request: Request): Boolean =
        withContext(Dispatchers.IO) {
            attempt {
                    client.newCall(request.newBuilder().header(PROBE, "1").build()).await().use {
                        it.code == 401 && isMealieError(it.body.string())
                    }
                }
                .getOrDefault(false)
        }

    private fun isMealieError(body: String) = runCatching {
        "detail" in MealieJson.parseToJsonElement(body).jsonObject
    }
        .getOrDefault(false)

    suspend inline fun <reified T> parse(body: String): T =
        withContext(Dispatchers.Default) { MealieJson.decodeFromString<T>(body) }

    suspend inline fun <reified T> get(path: String, vararg query: Pair<String, String?>): T =
        parse(send("GET", path, null, *query))

    suspend fun send(
        method: String,
        path: String,
        body: JsonElement? = null,
        vararg query: Pair<String, String?>,
    ): String {
        val content =
            when {
                method == "GET" -> null
                body != null -> body.toBody()
                method == "DELETE" -> null
                else -> json().toBody()
            }
        return execute(
            Request.Builder().url(url(path, query.toList())).method(method, content).build()
        )
    }

    suspend fun multipart(method: String, path: String, body: MultipartBody): String =
        execute(Request.Builder().url(url(path)).method(method, body).build(), patientClient)

    companion object {
        /** Marks requests whose 401 is not reported. Removed before anything is sent. */
        const val PROBE = "X-Mealie-App-Probe"
    }
}

private val jsonType = "application/json".toMediaType()

internal fun JsonElement.toBody(): RequestBody = toString().toRequestBody(jsonType)

/** Cancelling the coroutine cancels the request. */
internal suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(
        object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!continuation.isCancelled) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isActive) continuation.resume(response) else response.close()
            }
        }
    )
}
