package gq.kirmanak.mealient.data.mealplan

import gq.kirmanak.mealient.datasource.MealieDataSource
import gq.kirmanak.mealient.datasource.models.CreateMealPlanRequest
import gq.kirmanak.mealient.datasource.models.CreateRandomMealPlanRequest
import gq.kirmanak.mealient.datasource.models.GetMealPlanResponse
import gq.kirmanak.mealient.datasource.models.GetRecipeSummaryResponse
import gq.kirmanak.mealient.datasource.models.MealPlanEntryType
import gq.kirmanak.mealient.datasource.models.RecipeQuery
import kotlinx.datetime.LocalDate
import javax.inject.Inject

class MealPlanRepoImpl @Inject constructor(
    private val dataSource: MealieDataSource,
) : MealPlanRepo {

    override suspend fun getEntries(
        startDate: LocalDate,
        endDate: LocalDate,
    ): List<GetMealPlanResponse> = dataSource.getMealPlans(startDate, endDate).items

    override suspend fun addRecipe(date: LocalDate, type: MealPlanEntryType, recipeId: String) {
        dataSource.createMealPlan(CreateMealPlanRequest(date, type, recipeId = recipeId))
    }

    override suspend fun addNote(date: LocalDate, type: MealPlanEntryType, title: String) {
        dataSource.createMealPlan(CreateMealPlanRequest(date, type, title = title))
    }

    override suspend fun addRandomRecipe(date: LocalDate, type: MealPlanEntryType) {
        dataSource.createRandomMealPlan(CreateRandomMealPlanRequest(date, type))
    }

    override suspend fun deleteEntry(id: Int) = dataSource.deleteMealPlan(id)

    override suspend fun searchRecipes(query: String): List<GetRecipeSummaryResponse> =
        dataSource.requestRecipes(
            page = 1,
            perPage = SEARCH_RESULTS_COUNT,
            query = RecipeQuery(search = query),
        )

    companion object {
        private const val SEARCH_RESULTS_COUNT = 10
    }
}
