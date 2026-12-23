package gq.kirmanak.mealient.datasource.models

import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class MealPlanEntryType {
    @SerialName("breakfast")
    BREAKFAST,

    @SerialName("lunch")
    LUNCH,

    @SerialName("dinner")
    DINNER,

    @SerialName("side")
    SIDE,

    @SerialName("snack")
    SNACK,

    @SerialName("drink")
    DRINK,

    @SerialName("dessert")
    DESSERT,
}

@Serializable
data class GetMealPlansResponse(
    @SerialName("items") val items: List<GetMealPlanResponse> = emptyList(),
)

@Serializable
data class GetMealPlanResponse(
    @SerialName("id") val id: Int,
    @SerialName("date") val date: LocalDate,
    @SerialName("endDate") val endDate: LocalDate? = null,
    @SerialName("entryType") val entryType: MealPlanEntryType = MealPlanEntryType.DINNER,
    @SerialName("title") val title: String = "",
    @SerialName("text") val text: String = "",
    @SerialName("recipeId") val recipeId: String? = null,
    @SerialName("recipe") val recipe: GetRecipeSummaryResponse? = null,
)

/**
 * The server requires either [recipeId] or a non-empty [title].
 */
@Serializable
data class CreateMealPlanRequest(
    @SerialName("date") val date: LocalDate,
    @SerialName("entryType") val entryType: MealPlanEntryType,
    @SerialName("title") val title: String = "",
    @SerialName("text") val text: String = "",
    @SerialName("recipeId") val recipeId: String? = null,
)

@Serializable
data class CreateRandomMealPlanRequest(
    @SerialName("date") val date: LocalDate,
    @SerialName("entryType") val entryType: MealPlanEntryType,
)
