package gq.kirmanak.mealient.data.mealplan

import gq.kirmanak.mealient.datasource.models.GetMealPlanResponse
import gq.kirmanak.mealient.datasource.models.GetRecipeSummaryResponse
import gq.kirmanak.mealient.datasource.models.MealPlanEntryType
import kotlinx.datetime.LocalDate

interface MealPlanRepo {

    suspend fun getEntries(startDate: LocalDate, endDate: LocalDate): List<GetMealPlanResponse>

    suspend fun addRecipe(date: LocalDate, type: MealPlanEntryType, recipeId: String)

    suspend fun addNote(date: LocalDate, type: MealPlanEntryType, title: String)

    suspend fun addRandomRecipe(date: LocalDate, type: MealPlanEntryType)

    suspend fun deleteEntry(id: Int)

    suspend fun searchRecipes(query: String): List<GetRecipeSummaryResponse>
}
