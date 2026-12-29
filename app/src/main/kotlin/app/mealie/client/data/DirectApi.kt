package app.mealie.client.data

import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody

/**
 * Direct access to any path Mealie offers. The admin screens use it because they work on the
 * server's own objects.
 */
interface DirectApi {
    val net: MealieHttp

    /** An empty answer (204) becomes [JsonNull]. */
    suspend fun call(
        method: String,
        path: String,
        body: JsonElement? = null,
        vararg q: Pair<String, String?>,
    ): JsonElement = element(net.send(method, path, body, *q))

    /** Like [call], but may take minutes. */
    suspend fun callLong(method: String, path: String, body: JsonElement? = null): JsonElement =
        element(
            net.execute(
                Request.Builder()
                    .url(net.url(path))
                    .method(method, (body ?: json()).toBody())
                    .build(),
                net.patientClient,
            )
        )

    suspend fun one(path: String, vararg q: Pair<String, String?>): JsonObject = net.get(path, *q)

    /** All entries of a list, whether Mealie delivers it in pages or in one piece. */
    suspend fun all(path: String, vararg q: Pair<String, String?>): List<JsonObject> =
        when (val answer = call("GET", path, null, "page" to "1", "perPage" to "-1", *q)) {
            is JsonObject -> answer.list("items")
            is JsonArray -> answer.mapNotNull { it as? JsonObject }
            else -> emptyList()
        }

    suspend fun upload(
        method: String,
        path: String,
        field: String,
        name: String,
        file: RequestBody,
        vararg more: Pair<String, String>,
    ): JsonElement {
        val form =
            MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart(field, name, file)
        more.forEach { (key, value) -> form.addFormDataPart(key, value) }
        return element(net.multipart(method, path, form.build()))
    }

    /** [path] may contain a query. The content goes straight to [to], never all into memory. */
    suspend fun download(path: String, to: OutputStream) =
        withContext(Dispatchers.IO) {
            val url = net.url(path.substringBefore('?')).newBuilder()
            if ('?' in path) url.encodedQuery(path.substringAfter('?'))
            val request = Request.Builder().url(url.build()).build()
            net.patientClient.newCall(request).await().use { response ->
                if (!response.isSuccessful)
                    throw ApiException.of(response.code, response.body.string())
                response.body.byteStream().use { it.copyTo(to) }
            }
            Unit
        }

    suspend fun download(path: String, to: File): File {
        to.outputStream().use { download(path, it) }
        return to
    }

    private suspend fun element(text: String): JsonElement =
        if (text.isBlank()) JsonNull else net.parse(text)
}

/** Query for a whole list in alphabetical order. */
internal val AllByName = arrayOf("perPage" to "-1", "orderBy" to "name", "orderDirection" to "asc")
