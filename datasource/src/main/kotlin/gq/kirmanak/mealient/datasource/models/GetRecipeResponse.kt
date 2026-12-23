package gq.kirmanak.mealient.datasource.models

import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GetRecipeResponse(
    @SerialName("id") val remoteId: String,
    @SerialName("name") val name: String,
    @SerialName("recipeYield") val recipeYield: String = "",
    @SerialName("recipeIngredient") val ingredients: List<GetRecipeIngredientResponse> = emptyList(),
    @SerialName("recipeInstructions") val instructions: List<GetRecipeInstructionResponse> = emptyList(),
    @SerialName("slug") val slug: String = "",
    @SerialName("description") val description: String = "",
    @SerialName("dateAdded") val dateAdded: LocalDate? = null,
    @SerialName("image") val imageVersion: String? = null,
    @SerialName("recipeServings") val recipeServings: Double = 0.0,
    @SerialName("recipeYieldQuantity") val recipeYieldQuantity: Double = 0.0,
    @SerialName("totalTime") val totalTime: String? = null,
    @SerialName("totalTimeSeconds") val totalTimeSeconds: Int? = null,
    @SerialName("prepTime") val prepTime: String? = null,
    @SerialName("prepTimeSeconds") val prepTimeSeconds: Int? = null,
    @SerialName("performTime") val performTime: String? = null,
    @SerialName("performTimeSeconds") val performTimeSeconds: Int? = null,
    @SerialName("orgURL") val originalUrl: String? = null,
    @SerialName("recipeCategory") val categories: List<GetOrganizerResponse> = emptyList(),
    @SerialName("tags") val tags: List<GetOrganizerResponse> = emptyList(),
    @SerialName("tools") val tools: List<GetOrganizerResponse> = emptyList(),
    @SerialName("notes") val notes: List<GetRecipeNoteResponse> = emptyList(),
    @SerialName("nutrition") val nutrition: GetRecipeNutritionResponse? = null,
    @SerialName("settings") val settings: GetRecipeSettingsResponse? = null,
    @SerialName("assets") val assets: List<GetRecipeAssetResponse> = emptyList(),
)

@Serializable
data class GetRecipeAssetResponse(
    @SerialName("name") val name: String,
    @SerialName("fileName") val fileName: String? = null,
)

@Serializable
data class GetRecipeSettingsResponse(
    @SerialName("showNutrition") val showNutrition: Boolean = false,
    @SerialName("disableComments") val disableComments: Boolean = true,
)

@Serializable
data class GetRecipeNoteResponse(
    @SerialName("title") val title: String = "",
    @SerialName("text") val text: String = "",
)

@Serializable
data class GetRecipeNutritionResponse(
    @SerialName("calories") val calories: String? = null,
    @SerialName("carbohydrateContent") val carbohydrates: String? = null,
    @SerialName("cholesterolContent") val cholesterol: String? = null,
    @SerialName("fatContent") val fat: String? = null,
    @SerialName("fiberContent") val fiber: String? = null,
    @SerialName("proteinContent") val protein: String? = null,
    @SerialName("saturatedFatContent") val saturatedFat: String? = null,
    @SerialName("sodiumContent") val sodium: String? = null,
    @SerialName("sugarContent") val sugar: String? = null,
    @SerialName("transFatContent") val transFat: String? = null,
    @SerialName("unsaturatedFatContent") val unsaturatedFat: String? = null,
)

@Serializable
data class GetRecipeIngredientResponse(
    @SerialName("note") val note: String = "",
    @SerialName("unit") val unit: GetUnitResponse?,
    @SerialName("food") val food: GetFoodResponse?,
    @SerialName("quantity") val quantity: Double?,
    @SerialName("display") val display: String,
    @SerialName("referenceId") val referenceId: String,
    @SerialName("title") val title: String?,
    //@SerialName("isFood") val isFood: Boolean,
    //@SerialName("disableAmount") val disableAmount: Boolean,
)

@Serializable
data class GetRecipeInstructionResponse(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String = "",
    @SerialName("text") val text: String,
    @SerialName("ingredientReferences") val ingredientReferences: List<GetRecipeInstructionIngredientReference> = emptyList(),
)

@Serializable
data class GetRecipeInstructionIngredientReference(
    @SerialName("referenceId") val referenceId: String? = null,
)