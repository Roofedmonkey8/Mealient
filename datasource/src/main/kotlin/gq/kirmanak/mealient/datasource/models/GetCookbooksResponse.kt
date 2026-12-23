package gq.kirmanak.mealient.datasource.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GetCookbooksResponse(
    @SerialName("items") val items: List<GetCookbookResponse> = emptyList(),
)

@Serializable
data class GetCookbookResponse(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("slug") val slug: String,
    @SerialName("description") val description: String = "",
    @SerialName("position") val position: Int = 0,
)
