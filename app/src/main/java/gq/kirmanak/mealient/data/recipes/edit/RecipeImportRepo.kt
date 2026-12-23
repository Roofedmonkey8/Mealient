package gq.kirmanak.mealient.data.recipes.edit

import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.UploadFile
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject

/**
 * Every single recipe import returns the id of the new recipe, which is already available offline.
 */
class RecipeImportRepo @Inject constructor(
    private val api: MealieApi,
    private val recipeRepo: RecipeRepo,
) {

    suspend fun isAiEnabled(): Boolean =
        api.getObject("/api/groups/self").boolean("aiProviderSettings.aiEnabled")

    suspend fun importUrl(url: String, includeTags: Boolean): String = fetchCreated(
        api.send(
            method = HttpMethod.Post,
            path = "/api/recipes/create/url",
            body = jsonObjectOf(
                "url" to url,
                "includeTags" to includeTags,
                "includeCategories" to includeTags,
            ),
            isSlow = true,
        )
    )

    /**
     * The server imports the recipes in background after it responds.
     */
    suspend fun importUrls(urls: List<String>) {
        val imports = JsonArray(urls.map { jsonObjectOf("url" to it) })
        api.send(HttpMethod.Post, "/api/recipes/create/url/bulk", jsonObjectOf("imports" to imports))
    }

    suspend fun importHtmlOrJson(data: String, includeTags: Boolean): String = fetchCreated(
        api.send(
            method = HttpMethod.Post,
            path = "/api/recipes/create/html-or-json",
            body = jsonObjectOf(
                "data" to data.trim(),
                "includeTags" to includeTags,
                "includeCategories" to includeTags,
            ),
            isSlow = true,
        )
    )

    suspend fun importZip(archive: UploadFile): String = fetchCreated(
        api.upload(HttpMethod.Post, "/api/recipes/create/zip", emptyList(), listOf(archive))
    )

    suspend fun importWithAi(text: String, language: String, files: List<UploadFile>): String {
        val fields = listOf("content" to text, "translateLanguage" to language)
            .map { (key, value) -> key to value.trim() }
            .filter { (_, value) -> value.isNotEmpty() }
        return fetchCreated(api.upload(HttpMethod.Post, "/api/recipes/create/ai", fields, files))
    }

    private suspend fun fetchCreated(response: JsonElement): String =
        recipeRepo.fetchRecipe(response.jsonPrimitive.content).getOrThrow()
}
