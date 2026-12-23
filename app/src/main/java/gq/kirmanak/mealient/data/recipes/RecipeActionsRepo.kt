package gq.kirmanak.mealient.data.recipes

import gq.kirmanak.mealient.datasource.models.GetRecipeCommentResponse
import gq.kirmanak.mealient.datasource.models.GetShoppingListsSummaryResponse

/**
 * Actions on a recipe which require a connection to the server.
 */
interface RecipeActionsRepo {

    suspend fun getCurrentUserId(): String

    /**
     * Rating given by the current user or null if there is none.
     */
    suspend fun getUserRating(recipeId: String): Double?

    suspend fun setUserRating(slug: String, rating: Int)

    suspend fun getComments(slug: String): List<GetRecipeCommentResponse>

    suspend fun addComment(recipeId: String, text: String)

    suspend fun deleteComment(id: String)

    suspend fun markAsMade(slug: String)

    suspend fun getShoppingLists(): List<GetShoppingListsSummaryResponse>

    suspend fun addToShoppingList(listId: String, recipeId: String)
}
