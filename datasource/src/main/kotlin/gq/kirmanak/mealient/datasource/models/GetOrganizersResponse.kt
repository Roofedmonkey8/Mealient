package gq.kirmanak.mealient.datasource.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Categories, tags and tools share the same shape.
 */
@Serializable
data class GetOrganizersResponse(
    @SerialName("items") val items: List<GetOrganizerResponse> = emptyList(),
)

@Serializable
data class GetOrganizerResponse(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("slug") val slug: String,
)

enum class OrganizerType(internal val path: String) {
    CATEGORY("categories"),
    TAG("tags"),
    TOOL("tools"),
}
