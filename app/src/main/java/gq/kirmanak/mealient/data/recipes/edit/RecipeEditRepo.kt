package gq.kirmanak.mealient.data.recipes.edit

import gq.kirmanak.mealient.data.baseurl.ServerInfoRepo
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.UploadFile
import gq.kirmanak.mealient.datasource.api.child
import gq.kirmanak.mealient.datasource.api.children
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.api.with
import gq.kirmanak.mealient.datasource.models.OrganizerType
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject

/**
 * Edits recipes as JSON to not lose the parts of the recipe which the app doesn't support.
 */
class RecipeEditRepo @Inject constructor(
    private val api: MealieApi,
    private val recipeRepo: RecipeRepo,
    private val serverInfoRepo: ServerInfoRepo,
) {

    suspend fun getRecipe(recipeId: String): JsonObject = api.getObject("/api/recipes/$recipeId")

    suspend fun getFoods(): List<JsonObject> = api.getList("/api/foods", ORDER_BY_NAME)

    suspend fun getUnits(): List<JsonObject> = api.getList("/api/units", ORDER_BY_NAME)

    suspend fun getOrganizers(type: OrganizerType): List<JsonObject> =
        api.getList("/api/organizers/${type.path}", ORDER_BY_NAME)

    /**
     * Sends only the changed fields. Everything the recipe refers to has to exist on the server
     * before that, so new foods, units and organizers are created first.
     */
    suspend fun updateRecipe(recipeId: String, changes: JsonObject) {
        val created = mutableMapOf<Pair<String, String>, JsonObject>()
        var patch = changes

        OrganizerType.entries.forEach { type ->
            if (type.recipeField in patch) {
                val organizers = patch.children(type.recipeField)
                    .map { ensureExists("/api/organizers/${type.path}", it, created) }
                patch = patch.with(type.recipeField, JsonArray(organizers))
            }
        }

        if (FIELD_INGREDIENTS in patch) {
            val ingredients = patch.children(FIELD_INGREDIENTS).map { ingredient ->
                listOf("food" to "/api/foods", "unit" to "/api/units")
                    .fold(ingredient) { result, (field, path) ->
                        val item = result.child(field) ?: return@fold result
                        result.with(field, ensureExists(path, item, created))
                    }
            }
            patch = patch.with(FIELD_INGREDIENTS, JsonArray(ingredients))
        }

        val updated = api.send(HttpMethod.Patch, "/api/recipes/$recipeId", patch) as JsonObject
        // The slug depends on the name, so it might have changed
        recipeRepo.fetchRecipe(updated.string("slug")).getOrThrow()
    }

    private suspend fun ensureExists(
        path: String,
        item: JsonObject,
        created: MutableMap<Pair<String, String>, JsonObject>,
    ): JsonObject {
        if (item.string("id").isNotEmpty()) return item
        val name = item.string("name").trim()
        return created.getOrPut(path to name.lowercase()) {
            api.send(HttpMethod.Post, path, jsonObjectOf("name" to name)) as JsonObject
        }
    }

    /**
     * Splits plain text ingredients into a quantity, a unit, a food and a note.
     */
    suspend fun parseIngredients(texts: List<String>): List<JsonObject> {
        val body = jsonObjectOf(
            "parser" to "nlp",
            "ingredients" to JsonArray(texts.map { JsonPrimitive(it) }),
        )
        val response = api.send(HttpMethod.Post, "/api/parser/ingredients", body, isSlow = true)
        return (response as JsonArray).map { (it as JsonObject).child("ingredient") ?: JsonObject(emptyMap()) }
    }

    suspend fun uploadImage(slug: String, image: UploadFile) {
        api.upload(
            method = HttpMethod.Put,
            path = "/api/recipes/$slug/image",
            fields = listOf("extension" to image.extension),
            files = listOf(image),
        )
        recipeRepo.fetchRecipe(slug).getOrThrow()
    }

    suspend fun setImageFromUrl(slug: String, url: String) {
        api.send(HttpMethod.Post, "/api/recipes/$slug/image", jsonObjectOf("url" to url), isSlow = true)
        recipeRepo.fetchRecipe(slug).getOrThrow()
    }

    suspend fun deleteImage(slug: String) {
        api.send(HttpMethod.Delete, "/api/recipes/$slug/image")
        recipeRepo.fetchRecipe(slug).getOrThrow()
    }

    suspend fun uploadAsset(slug: String, file: UploadFile) {
        api.upload(
            method = HttpMethod.Post,
            path = "/api/recipes/$slug/assets",
            fields = listOf(
                "name" to file.name.substringBeforeLast('.'),
                "icon" to "mdi-file",
                "extension" to file.extension,
            ),
            files = listOf(file),
        )
        recipeRepo.fetchRecipe(slug).getOrThrow()
    }

    suspend fun deleteAsset(recipeId: String, fileName: String) {
        val assets = getRecipe(recipeId).children(FIELD_ASSETS).filterNot { it.string("fileName") == fileName }
        updateRecipe(recipeId, jsonObjectOf(FIELD_ASSETS to JsonArray(assets)))
    }

    suspend fun getAssetUrl(recipeId: String, fileName: String): String {
        val baseUrl = checkNotNull(serverInfoRepo.getUrl()).trimEnd('/')
        return "$baseUrl/api/media/recipes/$recipeId/assets/$fileName"
    }

    companion object {
        private const val FIELD_ASSETS = "assets"
        const val FIELD_INGREDIENTS = "recipeIngredient"
        private val ORDER_BY_NAME = listOf("orderBy" to "name", "orderDirection" to "asc")
    }
}

val UploadFile.extension: String
    get() = name.substringAfterLast('.', missingDelimiterValue = "bin")

val OrganizerType.recipeField: String
    get() = when (this) {
        OrganizerType.CATEGORY -> "recipeCategory"
        OrganizerType.TAG -> "tags"
        OrganizerType.TOOL -> "tools"
    }
