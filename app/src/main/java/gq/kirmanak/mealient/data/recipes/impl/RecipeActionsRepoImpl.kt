package gq.kirmanak.mealient.data.recipes.impl

import gq.kirmanak.mealient.data.recipes.RecipeActionsRepo
import gq.kirmanak.mealient.datasource.MealieDataSource
import gq.kirmanak.mealient.datasource.models.AddRecipeToShoppingListRequest
import gq.kirmanak.mealient.datasource.models.CreateRecipeCommentRequest
import gq.kirmanak.mealient.datasource.models.GetRecipeCommentResponse
import gq.kirmanak.mealient.datasource.models.GetShoppingListsSummaryResponse
import gq.kirmanak.mealient.datasource.models.SetRatingRequest
import gq.kirmanak.mealient.datasource.models.UpdateLastMadeRequest
import kotlinx.datetime.Clock
import javax.inject.Inject

class RecipeActionsRepoImpl @Inject constructor(
    private val dataSource: MealieDataSource,
) : RecipeActionsRepo {

    override suspend fun getCurrentUserId(): String = dataSource.requestUserInfo().id

    override suspend fun getUserRating(recipeId: String): Double? =
        dataSource.getSelfRatings().ratings.firstOrNull { it.recipeId == recipeId }?.rating

    override suspend fun setUserRating(slug: String, rating: Int) {
        dataSource.setRating(getCurrentUserId(), slug, SetRatingRequest(rating.toDouble()))
    }

    override suspend fun getComments(slug: String): List<GetRecipeCommentResponse> =
        dataSource.getRecipeComments(slug)

    override suspend fun addComment(recipeId: String, text: String) {
        dataSource.createRecipeComment(CreateRecipeCommentRequest(recipeId, text))
    }

    override suspend fun deleteComment(id: String) = dataSource.deleteRecipeComment(id)

    override suspend fun markAsMade(slug: String) =
        dataSource.updateLastMade(slug, UpdateLastMadeRequest(Clock.System.now()))

    override suspend fun getShoppingLists(): List<GetShoppingListsSummaryResponse> =
        dataSource.getShoppingLists(page = 1, perPage = -1).items

    override suspend fun addToShoppingList(listId: String, recipeId: String) =
        dataSource.addRecipesToShoppingList(
            listId = listId,
            request = listOf(AddRecipeToShoppingListRequest(recipeId)),
        )
}
