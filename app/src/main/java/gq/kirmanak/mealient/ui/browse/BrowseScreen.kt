package gq.kirmanak.mealient.ui.browse

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.navigate
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.browse.BrowseCategory
import gq.kirmanak.mealient.data.browse.BrowseItem
import gq.kirmanak.mealient.shopping_lists.ui.composables.getErrorMessage
import gq.kirmanak.mealient.ui.AppTheme
import gq.kirmanak.mealient.ui.components.BaseScreenState
import gq.kirmanak.mealient.ui.components.BaseScreenWithNavigation
import gq.kirmanak.mealient.ui.components.LazyColumnWithLoadingState
import gq.kirmanak.mealient.ui.components.previewBaseScreenState
import gq.kirmanak.mealient.ui.destinations.BrowseRecipesScreenDestination
import gq.kirmanak.mealient.ui.preview.ColorSchemePreview
import gq.kirmanak.mealient.ui.util.LoadingStateWithData
import gq.kirmanak.mealient.ui.util.error

@Destination
@Composable
internal fun BrowseScreen(
    navController: NavController,
    baseScreenState: BaseScreenState,
    viewModel: BrowseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    BrowseScreen(
        state = state,
        baseScreenState = baseScreenState,
        onCategorySelected = viewModel::onCategorySelected,
        onRefresh = viewModel::onRefresh,
        onItemClick = {
            navController.navigate(BrowseRecipesScreenDestination(state.category, it.id, it.name))
        },
    )
}

@Composable
internal fun BrowseScreen(
    state: BrowseState,
    baseScreenState: BaseScreenState,
    onCategorySelected: (BrowseCategory) -> Unit,
    onRefresh: () -> Unit,
    onItemClick: (BrowseItem) -> Unit,
) {
    BaseScreenWithNavigation(baseScreenState = baseScreenState) { modifier ->
        Column(modifier = modifier) {
            ScrollableTabRow(selectedTabIndex = state.category.ordinal) {
                BrowseCategory.entries.forEach { category ->
                    Tab(
                        selected = category == state.category,
                        onClick = { onCategorySelected(category) },
                        text = { Text(text = stringResource(id = category.nameRes)) },
                    )
                }
            }

            LazyColumnWithLoadingState(
                loadingState = state.items,
                emptyListError = state.items.error?.let { getErrorMessage(it) }
                    ?: stringResource(id = R.string.browse_empty),
                retryButtonText = stringResource(id = R.string.generic_try_again),
                snackbarText = null,
                onRefresh = onRefresh,
            ) { items ->
                items(items = items, key = { it.id }) { item ->
                    ListItem(
                        modifier = Modifier.clickable { onItemClick(item) },
                        headlineContent = { Text(text = item.name) },
                        supportingContent = item.description
                            .takeIf { it.isNotBlank() }
                            ?.let { description -> { Text(text = description) } },
                    )
                }
            }
        }
    }
}

@get:StringRes
private val BrowseCategory.nameRes: Int
    get() = when (this) {
        BrowseCategory.COOKBOOKS -> R.string.browse_cookbooks
        BrowseCategory.CATEGORIES -> R.string.recipe_categories
        BrowseCategory.TAGS -> R.string.recipe_tags
        BrowseCategory.TOOLS -> R.string.recipe_tools
    }

@ColorSchemePreview
@Composable
private fun BrowseScreenPreview() {
    AppTheme {
        BrowseScreen(
            state = BrowseState(
                items = LoadingStateWithData.Success(
                    listOf(
                        BrowseItem("1", "Weeknight dinners", "Ready in 30 minutes"),
                        BrowseItem("2", "Baking"),
                    )
                ),
            ),
            baseScreenState = previewBaseScreenState(),
            onCategorySelected = {},
            onRefresh = {},
            onItemClick = {},
        )
    }
}
