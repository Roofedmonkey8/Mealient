package gq.kirmanak.mealient.ui.browse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.navigate
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.browse.BrowseCategory
import gq.kirmanak.mealient.shopping_lists.ui.composables.getErrorMessage
import gq.kirmanak.mealient.ui.Dimens
import gq.kirmanak.mealient.ui.components.BaseScreen
import gq.kirmanak.mealient.ui.components.LazyColumnWithLoadingState
import gq.kirmanak.mealient.ui.destinations.RecipeScreenDestination
import gq.kirmanak.mealient.ui.util.error

data class BrowseRecipesScreenArgs(
    val category: BrowseCategory,
    val itemId: String,
    val title: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Destination(navArgsDelegate = BrowseRecipesScreenArgs::class)
@Composable
internal fun BrowseRecipesScreen(
    navController: NavController,
    viewModel: BrowseRecipesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state.recipeIdToOpen) {
        state.recipeIdToOpen?.let {
            navController.navigate(RecipeScreenDestination(it))
            viewModel.onRecipeOpened()
        }
    }

    BaseScreen(
        topAppBar = {
            TopAppBar(
                title = { Text(text = state.title) },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Default.ArrowBack,
                            contentDescription = stringResource(id = R.string.generic_back),
                        )
                    }
                },
            )
        },
    ) { modifier ->
        LazyColumnWithLoadingState(
            modifier = modifier,
            loadingState = state.recipes,
            emptyListError = state.recipes.error?.let { getErrorMessage(it) }
                ?: stringResource(id = R.string.fragment_recipes_list_no_recipes),
            retryButtonText = stringResource(id = R.string.generic_try_again),
            snackbarText = state.errorToShow?.let { getErrorMessage(it) },
            onSnackbarShown = viewModel::onErrorShown,
            onRefresh = viewModel::onRefresh,
        ) { recipes ->
            items(items = recipes, key = { it.id }) { recipe ->
                BrowseRecipeItem(recipe = recipe, onClick = { viewModel.onRecipeClick(recipe) })
            }
        }
    }
}

@Composable
private fun BrowseRecipeItem(
    recipe: BrowseRecipe,
    onClick: () -> Unit,
) {
    val placeholder = painterResource(id = R.drawable.placeholder_recipe)
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = { Text(text = recipe.name) },
        leadingContent = {
            AsyncImage(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(Dimens.Small)),
                model = recipe.imageUrl,
                contentDescription = null,
                placeholder = placeholder,
                error = placeholder,
                fallback = placeholder,
                contentScale = ContentScale.Crop,
            )
        },
    )
}
