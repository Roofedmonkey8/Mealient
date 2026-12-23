package gq.kirmanak.mealient.ui.recipes.info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import com.ramcosta.composedestinations.annotation.Destination
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.shopping_lists.ui.composables.getErrorMessage
import gq.kirmanak.mealient.ui.AppTheme
import gq.kirmanak.mealient.ui.Dimens
import gq.kirmanak.mealient.ui.components.BaseScreen
import gq.kirmanak.mealient.ui.preview.ColorSchemePreview

data class RecipeScreenArgs(
    val recipeId: String,
)

@Destination(
    navArgsDelegate = RecipeScreenArgs::class,
)
@Composable
internal fun RecipeScreen(
    viewModel: RecipeInfoViewModel = hiltViewModel(),
    actionsViewModel: RecipeActionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val actionsState by actionsViewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    actionsState.message?.text?.let { message ->
        LaunchedEffect(actionsState.message) {
            snackbarHostState.showSnackbar(message)
            actionsViewModel.onEvent(RecipeActionsEvent.MessageShown)
        }
    }

    BaseScreen(snackbarHostState = snackbarHostState) { modifier ->
        RecipeScreen(
            modifier = modifier,
            state = state,
            actionsState = actionsState,
            onEvent = actionsViewModel::onEvent,
        )
    }
}

private val RecipeActionMessage.text: String
    @Composable
    get() = when (this) {
        is RecipeActionMessage.MarkedAsMade -> stringResource(R.string.recipe_message_made)
        is RecipeActionMessage.AddedToShoppingList -> stringResource(R.string.recipe_message_shopping_list)
        is RecipeActionMessage.AddedToMealPlan -> stringResource(R.string.recipe_message_meal_plan)
        is RecipeActionMessage.Failure -> getErrorMessage(error)
    }

@Composable
internal fun RecipeScreen(
    state: RecipeInfoUiState,
    actionsState: RecipeActionsState,
    onEvent: (RecipeActionsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    KeepScreenOn()

    Column(
        modifier = modifier
            .verticalScroll(
                state = rememberScrollState(),
            ),
        verticalArrangement = Arrangement.spacedBy(Dimens.Small, Alignment.Top),
    ) {
        HeaderSection(
            imageUrl = state.imageUrl,
            title = state.title,
            description = state.description,
        )

        RecipeActionsSection(
            state = actionsState,
            onEvent = onEvent,
        )

        OverviewSection(
            details = state.details,
            recipeYield = state.recipeYield,
        )

        if (state.showIngredients) {
            IngredientsSection(
                ingredients = state.recipeIngredients,
            )
        }

        if (state.showInstructions) {
            InstructionsSection(
                instructions = state.recipeInstructions,
            )
        }

        if (state.details.notes.isNotEmpty()) {
            NotesSection(notes = state.details.notes)
        }

        if (state.details.nutrition.isNotEmpty()) {
            NutritionSection(nutrition = state.details.nutrition)
        }

        if (state.details.areCommentsEnabled) {
            CommentsSection(state = actionsState, onEvent = onEvent)
        }
    }
}

@ColorSchemePreview
@Composable
private fun RecipeScreenPreview() {
    AppTheme {
        RecipeScreen(
            state = RecipeInfoUiState(
                showIngredients = true,
                showInstructions = true,
                summaryEntity = SUMMARY_ENTITY,
                recipeIngredients = INGREDIENTS,
                recipeInstructions = INSTRUCTIONS,
                title = "Recipe title",
                description = "Recipe description",
            ),
            actionsState = RecipeActionsState(rating = 4.0),
            onEvent = {},
        )
    }
}

