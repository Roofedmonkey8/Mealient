package gq.kirmanak.mealient.datasource.models

import kotlinx.datetime.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AddRecipeToShoppingListRequest(
    @SerialName("recipeId") val recipeId: String,
    @SerialName("recipeIncrementQuantity") val scale: Double = 1.0,
)

@Serializable
data class DuplicateRecipeRequest(
    @SerialName("name") val name: String? = null,
)

@Serializable
data class UpdateLastMadeRequest(
    @SerialName("timestamp") val timestamp: Instant,
)
