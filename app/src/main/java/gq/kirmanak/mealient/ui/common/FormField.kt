package gq.kirmanak.mealient.ui.common

import androidx.compose.runtime.Immutable
import gq.kirmanak.mealient.datasource.api.at
import gq.kirmanak.mealient.datasource.api.string
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Input which edits a single value of a JSON object. The key may be a path to a nested value.
 */
@Immutable
internal sealed interface FormField {
    val key: String
    val label: UiText
    val isRequired: Boolean get() = false

    data class Text(
        override val key: String,
        override val label: UiText,
        val kind: Kind = Kind.LINE,
        override val isRequired: Boolean = false,
        val hint: UiText? = null,
        val suggestions: List<String> = emptyList(),
    ) : FormField {
        enum class Kind { LINE, MULTILINE, NUMBER, EMAIL, URL, PASSWORD }
    }

    data class Switch(
        override val key: String,
        override val label: UiText,
    ) : FormField

    data class Choice(
        override val key: String,
        override val label: UiText,
        val options: List<Option>,
    ) : FormField

    /**
     * A list of texts. New ones can be typed in only if [canCreate].
     */
    data class Tags(
        override val key: String,
        override val label: UiText,
        val options: List<String>,
        val canCreate: Boolean,
    ) : FormField

    data class MultiChoice(
        override val key: String,
        override val label: UiText,
        val options: List<Option>,
    ) : FormField

    /**
     * The value is a URI of the selected file.
     */
    data class File(
        override val key: String,
        override val label: UiText,
        val mimeType: String,
        override val isRequired: Boolean = false,
    ) : FormField

    data class Option(val value: String, val label: UiText)
}

internal fun List<FormField>.areFilled(values: JsonObject): Boolean =
    all { !it.isRequired || values.string(it.key).isNotBlank() }

internal fun JsonObject.strings(path: String): List<String> =
    (at(path) as? JsonArray).orEmpty().filterIsInstance<JsonPrimitive>().map { it.content }

internal fun List<String>.toJson(): JsonArray = JsonArray(map { JsonPrimitive(it) })
