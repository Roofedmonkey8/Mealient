package gq.kirmanak.mealient.datasource.impl

import gq.kirmanak.mealient.datasource.MealieDataSource
import gq.kirmanak.mealient.datasource.MealieService
import gq.kirmanak.mealient.datasource.NetworkError
import gq.kirmanak.mealient.datasource.NetworkRequestWrapper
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
import gq.kirmanak.mealient.datasource.models.ErrorDetail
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
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.net.SocketException
import java.net.SocketTimeoutException
import javax.inject.Inject

internal class MealieDataSourceImpl @Inject constructor(
    private val networkRequestWrapper: NetworkRequestWrapper,
    private val service: MealieService,
) : MealieDataSource {

    override suspend fun createRecipe(
        recipe: CreateRecipeRequest,
    ): String = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.createRecipe(recipe) },
        logMethod = { "createRecipe" },
        logParameters = { "recipe = $recipe" }
    ).trim('"')

    override suspend fun updateRecipe(
        slug: String,
        recipe: UpdateRecipeRequest,
    ): GetRecipeResponse = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.updateRecipe(recipe, slug) },
        logMethod = { "updateRecipe" },
        logParameters = { "slug = $slug, recipe = $recipe" }
    )

    override suspend fun authenticate(
        username: String,
        password: String,
    ): String = networkRequestWrapper.makeCall(
        block = { service.getToken(username, password) },
        logMethod = { "authenticate" },
        logParameters = { "username = $username, password = $password" }
    ).map { it.accessToken }.getOrElse {
        val errorDetail = (it as? ResponseException)?.response?.body<ErrorDetail>() ?: throw it
        throw if (errorDetail.detail == "Unauthorized") NetworkError.Unauthorized(it) else it
    }

    override suspend fun getVersionInfo(baseURL: String): VersionResponse =
        networkRequestWrapper.makeCall(
            block = { service.getVersion(baseURL) },
            logMethod = { "getVersionInfo" },
            logParameters = { "baseURL = $baseURL" }
        ).getOrElse {
            throw when (it) {
                is ResponseException, is NoTransformationFoundException -> NetworkError.NotMealie(it)
                is SocketTimeoutException, is SocketException -> NetworkError.NoServerConnection(it)
                else -> NetworkError.MalformedUrl(it)
            }
        }

    override suspend fun requestRecipes(
        page: Int,
        perPage: Int,
        query: RecipeQuery,
    ): List<GetRecipeSummaryResponse> = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.getRecipeSummary(page, perPage, query) },
        logMethod = { "requestRecipes" },
        logParameters = { "page = $page, perPage = $perPage, query = $query" }
    ).items

    override suspend fun requestRecipeInfo(
        slug: String,
    ): GetRecipeResponse = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.getRecipe(slug) },
        logMethod = { "requestRecipeInfo" },
        logParameters = { "slug = $slug" }
    )

    override suspend fun parseRecipeFromURL(
        request: ParseRecipeURLRequest,
    ): String = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.createRecipeFromURL(request) },
        logMethod = { "parseRecipeFromURL" },
        logParameters = { "request = $request" }
    )

    override suspend fun createApiToken(
        request: CreateApiTokenRequest,
    ): CreateApiTokenResponse = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.createApiToken(request) },
        logMethod = { "createApiToken" },
        logParameters = { "request = $request" }
    )

    override suspend fun requestUserInfo(): GetUserInfoResponse {
        return networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.getUserSelfInfo() },
            logMethod = { "requestUserInfo" },
        )
    }

    override suspend fun removeFavoriteRecipe(
        userId: String,
        recipeSlug: String,
    ): Unit = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.removeFavoriteRecipe(userId, recipeSlug) },
        logMethod = { "removeFavoriteRecipe" },
        logParameters = { "userId = $userId, recipeSlug = $recipeSlug" }
    )

    override suspend fun addFavoriteRecipe(
        userId: String,
        recipeSlug: String,
    ): Unit = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.addFavoriteRecipe(userId, recipeSlug) },
        logMethod = { "addFavoriteRecipe" },
        logParameters = { "userId = $userId, recipeSlug = $recipeSlug" }
    )

    override suspend fun deleteRecipe(
        slug: String,
    ): Unit = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.deleteRecipe(slug) },
        logMethod = { "deleteRecipe" },
        logParameters = { "slug = $slug" }
    )

    override suspend fun getShoppingLists(
        page: Int,
        perPage: Int,
    ): GetShoppingListsResponse = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.getShoppingLists(page, perPage) },
        logMethod = { "getShoppingLists" },
        logParameters = { "page = $page, perPage = $perPage" }
    )

    override suspend fun getShoppingList(
        id: String,
    ): GetShoppingListResponse = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.getShoppingList(id) },
        logMethod = { "getShoppingList" },
        logParameters = { "id = $id" }
    )

    private suspend fun getShoppingListItem(
        id: String,
    ): JsonElement = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.getShoppingListItem(id) },
        logMethod = { "getShoppingListItem" },
        logParameters = { "id = $id" }
    )

    private suspend fun updateShoppingListItem(
        id: String,
        request: JsonElement,
    ) = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.updateShoppingListItem(id, request) },
        logMethod = { "updateShoppingListItem" },
        logParameters = { "id = $id, request = $request" }
    )

    override suspend fun deleteShoppingListItem(
        id: String,
    ) = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.deleteShoppingListItem(id) },
        logMethod = { "deleteShoppingListItem" },
        logParameters = { "id = $id" }
    )

    override suspend fun updateShoppingListItem(
        item: GetShoppingListItemResponse,
    ) {
        // Has to be done in two steps because we can't specify only the changed fields
        val remoteItem = getShoppingListItem(item.id)
        val updatedItem = remoteItem.jsonObject.toMutableMap().apply {
            put("checked", JsonPrimitive(item.checked))
            put("isFood", JsonPrimitive(item.isFood))
            put("note", JsonPrimitive(item.note))
            put("quantity", JsonPrimitive(item.quantity))
            put("foodId", JsonPrimitive(item.food?.id))
            put("unitId", JsonPrimitive(item.unit?.id))
            remove("unit")
            remove("food")
        }
        updateShoppingListItem(item.id, JsonObject(updatedItem))
    }

    override suspend fun getFoods(): GetFoodsResponse {
        return networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.getFoods(perPage = -1) },
            logMethod = { "getFoods" },
        )
    }

    override suspend fun getUnits(): GetUnitsResponse {
        return networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.getUnits(perPage = -1) },
            logMethod = { "getUnits" },
        )
    }

    override suspend fun addShoppingListItem(
        request: CreateShoppingListItemRequest,
    ) = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.createShoppingListItem(request) },
        logMethod = { "addShoppingListItem" },
        logParameters = { "request = $request" }
    )

    override suspend fun addShoppingList(
        request: CreateShoppingListRequest,
    ) = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.createShoppingList(request) },
        logMethod = { "createShoppingList" },
        logParameters = { "request = $request" }
    )

    private suspend fun updateShoppingList(
        id: String,
        request: JsonElement,
    ) = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.updateShoppingList(id, request) },
        logMethod = { "updateShoppingList" },
        logParameters = { "id = $id, request = $request" }
    )

    private suspend fun getShoppingListJson(
        id: String,
    ) = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.getShoppingListJson(id) },
        logMethod = { "getShoppingListJson" },
        logParameters = { "id = $id" }
    )

    override suspend fun deleteShoppingList(
        id: String,
    ) = networkRequestWrapper.makeCallAndHandleUnauthorized(
        block = { service.deleteShoppingList(id) },
        logMethod = { "deleteShoppingList" },
        logParameters = { "id = $id" }
    )

    override suspend fun updateShoppingListName(
        id: String,
        name: String
    ) {
        // Has to be done in two steps because we can't specify only the changed fields
        val remoteItem = getShoppingListJson(id)
        val updatedItem = remoteItem.jsonObject.toMutableMap().apply {
            put("name", JsonPrimitive(name))
        }.let(::JsonObject)
        updateShoppingList(id, updatedItem)
    }

    override suspend fun getSelfRatings(): GetUserRatingsResponse =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.getSelfRatings() },
            logMethod = { "getSelfRatings" },
        )

    override suspend fun setRating(userId: String, recipeSlug: String, request: SetRatingRequest): Unit =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.setRating(userId, recipeSlug, request) },
            logMethod = { "setRating" },
            logParameters = { "userId = $userId, recipeSlug = $recipeSlug, request = $request" },
        )

    override suspend fun getRecipeComments(slug: String): List<GetRecipeCommentResponse> =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.getRecipeComments(slug) },
            logMethod = { "getRecipeComments" },
            logParameters = { "slug = $slug" },
        )

    override suspend fun createRecipeComment(request: CreateRecipeCommentRequest): GetRecipeCommentResponse =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.createRecipeComment(request) },
            logMethod = { "createRecipeComment" },
            logParameters = { "request = $request" },
        )

    override suspend fun deleteRecipeComment(id: String): Unit =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.deleteRecipeComment(id) },
            logMethod = { "deleteRecipeComment" },
            logParameters = { "id = $id" },
        )

    override suspend fun duplicateRecipe(slug: String, request: DuplicateRecipeRequest): GetRecipeResponse =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.duplicateRecipe(slug, request) },
            logMethod = { "duplicateRecipe" },
            logParameters = { "slug = $slug, request = $request" },
        )

    override suspend fun updateLastMade(slug: String, request: UpdateLastMadeRequest): Unit =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.updateLastMade(slug, request) },
            logMethod = { "updateLastMade" },
            logParameters = { "slug = $slug, request = $request" },
        )

    override suspend fun getMealPlans(startDate: LocalDate, endDate: LocalDate): GetMealPlansResponse =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.getMealPlans(startDate, endDate) },
            logMethod = { "getMealPlans" },
            logParameters = { "startDate = $startDate, endDate = $endDate" },
        )

    override suspend fun createMealPlan(request: CreateMealPlanRequest): GetMealPlanResponse =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.createMealPlan(request) },
            logMethod = { "createMealPlan" },
            logParameters = { "request = $request" },
        )

    override suspend fun createRandomMealPlan(request: CreateRandomMealPlanRequest): GetMealPlanResponse =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.createRandomMealPlan(request) },
            logMethod = { "createRandomMealPlan" },
            logParameters = { "request = $request" },
        )

    override suspend fun deleteMealPlan(id: Int): Unit =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.deleteMealPlan(id) },
            logMethod = { "deleteMealPlan" },
            logParameters = { "id = $id" },
        )

    override suspend fun getCookbooks(): GetCookbooksResponse =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.getCookbooks() },
            logMethod = { "getCookbooks" },
        )

    override suspend fun getOrganizers(type: OrganizerType): GetOrganizersResponse =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.getOrganizers(type) },
            logMethod = { "getOrganizers" },
            logParameters = { "type = $type" },
        )

    override suspend fun addRecipesToShoppingList(listId: String, request: List<AddRecipeToShoppingListRequest>): Unit =
        networkRequestWrapper.makeCallAndHandleUnauthorized(
            block = { service.addRecipesToShoppingList(listId, request) },
            logMethod = { "addRecipesToShoppingList" },
            logParameters = { "listId = $listId, request = $request" },
        )
}
