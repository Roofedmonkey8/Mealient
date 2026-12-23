package gq.kirmanak.mealient.data.recipes

import android.app.Application
import gq.kirmanak.mealient.data.baseurl.ServerInfoRepo
import gq.kirmanak.mealient.database.recipe.entity.RecipeSummaryEntity
import gq.kirmanak.mealient.database.recipe.entity.RecipeWithSummaryAndIngredientsAndInstructions
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import io.ktor.http.HttpMethod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.json.JsonObject
import java.io.File
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

/**
 * Ways to pass a recipe to other people and services.
 */
class RecipeShareRepo @Inject constructor(
    private val application: Application,
    private val api: MealieApi,
    private val recipeRepo: RecipeRepo,
    private val serverInfoRepo: ServerInfoRepo,
) {

    suspend fun getServerUrl(): String = checkNotNull(serverInfoRepo.getUrl()).trimEnd('/')

    suspend fun getLinks(recipeId: String): List<ShareLink> {
        val prefix = getLinkPrefix()
        return api.getList("/api/shared/recipes", listOf("recipe_id" to recipeId)).map { it.toLink(prefix) }
    }

    suspend fun createLink(recipeId: String, duration: Duration = DEFAULT_LINK_DURATION): ShareLink {
        val body = jsonObjectOf(
            "recipeId" to recipeId,
            "expiresAt" to (Clock.System.now() + duration),
        )
        val token = api.send(HttpMethod.Post, "/api/shared/recipes", body) as JsonObject
        return token.toLink(getLinkPrefix())
    }

    suspend fun deleteLink(id: String) {
        api.send(HttpMethod.Delete, "/api/shared/recipes/$id")
    }

    private suspend fun getLinkPrefix(): String {
        val groupSlug = api.getObject("/api/users/self").string("groupSlug")
        return "${getServerUrl()}/g/$groupSlug/shared/r/"
    }

    private fun JsonObject.toLink(prefix: String) = ShareLink(
        id = string("id"),
        url = prefix + string("id"),
        expiresAt = runCatching { Instant.parse(string("expiresAt")) }.getOrNull(),
    )

    suspend fun exportPdf(slug: String): File =
        export("$slug.pdf") { api.download("/api/recipes/$slug/exports/pdf", it) }

    suspend fun exportJson(slug: String): File = export("$slug.json") {
        api.download("/api/recipes/$slug/exports", it, listOf("template_name" to "raw"))
    }

    private suspend fun export(name: String, download: suspend (File) -> Unit): File =
        withContext(Dispatchers.IO) {
            val directory = File(application.cacheDir, EXPORTS_DIRECTORY).apply { mkdirs() }
            File(directory, File(name).name).also { download(it) }
        }

    suspend fun duplicate(slug: String): String {
        val copy = api.send(HttpMethod.Post, "/api/recipes/$slug/duplicate", jsonObjectOf()) as JsonObject
        return recipeRepo.fetchRecipe(copy.string("slug")).getOrThrow()
    }

    suspend fun delete(recipe: RecipeSummaryEntity) = recipeRepo.deleteRecipe(recipe).getOrThrow()

    suspend fun getRecipeActions(): List<JsonObject> = api.getList("/api/households/recipe-actions")

    /**
     * Returns URL to open if the action is a link. Otherwise the server performs the action.
     */
    suspend fun executeAction(
        action: JsonObject,
        recipe: RecipeWithSummaryAndIngredientsAndInstructions,
        scale: Double,
    ): String? {
        val summary = recipe.recipeSummaryEntity
        if (action.string("actionType") != "link") {
            api.send(
                method = HttpMethod.Post,
                path = "/api/households/recipe-actions/${action.string("id")}/trigger/${summary.slug}",
                body = jsonObjectOf("recipe_scale" to scale),
            )
            return null
        }

        val groupSlug = api.getObject("/api/users/self").string("groupSlug")
        val details = recipe.recipeEntity.details
        val servings = details.servings.takeIf { it > 0 } ?: 1.0
        val yieldQuantity = details.yieldQuantity.takeIf { it > 0 } ?: 1.0
        val url = action.string("url")
            .replace("\${url}", "${getServerUrl()}/g/$groupSlug/r/${summary.slug}")
            .replace("\${id}", summary.remoteId)
            .replace("\${slug}", summary.slug)
            .replace("\${servings}", (servings * scale).toPlainText())
            .replace("\${yieldQuantity}", (yieldQuantity * scale).toPlainText())
            .replace("\${yieldText}", recipe.recipeEntity.recipeYield)
        return SHARE_LINK_FIELD.findAll(url).toList().distinctBy { it.value }.fold(url) { result, match ->
            val link = createLink(summary.remoteId, match.groupValues[1].toLong().seconds)
            result.replace(match.value, link.url)
        }
    }

    private fun Double.toPlainText() = toBigDecimal().stripTrailingZeros().toPlainString()

    companion object {
        const val EXPORTS_DIRECTORY = "exports"
        private val DEFAULT_LINK_DURATION = 30.days
        private val SHARE_LINK_FIELD = Regex("\\$\\{share-link-expires-seconds-(\\d{1,10})\\}")
    }
}

data class ShareLink(
    val id: String,
    val url: String,
    val expiresAt: Instant?,
)
