package app.mealie.client.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

// Verwaltungsseiten arbeiten direkt auf den Objekten des Servers. So gehen beim Speichern keine
// Felder verloren, die die App nicht zeigt.

fun JsonObject.str(k: String): String = (this[k] as? JsonPrimitive)?.contentOrNull.orEmpty()

fun JsonObject.strOrNull(k: String): String? = str(k).takeIf { it.isNotBlank() }

fun JsonObject.flag(k: String): Boolean = (this[k] as? JsonPrimitive)?.booleanOrNull == true

fun JsonObject.number(k: String): Double = (this[k] as? JsonPrimitive)?.doubleOrNull ?: 0.0

fun JsonObject.int(k: String): Int = number(k).toInt()

fun JsonObject.obj(k: String): JsonObject? = this[k] as? JsonObject

fun JsonObject.list(k: String): List<JsonObject> =
    (this[k] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

fun JsonObject.strings(k: String): List<String> =
    (this[k] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }

val JsonObject.id: String
    get() = str("id")
val JsonObject.name: String
    get() = str("name")

fun json(vararg p: Pair<String, Any?>): JsonObject =
    JsonObject(p.associate { (k, v) -> k to v.toJson() })

fun JsonObject.with(vararg p: Pair<String, Any?>): JsonObject =
    JsonObject(this + p.associate { (k, v) -> k to v.toJson() })

fun Any?.toJson(): JsonElement =
    when (this) {
        null -> JsonNull
        is JsonElement -> this
        is String -> JsonPrimitive(this)
        is Boolean -> JsonPrimitive(this)
        is Number -> JsonPrimitive(this)
        is Map<*, *> -> JsonObject(entries.associate { (k, v) -> k.toString() to v.toJson() })
        is Iterable<*> -> JsonArray(map { it.toJson() })
        else -> JsonPrimitive(toString())
    }
