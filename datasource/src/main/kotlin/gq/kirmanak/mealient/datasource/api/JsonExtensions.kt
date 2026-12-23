package gq.kirmanak.mealient.datasource.api

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Finds a possibly nested value, e.g. "preferences.privateGroup".
 */
fun JsonObject.at(path: String): JsonElement? = path.split('.')
    .fold<String, JsonElement?>(this) { element, key -> (element as? JsonObject)?.get(key) }
    ?.takeUnless { it is JsonNull }

fun JsonObject.string(path: String): String = (at(path) as? JsonPrimitive)?.content.orEmpty()

fun JsonObject.boolean(path: String): Boolean = (at(path) as? JsonPrimitive)?.booleanOrNull ?: false

fun JsonObject.double(path: String): Double? = (at(path) as? JsonPrimitive)?.doubleOrNull

fun JsonObject.child(path: String): JsonObject? = at(path) as? JsonObject

fun JsonObject.children(path: String): List<JsonObject> =
    (at(path) as? JsonArray).orEmpty().filterIsInstance<JsonObject>()

/**
 * Copy of the object with one possibly nested value replaced.
 */
fun JsonObject.with(path: String, value: JsonElement): JsonObject {
    val key = path.substringBefore('.')
    val rest = path.substringAfter('.', missingDelimiterValue = "")
    val newValue = if (rest.isEmpty()) value else (child(key) ?: JsonObject(emptyMap())).with(rest, value)
    return JsonObject(this + (key to newValue))
}

fun JsonObject.with(path: String, value: String?): JsonObject = with(path, JsonPrimitive(value))

fun jsonObjectOf(vararg values: Pair<String, Any?>): JsonObject = JsonObject(
    values.associate { (key, value) ->
        key to when (value) {
            null -> JsonNull
            is JsonElement -> value
            is Boolean -> JsonPrimitive(value)
            is Number -> JsonPrimitive(value)
            else -> JsonPrimitive(value.toString())
        }
    }
)
