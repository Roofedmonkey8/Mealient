package gq.kirmanak.mealient.ui.recipes.edit

import gq.kirmanak.mealient.data.recipes.edit.recipeField
import gq.kirmanak.mealient.database.recipe.entity.IngredientFormat
import gq.kirmanak.mealient.database.recipe.entity.formatQuantity
import gq.kirmanak.mealient.database.recipe.entity.parseQuantity
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.child
import gq.kirmanak.mealient.datasource.api.children
import gq.kirmanak.mealient.datasource.api.double
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.models.OrganizerType
import gq.kirmanak.mealient.ui.common.strings
import gq.kirmanak.mealient.ui.common.toJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Converts the recipe to simple texts which can be edited and back. Parts of the recipe which
 * weren't edited are never sent to the server because the form doesn't show everything they have.
 */
internal class RecipeForm(private val recipe: JsonObject) {

    val initial: JsonObject = JsonObject(
        buildMap {
            TEXT_FIELDS.forEach { put(it, JsonPrimitive(recipe.string(it))) }
            NUMBER_FIELDS.forEach { field ->
                val number = recipe.double(field)?.takeIf { it > 0 }
                put(field, JsonPrimitive(number?.let { formatNumber(it) }.orEmpty()))
            }
            TIME_FIELDS.forEach { (secondsField, minutesField) ->
                val minutes = recipe.double(secondsField)?.let { (it / SECONDS_IN_MINUTE).roundToInt() }
                put(minutesField, JsonPrimitive(minutes?.toString().orEmpty()))
            }
            OrganizerType.entries.forEach { type ->
                put(type.recipeField, recipe.children(type.recipeField).map { it.string("name") }.toJson())
            }
            put(FIELD_NUTRITION, JsonObject(NUTRIENTS.associateWith { JsonPrimitive(recipe.string("nutrition.$it")) }))
            put(FIELD_SETTINGS, JsonObject(SETTINGS.associateWith { JsonPrimitive(recipe.boolean("settings.$it")) }))
            put(FIELD_INGREDIENTS, JsonArray(recipe.children(FIELD_INGREDIENTS).map { ingredientToForm(it) }))
            put(FIELD_STEPS, JsonArray(recipe.children(FIELD_STEPS).map { stepToForm(it) }))
            put(FIELD_NOTES, JsonArray(recipe.children(FIELD_NOTES).map { noteToForm(it) }))
        }
    )

    /**
     * Returns only what is different from the [initial] state.
     */
    fun toPatch(form: JsonObject, catalog: Catalog): JsonObject = JsonObject(
        buildMap {
            fun isChanged(field: String) = form[field] != initial[field]

            TEXT_FIELDS.filter(::isChanged).forEach { put(it, JsonPrimitive(form.string(it).trim())) }
            NUMBER_FIELDS.filter(::isChanged).forEach { put(it, JsonPrimitive(parseQuantity(form.string(it)) ?: 0.0)) }
            TIME_FIELDS.filter { isChanged(it.value) }.forEach { (secondsField, minutesField) ->
                val minutes = parseQuantity(form.string(minutesField))?.takeIf { it > 0 }
                put(secondsField, JsonPrimitive(minutes?.let { (it * SECONDS_IN_MINUTE).roundToLong() }))
            }
            OrganizerType.entries.filter { isChanged(it.recipeField) }.forEach { type ->
                val known = recipe.children(type.recipeField) + catalog.organizers[type].orEmpty()
                put(type.recipeField, JsonArray(form.strings(type.recipeField).map { findOrCreate(it, known) }))
            }
            if (isChanged(FIELD_NUTRITION)) {
                val nutrition = NUTRIENTS.associateWith { nutrient ->
                    JsonPrimitive(form.string("nutrition.$nutrient").trim().ifEmpty { null })
                }
                put(FIELD_NUTRITION, JsonObject(recipe.child(FIELD_NUTRITION).orEmpty() + nutrition))
            }
            if (isChanged(FIELD_SETTINGS)) {
                put(FIELD_SETTINGS, JsonObject(recipe.child(FIELD_SETTINGS).orEmpty() + form.child(FIELD_SETTINGS).orEmpty()))
            }
            if (isChanged(FIELD_INGREDIENTS)) {
                put(FIELD_INGREDIENTS, JsonArray(form.children(FIELD_INGREDIENTS).map { formToIngredient(it, catalog) }))
            }
            if (isChanged(FIELD_STEPS)) {
                put(FIELD_STEPS, JsonArray(form.children(FIELD_STEPS).map { formToStep(it) }))
            }
            if (isChanged(FIELD_NOTES)) put(FIELD_NOTES, JsonArray(form.children(FIELD_NOTES)))
        }
    )

    private fun formToIngredient(form: JsonObject, catalog: Catalog): JsonObject {
        val id = form.string(FIELD_REFERENCE_ID)
        val original = recipe.children(FIELD_INGREDIENTS).find { it.string(FIELD_REFERENCE_ID) == id }
        val initialForm = original?.let { ingredientToForm(it) }

        val changes = mutableMapOf<String, JsonElement>()
        fun ifChanged(field: String, convert: (String) -> JsonElement) {
            if (form.string(field) != initialForm?.string(field)) {
                changes[field] = convert(form.string(field).trim())
            }
        }
        ifChanged("title") { JsonPrimitive(it.ifEmpty { null }) }
        ifChanged("note") { JsonPrimitive(it) }
        ifChanged("quantity") { JsonPrimitive(parseQuantity(it)) }
        ifChanged("unit") { if (it.isEmpty()) JsonNull else findOrCreate(it, catalog.units) }
        ifChanged("food") { if (it.isEmpty()) JsonNull else findOrCreate(it, catalog.foods) }

        // The server generates the text only if there is none
        val base = original ?: jsonObjectOf(FIELD_REFERENCE_ID to id)
        return JsonObject(base - "display" + changes)
    }

    private fun formToStep(form: JsonObject): JsonObject {
        val id = form.string("id")
        val original = recipe.children(FIELD_STEPS).find { it.string("id") == id }
        val references = form.strings("ingredients")
        val isSameReferences = original != null && references == stepToForm(original).strings("ingredients")
        val changes = buildMap {
            put("id", JsonPrimitive(id))
            put("title", JsonPrimitive(form.string("title").trim()))
            put("text", JsonPrimitive(form.string("text").trim()))
            if (!isSameReferences) {
                put(FIELD_STEP_INGREDIENTS, JsonArray(references.map { jsonObjectOf(FIELD_REFERENCE_ID to it) }))
            }
        }
        return JsonObject(original.orEmpty() + changes)
    }

    /**
     * What the server already has. Everything else is created when the recipe is saved.
     */
    data class Catalog(
        val foods: List<JsonObject> = emptyList(),
        val units: List<JsonObject> = emptyList(),
        val organizers: Map<OrganizerType, List<JsonObject>> = emptyMap(),
    )

    companion object {
        const val FIELD_NAME = "name"
        const val FIELD_NUTRITION = "nutrition"
        const val FIELD_SETTINGS = "settings"
        const val FIELD_INGREDIENTS = "recipeIngredient"
        const val FIELD_STEPS = "recipeInstructions"
        const val FIELD_NOTES = "notes"
        const val FIELD_REFERENCE_ID = "referenceId"
        private const val FIELD_STEP_INGREDIENTS = "ingredientReferences"
        private const val SECONDS_IN_MINUTE = 60

        private val TEXT_FIELDS = listOf(
            FIELD_NAME, "description", "recipeYield", "orgURL", "totalTime", "prepTime", "performTime",
        )
        private val NUMBER_FIELDS = listOf("recipeServings", "recipeYieldQuantity")
        private val TIME_FIELDS = mapOf(
            "totalTimeSeconds" to "totalMinutes",
            "prepTimeSeconds" to "prepMinutes",
            "performTimeSeconds" to "performMinutes",
        )
        val NUTRIENTS = listOf(
            "calories", "carbohydrateContent", "cholesterolContent", "fatContent", "fiberContent",
            "proteinContent", "saturatedFatContent", "sodiumContent", "sugarContent", "transFatContent",
            "unsaturatedFatContent",
        )
        val SETTINGS = listOf(
            "public", "showNutrition", "showAssets", "landscapeView", "disableComments", "locked",
        )

        fun newIngredient(): JsonObject = ingredientToForm(jsonObjectOf())

        fun newStep(): JsonObject = stepToForm(jsonObjectOf())

        fun newNote(): JsonObject = noteToForm(jsonObjectOf())

        fun ingredientToForm(ingredient: JsonObject): JsonObject = jsonObjectOf(
            FIELD_REFERENCE_ID to ingredient.string(FIELD_REFERENCE_ID).ifEmpty { newId() },
            "title" to ingredient.string("title"),
            "quantity" to ingredient.double("quantity")?.takeIf { it > 0 }?.let { formatNumber(it) }.orEmpty(),
            "unit" to ingredient.string("unit.name"),
            "food" to ingredient.string("food.name"),
            "note" to ingredient.string("note"),
            "recipe" to ingredient.string("referencedRecipe.name"),
        )

        private fun stepToForm(step: JsonObject): JsonObject = jsonObjectOf(
            "id" to step.string("id").ifEmpty { newId() },
            "title" to step.string("title"),
            "text" to step.string("text"),
            "ingredients" to step.children(FIELD_STEP_INGREDIENTS)
                .map { it.string(FIELD_REFERENCE_ID) }
                .filter { it.isNotEmpty() }
                .toJson(),
        )

        private fun noteToForm(note: JsonObject): JsonObject = JsonObject(
            note + jsonObjectOf(
                FIELD_REFERENCE_ID to note.string(FIELD_REFERENCE_ID).ifEmpty { newId() },
                "title" to note.string("title"),
                "text" to note.string("text"),
            )
        )

        fun describeIngredient(form: JsonObject): String {
            val food = form.string("food").ifEmpty { form.string("recipe") }
            return IngredientFormat(
                unit = form.string("unit").ifEmpty { null },
                food = food.ifEmpty { null },
            ).format(parseQuantity(form.string("quantity")), form.string("note"))
        }

        /**
         * Returns the first text which should be a number but isn't.
         */
        fun findInvalidNumber(form: JsonObject): String? {
            val texts = (NUMBER_FIELDS + TIME_FIELDS.values).map { form.string(it) } +
                    form.children(FIELD_INGREDIENTS).map { it.string("quantity") }
            return texts.firstOrNull { it.isNotBlank() && parseQuantity(it) == null }
        }

        private fun findOrCreate(name: String, known: List<JsonObject>): JsonObject {
            val fields = listOf("name", "pluralName", "abbreviation", "pluralAbbreviation")
            return fields.firstNotNullOfOrNull { field ->
                known.find { it.string(field).equals(name.trim(), ignoreCase = true) }
            } ?: jsonObjectOf("name" to name.trim())
        }

        /**
         * Fractions are easier to read but must not change the number.
         */
        private fun formatNumber(number: Double): String {
            val fraction = formatQuantity(number)
            val isPrecise = abs((parseQuantity(fraction) ?: 0.0) - number) < FRACTION_PRECISION
            return if (isPrecise) fraction else formatQuantity(number, useFraction = false)
        }

        private const val FRACTION_PRECISION = 0.0005

        private fun newId() = UUID.randomUUID().toString()
    }
}
