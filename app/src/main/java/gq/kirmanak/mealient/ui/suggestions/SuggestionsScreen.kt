package gq.kirmanak.mealient.ui.suggestions

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.ramcosta.composedestinations.annotation.Destination
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.data.recipes.edit.RecipeEditRepo
import gq.kirmanak.mealient.data.recipes.search.RecipeSuggestion
import gq.kirmanak.mealient.data.recipes.search.SuggestionsRepo
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.models.OrganizerType
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.common.ActionEffect
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.FormField.Text.Kind
import gq.kirmanak.mealient.ui.common.Row
import gq.kirmanak.mealient.ui.common.RowsScreen
import gq.kirmanak.mealient.ui.common.RowsViewModel
import gq.kirmanak.mealient.ui.common.UiText
import gq.kirmanak.mealient.ui.common.strings
import gq.kirmanak.mealient.ui.common.text
import gq.kirmanak.mealient.ui.components.BaseScreenState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

@Destination
@Composable
internal fun SuggestionsScreen(
    navController: NavController,
    baseScreenState: BaseScreenState,
    viewModel: SuggestionsViewModel = hiltViewModel(),
) {
    RowsScreen(text(R.string.suggestions_title), viewModel, navController, baseScreenState)
}

@HiltViewModel
internal class SuggestionsViewModel @Inject constructor(
    private val suggestionsRepo: SuggestionsRepo,
    private val editRepo: RecipeEditRepo,
    private val recipeRepo: RecipeRepo,
    logger: Logger,
) : RowsViewModel(logger) {

    private var foods: List<JsonObject>? = null
    private var tools: List<JsonObject>? = null
    private var filter = jsonObjectOf(
        FOODS to JsonArray(emptyList()),
        TOOLS to JsonArray(emptyList()),
        MAX_MISSING to DEFAULT_MAX_MISSING,
        ON_HAND to true,
    )

    override suspend fun loadRows(): List<Row> {
        val suggestions = suggestionsRepo.getSuggestions(
            foodIds = foods.idsOf(filter.strings(FOODS)),
            toolIds = tools.idsOf(filter.strings(TOOLS)),
            maxMissing = filter.string(MAX_MISSING).toIntOrNull() ?: DEFAULT_MAX_MISSING,
            includeOnHand = filter.boolean(ON_HAND),
        )
        val selected = filter.strings(FOODS) + filter.strings(TOOLS)
        val filterRow = Row.Item(
            title = text(R.string.suggestions_filter),
            subtitle = if (selected.isEmpty()) text(R.string.suggestions_filter_hint) else text(selected.joinToString()),
            onClick = ::onFilterClick,
        )
        val rows = suggestions.map { it.toRow() }
            .ifEmpty { listOf(Row.Header(text(R.string.suggestions_empty))) }
        return listOf(filterRow) + rows
    }

    private fun List<JsonObject>?.idsOf(names: List<String>): List<String> =
        orEmpty().filter { it.string("name") in names }.map { it.string("id") }

    private fun RecipeSuggestion.toRow() = Row.Item(
        title = text(name),
        subtitle = describe(),
        imageUrl = imageUrl,
        onClick = {
            perform {
                sendEffect(ActionEffect.OpenRecipe(recipeRepo.fetchRecipe(slug).getOrThrow()))
            }
        },
    )

    private fun RecipeSuggestion.describe(): UiText = when {
        missing.isNotEmpty() -> text(R.string.suggestions_missing, missing.joinToString())
        substitutes.isNotEmpty() -> text(
            R.string.suggestions_substitutes,
            substitutes.joinToString { (food, substitute) -> "$food → $substitute" },
        )
        else -> text(R.string.suggestions_nothing_missing)
    }

    private fun onFilterClick() = perform {
        val allFoods = foods ?: editRepo.getFoods().also { foods = it }
        val allTools = tools ?: editRepo.getOrganizers(OrganizerType.TOOL).also { tools = it }
        showForm(
            title = text(R.string.suggestions_filter),
            fields = listOf(
                FormField.Tags(FOODS, text(R.string.suggestions_foods), allFoods.map { it.string("name") }, false),
                FormField.Tags(TOOLS, text(R.string.recipe_tools), allTools.map { it.string("name") }, false),
                FormField.Text(MAX_MISSING, text(R.string.suggestions_max_missing), Kind.NUMBER),
                FormField.Switch(ON_HAND, text(R.string.suggestions_on_hand)),
            ),
            values = filter,
        ) {
            filter = it
            refresh()
        }
    }

    companion object {
        private const val FOODS = "foods"
        private const val TOOLS = "tools"
        private const val MAX_MISSING = "maxMissing"
        private const val ON_HAND = "onHand"
        private const val DEFAULT_MAX_MISSING = 5
    }
}
