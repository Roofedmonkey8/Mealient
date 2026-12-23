package gq.kirmanak.mealient.data.browse

import gq.kirmanak.mealient.datasource.models.GetRecipeSummaryResponse

enum class BrowseCategory {
    COOKBOOKS,
    CATEGORIES,
    TAGS,
    TOOLS,
}

data class BrowseItem(
    val id: String,
    val name: String,
    val description: String = "",
)

interface BrowseRepo {

    suspend fun getItems(category: BrowseCategory): List<BrowseItem>

    suspend fun getRecipes(category: BrowseCategory, itemId: String): List<GetRecipeSummaryResponse>
}
