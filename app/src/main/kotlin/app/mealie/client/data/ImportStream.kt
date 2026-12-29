package app.mealie.client.data

import app.mealie.client.R
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.jsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okio.BufferedSource

sealed interface ImportEvent {
    data class Progress(val message: String) : ImportEvent

    data class Done(val slug: String) : ImportEvent

    data class Failed(val message: Txt) : ImportEvent
}

/** Posts [body] and passes on what Mealie reports while it works (server-sent events). */
fun MealieHttp.sse(path: String, body: RequestBody): Flow<ImportEvent> = callbackFlow {
    val call =
        patientClient.newCall(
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
                    response.use {
                        if (!it.isSuccessful) throw ApiException.of(it.code, it.body.string())
                        readImportEvents(it.body.source()) { event ->
                            trySendBlocking(event)
                        }
                    }
                    close()
                } catch (e: Exception) {
                    close(e)
                }
            }
        }
    )
    awaitClose { call.cancel() }
}
    .buffer(64)
    .flowOn(Dispatchers.IO)

/** An event is a few `event:` and `data:` lines followed by an empty one. */
internal fun readImportEvents(source: BufferedSource, onEvent: (ImportEvent) -> Unit) {
    var event = ""
    val data = StringBuilder()
    while (true) {
        val line = source.readUtf8Line() ?: break
        when {
            line.startsWith("event:") -> event = line.substring(6).trim()
            line.startsWith("data:") -> data.append(line.substring(5).trim())
            line.isEmpty() && data.isNotEmpty() -> {
                importEvent(event, data.toString())?.let(onEvent)
                event = ""
                data.clear()
            }
        }
    }
}

private fun importEvent(event: String, data: String): ImportEvent? {
    val content =
        runCatching { MealieJson.parseToJsonElement(data).jsonObject }.getOrNull() ?: return null
    return when (event) {
        "progress" -> ImportEvent.Progress(content.str("message"))
        "done" -> ImportEvent.Done(content.str("slug"))
        "error" ->
            ImportEvent.Failed(
                content.strOrNull("message")?.let(::plain) ?: txt(R.string.import_failed_generic)
            )
        else -> null
    }
}
