package gq.kirmanak.mealient.ui.recipes.info

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.navigate
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.database.recipe.entity.RecipeAsset
import gq.kirmanak.mealient.shopping_lists.ui.composables.getErrorMessage
import gq.kirmanak.mealient.ui.AppTheme
import gq.kirmanak.mealient.ui.Dimens
import gq.kirmanak.mealient.ui.common.ActionsHost
import gq.kirmanak.mealient.ui.common.BackTopAppBar
import gq.kirmanak.mealient.ui.components.BaseScreen
import gq.kirmanak.mealient.ui.destinations.RecipeEditScreenDestination
import gq.kirmanak.mealient.ui.destinations.TimelineScreenDestination
import gq.kirmanak.mealient.ui.preview.ColorSchemePreview

data class RecipeScreenArgs(
    val recipeId: String,
)

@Destination(
    navArgsDelegate = RecipeScreenArgs::class,
)
@Composable
internal fun RecipeScreen(
    navController: NavController,
    viewModel: RecipeInfoViewModel = hiltViewModel(),
    actionsViewModel: RecipeActionsViewModel = hiltViewModel(),
    menuViewModel: RecipeMenuViewModel = hiltViewModel(),
) {
    val changesCount by menuViewModel.changesCount.collectAsState()
    val menuState by menuViewModel.actionsState.collectAsState()
    var scale by rememberSaveable { mutableDoubleStateOf(1.0) }

    LaunchedEffect(changesCount) { viewModel.reload() }

    val state by viewModel.uiState.collectAsState()
    val actionsState by actionsViewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    actionsState.message?.text?.let { message ->
        LaunchedEffect(actionsState.message) {
            snackbarHostState.showSnackbar(message)
            actionsViewModel.onEvent(RecipeActionsEvent.MessageShown)
        }
    }

    ActionsHost(menuViewModel, navController, snackbarHostState)

    BaseScreen(
        topAppBar = {
            BackTopAppBar(
                title = "",
                onBack = { navController.navigateUp() },
                actions = {
                    val recipeId = state.summaryEntity?.remoteId
                    if (recipeId != null) {
                        RecipeMenu(
                            onEditClick = { navController.navigate(RecipeEditScreenDestination(recipeId)) },
                            onTimelineClick = { navController.navigate(TimelineScreenDestination(recipeId)) },
                            onShareClick = menuViewModel::onShareClick,
                            onMenuClick = { menuViewModel.onMenuClick(scale) },
                        )
                    }
                },
            )
        },
        snackbarHostState = snackbarHostState,
    ) { modifier ->
        RecipeScreen(
            modifier = modifier,
            state = state,
            actionsState = actionsState,
            onEvent = actionsViewModel::onEvent,
            scale = scale,
            onScaleChange = { scale = it },
            onMadeClick = menuViewModel::onMadeClick,
            onAssetClick = menuViewModel::onAssetClick,
        )
        if (menuState.isBusy) LinearProgressIndicator(modifier = modifier.fillMaxWidth())
    }
}

@Composable
private fun RecipeMenu(
    onEditClick: () -> Unit,
    onTimelineClick: () -> Unit,
    onShareClick: () -> Unit,
    onMenuClick: () -> Unit,
) {
    MenuButton(Icons.Default.Edit, R.string.recipe_menu_edit, onEditClick)
    MenuButton(Icons.Default.Timeline, R.string.timeline_title, onTimelineClick)
    MenuButton(Icons.Default.Share, R.string.recipe_menu_share, onShareClick)
    MenuButton(Icons.Default.MoreVert, R.string.recipe_menu_title, onMenuClick)
}

@Composable
private fun MenuButton(icon: ImageVector, @StringRes description: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(imageVector = icon, contentDescription = stringResource(id = description))
    }
}

private val RecipeActionMessage.text: String
    @Composable
    get() = when (this) {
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
    scale: Double = 1.0,
    onScaleChange: (Double) -> Unit = {},
    onMadeClick: () -> Unit = {},
    onAssetClick: (RecipeAsset) -> Unit = {},
) {
    KeepScreenOn()

    val ingredients = remember(state.recipeIngredients, scale) {
        state.recipeIngredients.map { it.scale(scale) }
    }
    val instructions = remember(state.recipeInstructions, scale) {
        state.recipeInstructions.mapValues { (_, ingredients) -> ingredients.map { it.scale(scale) } }
    }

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
            scale = scale,
            onEvent = onEvent,
            onMadeClick = onMadeClick,
        )

        OverviewSection(
            details = state.details,
            recipeYield = state.recipeYield,
        )

        if (state.showIngredients) {
            ScaleSelector(
                servings = state.details.servings,
                scale = scale,
                onScaleChange = onScaleChange,
            )
            IngredientsSection(
                ingredients = ingredients,
            )
        }

        if (state.showInstructions) {
            InstructionsSection(
                instructions = instructions,
            )
        }

        if (state.details.notes.isNotEmpty()) {
            NotesSection(notes = state.details.notes)
        }

        if (state.details.nutrition.isNotEmpty()) {
            NutritionSection(nutrition = state.details.nutrition)
        }

        if (state.details.assets.isNotEmpty()) {
            AssetsSection(assets = state.details.assets, onAssetClick = onAssetClick)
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

