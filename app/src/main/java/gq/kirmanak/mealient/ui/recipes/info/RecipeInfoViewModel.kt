package gq.kirmanak.mealient.ui.recipes.info

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.data.recipes.impl.RecipeImageUrlProvider
import gq.kirmanak.mealient.database.recipe.entity.RecipeIngredientEntity
import gq.kirmanak.mealient.database.recipe.entity.RecipeInstructionEntity
import gq.kirmanak.mealient.database.recipe.entity.RecipeWithSummaryAndIngredientsAndInstructions
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.navArgs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class RecipeInfoViewModel @Inject constructor(
    private val recipeRepo: RecipeRepo,
    private val logger: Logger,
    private val recipeImageUrlProvider: RecipeImageUrlProvider,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val args = savedStateHandle.navArgs<RecipeScreenArgs>()

    private val _uiState = MutableStateFlow(RecipeInfoUiState())
    val uiState: StateFlow<RecipeInfoUiState> = _uiState.asStateFlow()

    /**
     * The recipe might have been edited since the last time.
     */
    fun reload() {
        viewModelScope.launch { _uiState.value = load() }
    }

    private suspend fun load(): RecipeInfoUiState {
        logger.v { "Loading UI state with args = $args" }
        val entity = recipeRepo.loadRecipeInfo(args.recipeId) ?: return RecipeInfoUiState()
        logger.v { "Loaded recipe info = $entity" }
        val summary = entity.recipeSummaryEntity
        return RecipeInfoUiState(
            showIngredients = entity.recipeIngredients.isNotEmpty(),
            showInstructions = entity.recipeInstructions.isNotEmpty(),
            summaryEntity = summary,
            recipeIngredients = entity.recipeIngredients,
            recipeInstructions = associateInstructionsToIngredients(entity),
            title = summary.name,
            description = summary.description,
            imageUrl = summary.imageId?.let {
                recipeImageUrlProvider.generateImageUrl(it, summary.imageVersion)
            },
            recipeYield = entity.recipeEntity.recipeYield,
            details = entity.recipeEntity.details,
        )
    }
}

private fun associateInstructionsToIngredients(
    recipe: RecipeWithSummaryAndIngredientsAndInstructions,
): Map<RecipeInstructionEntity, List<RecipeIngredientEntity>> {
    return recipe.recipeInstructions.associateWith { instruction ->
        recipe.recipeIngredientToInstructionEntity
            .filter { it.instructionId == instruction.id }
            .flatMap { mapping ->
                recipe.recipeIngredients.filter { ingredient ->
                    ingredient.id == mapping.ingredientId
                }
            }
    }
}
