package gq.kirmanak.mealient.datasource.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GetUserRatingsResponse(
    @SerialName("ratings") val ratings: List<GetUserRatingResponse> = emptyList(),
)

@Serializable
data class GetUserRatingResponse(
    @SerialName("recipeId") val recipeId: String,
    @SerialName("rating") val rating: Double? = null,
    @SerialName("isFavorite") val isFavorite: Boolean = false,
)

@Serializable
data class SetRatingRequest(
    @SerialName("rating") val rating: Double,
)
