package gq.kirmanak.mealient.ui.browse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.data.browse.BrowseRepo
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.data.recipes.impl.RecipeImageUrlProvider
import gq.kirmanak.mealient.datasource.runCatchingExceptCancel
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.navArgs
import gq.kirmanak.mealient.ui.util.LoadingHelperFactory
import gq.kirmanak.mealient.ui.util.LoadingState
import gq.kirmanak.mealient.ui.util.LoadingStateNoData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class BrowseRecipesViewModel @Inject constructor(
    private val browseRepo: BrowseRepo,
    private val recipeRepo: RecipeRepo,
    private val imageUrlProvider: RecipeImageUrlProvider,
    private val logger: Logger,
    loadingHelperFactory: LoadingHelperFactory,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val args = savedStateHandle.navArgs<BrowseRecipesScreenArgs>()

    private val loadingHelper = loadingHelperFactory.create(viewModelScope) {
        runCatchingExceptCancel {
            browseRepo.getRecipes(args.category, args.itemId).map {
                BrowseRecipe(it.remoteId, it.slug, it.name, imageUrlProvider.generateImageUrl(it.remoteId, it.imageVersion))
            }
        }
    }

    private val _state = MutableStateFlow(BrowseRecipesState(title = args.title))
    val state: StateFlow<BrowseRecipesState> = _state.asStateFlow()

    init {
        loadingHelper.loadingState
            .onEach { recipes -> _state.update { it.copy(recipes = recipes) } }
            .launchIn(viewModelScope)
        onRefresh()
    }

    fun onRefresh() {
        viewModelScope.launch {
            loadingHelper.refresh().onFailure { error ->
                logger.e(error) { "Can't load recipes" }
                _state.update { it.copy(errorToShow = error) }
            }
        }
    }

    fun onRecipeClick(recipe: BrowseRecipe) {
        viewModelScope.launch {
            recipeRepo.fetchRecipe(recipe.slug)
                .onSuccess { id -> _state.update { it.copy(recipeIdToOpen = id) } }
                .onFailure { error -> _state.update { it.copy(errorToShow = error) } }
        }
    }

    fun onRecipeOpened() = _state.update { it.copy(recipeIdToOpen = null) }

    fun onErrorShown() = _state.update { it.copy(errorToShow = null) }
}

internal data class BrowseRecipe(
    val id: String,
    val slug: String,
    val name: String,
    val imageUrl: String?,
)

internal data class BrowseRecipesState(
    val title: String,
    val recipes: LoadingState<List<BrowseRecipe>> = LoadingStateNoData.InitialLoad,
    val recipeIdToOpen: String? = null,
    val errorToShow: Throwable? = null,
)
