package gq.kirmanak.mealient.datasource.models

import kotlinx.datetime.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GetRecipeCommentResponse(
    @SerialName("id") val id: String,
    @SerialName("recipeId") val recipeId: String,
    @SerialName("text") val text: String,
    @SerialName("createdAt") val createdAt: Instant,
    @SerialName("userId") val userId: String,
    @SerialName("user") val user: GetRecipeCommentUserResponse,
)

@Serializable
data class GetRecipeCommentUserResponse(
    @SerialName("id") val id: String,
    @SerialName("username") val username: String? = null,
    @SerialName("fullName") val fullName: String? = null,
)

@Serializable
data class CreateRecipeCommentRequest(
    @SerialName("recipeId") val recipeId: String,
    @SerialName("text") val text: String,
)
