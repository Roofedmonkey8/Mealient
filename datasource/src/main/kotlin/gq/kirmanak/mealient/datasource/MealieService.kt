package gq.kirmanak.mealient.datasource

import gq.kirmanak.mealient.datasource.models.AddRecipeToShoppingListRequest
import gq.kirmanak.mealient.datasource.models.CreateApiTokenRequest
import gq.kirmanak.mealient.datasource.models.CreateApiTokenResponse
import gq.kirmanak.mealient.datasource.models.CreateMealPlanRequest
import gq.kirmanak.mealient.datasource.models.CreateRandomMealPlanRequest
import gq.kirmanak.mealient.datasource.models.CreateRecipeCommentRequest
import gq.kirmanak.mealient.datasource.models.CreateRecipeRequest
import gq.kirmanak.mealient.datasource.models.CreateShoppingListItemRequest
import gq.kirmanak.mealient.datasource.models.CreateShoppingListRequest
import gq.kirmanak.mealient.datasource.models.DuplicateRecipeRequest
import gq.kirmanak.mealient.datasource.models.GetCookbooksResponse
import gq.kirmanak.mealient.datasource.models.GetFoodsResponse
import gq.kirmanak.mealient.datasource.models.GetMealPlanResponse
import gq.kirmanak.mealient.datasource.models.GetMealPlansResponse
import gq.kirmanak.mealient.datasource.models.GetOrganizersResponse
import gq.kirmanak.mealient.datasource.models.GetRecipeCommentResponse
import gq.kirmanak.mealient.datasource.models.GetRecipeResponse
import gq.kirmanak.mealient.datasource.models.GetRecipesResponse
import gq.kirmanak.mealient.datasource.models.GetShoppingListResponse
import gq.kirmanak.mealient.datasource.models.GetShoppingListsResponse
import gq.kirmanak.mealient.datasource.models.GetTokenResponse
import gq.kirmanak.mealient.datasource.models.GetUnitsResponse
import gq.kirmanak.mealient.datasource.models.GetUserInfoResponse
import gq.kirmanak.mealient.datasource.models.GetUserRatingsResponse
import gq.kirmanak.mealient.datasource.models.OrganizerType
import gq.kirmanak.mealient.datasource.models.ParseRecipeURLRequest
import gq.kirmanak.mealient.datasource.models.RecipeQuery
import gq.kirmanak.mealient.datasource.models.SetRatingRequest
import gq.kirmanak.mealient.datasource.models.UpdateLastMadeRequest
import gq.kirmanak.mealient.datasource.models.UpdateRecipeRequest
import gq.kirmanak.mealient.datasource.models.VersionResponse
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonElement

internal interface MealieService {

    suspend fun getToken(username: String, password: String): GetTokenResponse

    suspend fun createRecipe(addRecipeRequest: CreateRecipeRequest): String

    suspend fun updateRecipe(
        addRecipeRequest: UpdateRecipeRequest,
        slug: String,
    ): GetRecipeResponse

    suspend fun getVersion(baseURL: String): VersionResponse

    suspend fun getRecipeSummary(page: Int, perPage: Int, query: RecipeQuery): GetRecipesResponse

    suspend fun getRecipe(slug: String): GetRecipeResponse

    suspend fun createRecipeFromURL(request: ParseRecipeURLRequest): String

    suspend fun createApiToken(request: CreateApiTokenRequest): CreateApiTokenResponse

    suspend fun getUserSelfInfo(): GetUserInfoResponse

    suspend fun removeFavoriteRecipe(userId: String, recipeSlug: String)

    suspend fun addFavoriteRecipe(userId: String, recipeSlug: String)

    suspend fun deleteRecipe(slug: String)

    suspend fun getShoppingLists(page: Int, perPage: Int): GetShoppingListsResponse

    suspend fun getShoppingList(id: String): GetShoppingListResponse

    suspend fun getShoppingListItem(id: String): JsonElement

    suspend fun updateShoppingListItem(id: String, request: JsonElement)

    suspend fun deleteShoppingListItem(id: String)

    suspend fun getFoods(perPage: Int): GetFoodsResponse

    suspend fun getUnits(perPage: Int): GetUnitsResponse

    suspend fun createShoppingListItem(request: CreateShoppingListItemRequest)

    suspend fun createShoppingList(request: CreateShoppingListRequest)

    suspend fun deleteShoppingList(id: String)

    suspend fun updateShoppingList(id: String, request: JsonElement)
    
    suspend fun getShoppingListJson(id: String) : JsonElement

    suspend fun getSelfRatings(): GetUserRatingsResponse

    suspend fun setRating(userId: String, recipeSlug: String, request: SetRatingRequest)

    suspend fun getRecipeComments(slug: String): List<GetRecipeCommentResponse>

    suspend fun createRecipeComment(request: CreateRecipeCommentRequest): GetRecipeCommentResponse

    suspend fun deleteRecipeComment(id: String)

    suspend fun duplicateRecipe(slug: String, request: DuplicateRecipeRequest): GetRecipeResponse

    suspend fun updateLastMade(slug: String, request: UpdateLastMadeRequest)

    suspend fun getMealPlans(startDate: LocalDate, endDate: LocalDate): GetMealPlansResponse

    suspend fun createMealPlan(request: CreateMealPlanRequest): GetMealPlanResponse

    suspend fun createRandomMealPlan(request: CreateRandomMealPlanRequest): GetMealPlanResponse

    suspend fun deleteMealPlan(id: Int)

    suspend fun getCookbooks(): GetCookbooksResponse

    suspend fun getOrganizers(type: OrganizerType): GetOrganizersResponse

    suspend fun addRecipesToShoppingList(listId: String, request: List<AddRecipeToShoppingListRequest>)
}
