package gq.kirmanak.mealient.ui.recipes.list

import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.browse.BrowseCategory
import gq.kirmanak.mealient.data.browse.BrowseItem
import gq.kirmanak.mealient.data.browse.BrowseRepo
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.models.RecipeQuery
import gq.kirmanak.mealient.datasource.models.RecipeSort
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.strings
import gq.kirmanak.mealient.ui.common.text
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

/**
 * Filters and sorting of the recipes list.
 */
internal class RecipeFilters @Inject constructor(
    private val browseRepo: BrowseRepo,
    private val api: MealieApi,
) {

    suspend fun loadOptions(): Options = coroutineScope {
        val cookbooks = async { browseRepo.getItems(BrowseCategory.COOKBOOKS) }
        val categories = async { browseRepo.getItems(BrowseCategory.CATEGORIES) }
        val tags = async { browseRepo.getItems(BrowseCategory.TAGS) }
        val tools = async { browseRepo.getItems(BrowseCategory.TOOLS) }
        val foods = async { getItems("/api/foods") }
        val households = async { getItems("/api/groups/households") }
        Options(
            cookbooks = cookbooks.await(),
            categories = categories.await(),
            tags = tags.await(),
            tools = tools.await(),
            foods = foods.await(),
            households = households.await(),
        )
    }

    private suspend fun getItems(path: String): List<BrowseItem> =
        api.getList(path).map { BrowseItem(id = it.string("id"), name = it.string("name")) }

    class Options(
        private val cookbooks: List<BrowseItem>,
        private val categories: List<BrowseItem>,
        private val tags: List<BrowseItem>,
        private val tools: List<BrowseItem>,
        private val foods: List<BrowseItem>,
        private val households: List<BrowseItem>,
    ) {

        val fields: List<FormField> = listOfNotNull(
            FormField.Choice(
                key = SORT,
                label = text(R.string.recipes_sort_title),
                options = listOf(
                    RecipeSort.DEFAULT to R.string.recipes_sort_default,
                    RecipeSort.NAME to R.string.recipes_sort_name,
                    RecipeSort.NEWEST to R.string.recipes_sort_newest,
                    RecipeSort.UPDATED to R.string.recipes_sort_updated,
                    RecipeSort.LAST_MADE to R.string.recipes_sort_last_made,
                    RecipeSort.RATING to R.string.recipes_sort_rating,
                ).map { (sort, name) -> FormField.Option(sort.name, text(name)) },
            ),
            tagsField(CATEGORIES, R.string.recipe_categories, categories),
            tagsField(TAGS, R.string.recipe_tags, tags),
            tagsField(TOOLS, R.string.recipe_tools, tools),
            tagsField(FOODS, R.string.recipes_filter_foods, foods),
            FormField.Switch(REQUIRE_ALL, text(R.string.recipes_filter_require_all)),
            FormField.Choice(
                key = COOKBOOK,
                label = text(R.string.browse_cookbooks),
                options = listOf(FormField.Option("", text(R.string.recipes_filter_any))) +
                        cookbooks.map { FormField.Option(it.id, text(it.name)) },
            ).takeIf { cookbooks.isNotEmpty() },
            tagsField(HOUSEHOLDS, R.string.recipes_filter_households, households).takeIf { households.size > 1 },
        )

        private fun tagsField(key: String, label: Int, items: List<BrowseItem>) =
            FormField.Tags(key, text(label), items.map { it.name }, canCreate = false)

        fun toQuery(values: JsonObject): RecipeQuery {
            fun ids(key: String, items: List<BrowseItem>): List<String> {
                val names = values.strings(key).toSet()
                return items.filter { it.name in names }.map { it.id }
            }
            return RecipeQuery(
                cookbook = values.string(COOKBOOK).ifEmpty { null },
                categories = ids(CATEGORIES, categories),
                tags = ids(TAGS, tags),
                tools = ids(TOOLS, tools),
                foods = ids(FOODS, foods),
                households = ids(HOUSEHOLDS, households),
                requireAll = values.boolean(REQUIRE_ALL),
                sort = RecipeSort.valueOf(values.string(SORT)),
            )
        }
    }

    companion object {
        const val SORT = "sort"
        const val COOKBOOK = "cookbook"
        const val CATEGORIES = "categories"
        const val TAGS = "tags"
        const val TOOLS = "tools"
        const val FOODS = "foods"
        const val HOUSEHOLDS = "households"
        const val REQUIRE_ALL = "requireAll"

        val EMPTY: JsonObject = jsonObjectOf(
            SORT to RecipeSort.DEFAULT.name,
            COOKBOOK to "",
            REQUIRE_ALL to false,
            CATEGORIES to JsonArray(emptyList()),
            TAGS to JsonArray(emptyList()),
            TOOLS to JsonArray(emptyList()),
            FOODS to JsonArray(emptyList()),
            HOUSEHOLDS to JsonArray(emptyList()),
        )
    }
}
