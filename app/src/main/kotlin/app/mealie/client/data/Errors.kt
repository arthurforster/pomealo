package app.mealie.client.data

import app.mealie.client.R
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** An error that already says what is wrong. The interface shows [text] in the app's language. */
open class TellingException(val text: Txt) : IOException()

/** Mealie answered with the HTTP status [code]. */
class ApiException(val code: Int, text: Txt) : TellingException(text) {
    companion object {
        /** [body] is what the server sent along; Mealie often explains itself there. */
        fun of(code: Int, body: String) = ApiException(code, explain(code, body))

        private fun explain(code: Int, body: String): Txt {
            val detail = detail(body)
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

        /**
         * "detail" is a text or an object with a message. Validation errors send a list instead.
         */
        private fun detail(body: String): Txt? {
            val message = runCatching {
                when (val d = MealieJson.parseToJsonElement(body).jsonObject["detail"]) {
                    is JsonObject -> d["message"]?.jsonPrimitive?.contentOrNull
                    is JsonPrimitive -> d.contentOrNull
                    else -> null
                }
            }
                .getOrNull()
            return when (message) {
                null -> null
                "Invalid group token" -> txt(R.string.error_invitation_expired)
                "Invalid token" -> txt(R.string.error_link_expired)
                else -> plain(message)
            }
        }
    }
}

fun Throwable.readable(): Txt =
    when (this) {
        is TellingException -> text
        is UnknownHostException -> txt(R.string.error_unknown_host)
        is SocketTimeoutException -> txt(R.string.error_timeout)
        is SSLException -> txt(R.string.error_ssl)
        is ConnectException -> txt(R.string.error_no_connection)
        is IOException -> txt(R.string.error_interrupted)
        else -> message?.let(::plain) ?: txt(R.string.error_unexpected)
    }
