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
import gq.kirmanak.mealient.datasource.models.GetRecipeSummaryResponse
import gq.kirmanak.mealient.datasource.models.GetShoppingListItemResponse
import gq.kirmanak.mealient.datasource.models.GetShoppingListResponse
import gq.kirmanak.mealient.datasource.models.GetShoppingListsResponse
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

interface MealieDataSource {

    suspend fun createRecipe(
        recipe: CreateRecipeRequest,
    ): String

    suspend fun updateRecipe(
        slug: String,
        recipe: UpdateRecipeRequest,
    ): GetRecipeResponse

    /**
     * Tries to acquire authentication token using the provided credentials
     */
    suspend fun authenticate(
        username: String,
        password: String,
    ): String

    suspend fun getVersionInfo(baseURL: String): VersionResponse

    suspend fun requestRecipes(
        page: Int,
        perPage: Int,
        query: RecipeQuery = RecipeQuery(),
    ): List<GetRecipeSummaryResponse>

    suspend fun requestRecipeInfo(
        slug: String,
    ): GetRecipeResponse

    suspend fun parseRecipeFromURL(
        request: ParseRecipeURLRequest,
    ): String

    suspend fun createApiToken(
        request: CreateApiTokenRequest,
    ): CreateApiTokenResponse

    suspend fun requestUserInfo(): GetUserInfoResponse

    suspend fun removeFavoriteRecipe(userId: String, recipeSlug: String)

    suspend fun addFavoriteRecipe(userId: String, recipeSlug: String)

    suspend fun deleteRecipe(slug: String)

    suspend fun getShoppingLists(page: Int, perPage: Int): GetShoppingListsResponse

    suspend fun getShoppingList(id: String): GetShoppingListResponse

    suspend fun deleteShoppingListItem(id: String)

    suspend fun updateShoppingListItem(item: GetShoppingListItemResponse)

    suspend fun getFoods(): GetFoodsResponse

    suspend fun getUnits(): GetUnitsResponse

    suspend fun addShoppingListItem(request: CreateShoppingListItemRequest)

    suspend fun addShoppingList(request: CreateShoppingListRequest)

    suspend fun deleteShoppingList(id: String)

    suspend fun updateShoppingListName(id: String, name: String)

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
