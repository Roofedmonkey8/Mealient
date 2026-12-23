package gq.kirmanak.mealient.data.recipes.search

import gq.kirmanak.mealient.data.recipes.impl.RecipeImageUrlProvider
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.child
import gq.kirmanak.mealient.datasource.api.children
import gq.kirmanak.mealient.datasource.api.string
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

/**
 * Finds recipes which can be made from what the user has.
 */
class SuggestionsRepo @Inject constructor(
    private val api: MealieApi,
    private val imageUrlProvider: RecipeImageUrlProvider,
) {

    suspend fun getSuggestions(
        foodIds: List<String>,
        toolIds: List<String>,
        maxMissing: Int,
        includeOnHand: Boolean,
    ): List<RecipeSuggestion> {
        val parameters = foodIds.map { "foods" to it } + toolIds.map { "tools" to it } + listOf(
            "limit" to LIMIT.toString(),
            "maxMissingFoods" to maxMissing.toString(),
            "maxMissingTools" to maxMissing.toString(),
            "includeFoodsOnHand" to includeOnHand.toString(),
            "includeToolsOnHand" to includeOnHand.toString(),
        )
        return api.getObject("/api/recipes/suggestions", parameters).children("items").map { it.toSuggestion() }
    }

    private suspend fun JsonObject.toSuggestion(): RecipeSuggestion {
        val recipe = child("recipe") ?: JsonObject(emptyMap())
        return RecipeSuggestion(
            slug = recipe.string("slug"),
            name = recipe.string("name"),
            imageUrl = imageUrlProvider.generateImageUrl(recipe.string("id"), recipe.string("image")),
            missing = (children("missingFoods") + children("missingTools")).map { it.string("name") },
            substitutes = children("substitutedFoods").map {
                it.string("food.name") to it.string("substituteFood.name")
            },
        )
    }

    companion object {
        private const val LIMIT = 50
    }
}

data class RecipeSuggestion(
    val slug: String,
    val name: String,
    val imageUrl: String?,
    val missing: List<String>,
    /** Pairs of the food from the recipe and the food the user has instead of it */
    val substitutes: List<Pair<String, String>>,
)
