package gq.kirmanak.mealient.data.browse

import gq.kirmanak.mealient.datasource.MealieDataSource
import gq.kirmanak.mealient.datasource.models.GetRecipeSummaryResponse
import gq.kirmanak.mealient.datasource.models.OrganizerType
import gq.kirmanak.mealient.datasource.models.RecipeQuery
import javax.inject.Inject

class BrowseRepoImpl @Inject constructor(
    private val dataSource: MealieDataSource,
) : BrowseRepo {

    override suspend fun getItems(category: BrowseCategory): List<BrowseItem> = when (category) {
        BrowseCategory.COOKBOOKS -> dataSource.getCookbooks().items.map {
            BrowseItem(id = it.id, name = it.name, description = it.description)
        }

        BrowseCategory.CATEGORIES -> getOrganizers(OrganizerType.CATEGORY)
        BrowseCategory.TAGS -> getOrganizers(OrganizerType.TAG)
        BrowseCategory.TOOLS -> getOrganizers(OrganizerType.TOOL)
    }

    private suspend fun getOrganizers(type: OrganizerType): List<BrowseItem> =
        dataSource.getOrganizers(type).items.map { BrowseItem(id = it.id, name = it.name) }

    override suspend fun getRecipes(
        category: BrowseCategory,
        itemId: String,
    ): List<GetRecipeSummaryResponse> {
        val query = when (category) {
            BrowseCategory.COOKBOOKS -> RecipeQuery(cookbook = itemId)
            BrowseCategory.CATEGORIES -> RecipeQuery(categories = listOf(itemId))
            BrowseCategory.TAGS -> RecipeQuery(tags = listOf(itemId))
            BrowseCategory.TOOLS -> RecipeQuery(tools = listOf(itemId))
        }
        return dataSource.requestRecipes(page = 1, perPage = -1, query = query)
    }
}
