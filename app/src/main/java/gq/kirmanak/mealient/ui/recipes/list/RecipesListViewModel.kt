package gq.kirmanak.mealient.ui.recipes.list

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.architecture.valueUpdatesOnly
import gq.kirmanak.mealient.data.auth.AuthRepo
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.data.recipes.impl.RecipeImageUrlProvider
import gq.kirmanak.mealient.data.recipes.search.RecipeSearch
import gq.kirmanak.mealient.database.recipe.entity.RecipeSummaryEntity
import gq.kirmanak.mealient.datasource.models.RecipeQuery
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.common.ActionsViewModel
import gq.kirmanak.mealient.ui.common.text
import gq.kirmanak.mealient.ui.common.toUiText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
internal class RecipesListViewModel @Inject constructor(
    private val recipeRepo: RecipeRepo,
    private val recipeSearch: RecipeSearch,
    private val recipeFilters: RecipeFilters,
    logger: Logger,
    private val recipeImageUrlProvider: RecipeImageUrlProvider,
    authRepo: AuthRepo,
) : ActionsViewModel(logger) {

    private val query = MutableStateFlow(RecipeQuery())
    private var filter = RecipeFilters.EMPTY

    /**
     * Without any filters recipes come from the local storage and are available offline.
     */
    private val pagingData: Flow<PagingData<RecipeSummaryEntity>> = query
        .debounce { if (it.search.isNullOrEmpty()) 0L else SEARCH_DELAY_MS }
        .distinctUntilChanged()
        .flatMapLatest { query ->
            val pager = if (query == RecipeQuery()) recipeRepo.createPager() else recipeSearch.createPager(query)
            pager.flow
        }
        .cachedIn(viewModelScope)

    private val showFavoriteIcon: StateFlow<Boolean> =
        authRepo.isAuthorizedFlow.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val pagingDataRecipeState: Flow<PagingData<RecipeListItemState>> =
        pagingData.combine(showFavoriteIcon) { data, showFavorite ->
            data.map { item ->
                val imageUrl = recipeImageUrlProvider.generateImageUrl(item.imageId, item.imageVersion)
                RecipeListItemState(
                    imageUrl = imageUrl,
                    showFavoriteIcon = showFavorite,
                    entity = item,
                )
            }
        }

    private val _screenState = MutableStateFlow(
        RecipeListState(pagingDataRecipeState = pagingDataRecipeState)
    )
    val screenState: StateFlow<RecipeListState> get() = _screenState.asStateFlow()

    init {
        authRepo.isAuthorizedFlow.valueUpdatesOnly().onEach { hasAuthorized ->
            logger.v { "Authorization state changed to $hasAuthorized" }
            if (hasAuthorized) recipeRepo.refreshRecipes()
        }.launchIn(viewModelScope)
    }

    private fun onRecipeClicked(entity: RecipeSummaryEntity) {
        logger.v { "onRecipeClicked() called with: entity = $entity" }
        viewModelScope.launch {
            // The recipe might have been found on the server but never saved locally
            val error = recipeRepo.fetchRecipe(entity.slug).exceptionOrNull()
            if (error == null || recipeRepo.loadRecipeInfo(entity.remoteId) != null) {
                _screenState.update { it.copy(recipeIdToOpen = entity.remoteId) }
            } else {
                showMessage(error.toUiText())
            }
        }
    }

    private fun onFavoriteIconClick(recipeSummaryEntity: RecipeSummaryEntity) {
        logger.v { "onFavoriteIconClick() called with: recipeSummaryEntity = $recipeSummaryEntity" }
        viewModelScope.launch {
            val result = recipeRepo.updateIsRecipeFavorite(
                entity = recipeSummaryEntity,
                isFavorite = recipeSummaryEntity.isFavorite.not(),
            )
            val snackbar = result.fold(
                onSuccess = { isFavorite ->
                    val name = recipeSummaryEntity.name
                    if (isFavorite) {
                        RecipeListSnackbar.FavoriteAdded(name)
                    } else {
                        RecipeListSnackbar.FavoriteRemoved(name)
                    }
                },
                onFailure = {
                    RecipeListSnackbar.FavoriteUpdateFailed
                }
            )
            recipeSearch.invalidate()
            _screenState.update { it.copy(snackbarState = snackbar) }
        }
    }

    private fun onDeleteConfirm(recipeSummaryEntity: RecipeSummaryEntity) {
        logger.v { "onDeleteConfirm() called with: recipeSummaryEntity = $recipeSummaryEntity" }
        viewModelScope.launch {
            val result = recipeRepo.deleteRecipe(recipeSummaryEntity)
            logger.d { "onDeleteConfirm: delete result is $result" }
            val snackbar = result.fold(
                onSuccess = { null },
                onFailure = { RecipeListSnackbar.DeleteFailed },
            )
            recipeSearch.invalidate()
            _screenState.update { it.copy(snackbarState = snackbar) }
        }
    }

    private fun onSnackbarShown() {
        _screenState.update { it.copy(snackbarState = null) }
    }

    private fun onRecipeOpen() {
        logger.v { "onRecipeOpen() called" }
        _screenState.update { it.copy(recipeIdToOpen = null) }
    }

    fun onEvent(event: RecipeListEvent) {
        logger.v { "onEvent() called with: event = $event" }
        when (event) {
            is RecipeListEvent.DeleteConfirmed -> onDeleteConfirm(event.recipe.entity)
            is RecipeListEvent.FavoriteClick -> onFavoriteIconClick(event.recipe.entity)
            is RecipeListEvent.RecipeClick -> onRecipeClicked(event.recipe.entity)
            is RecipeListEvent.SnackbarShown -> onSnackbarShown()
            is RecipeListEvent.RecipeOpened -> onRecipeOpen()
            is RecipeListEvent.SearchQueryChanged -> onSearchQueryChanged(event)
            is RecipeListEvent.FilterClick -> onFilterClick()
            is RecipeListEvent.FilterClear -> onFilterClear()
        }
    }

    private fun onSearchQueryChanged(event: RecipeListEvent.SearchQueryChanged) {
        logger.v { "onSearchQueryChanged() called with: event = $event" }
        _screenState.update { it.copy(searchQuery = event.query) }
        query.update { it.copy(search = event.query.trim().ifEmpty { null }) }
    }

    private fun onFilterClick() = perform {
        val options = recipeFilters.loadOptions()
        showForm(
            title = text(R.string.recipes_filter_title),
            fields = options.fields,
            values = filter,
        ) { values ->
            filter = values
            query.update { options.toQuery(values).copy(search = it.search) }
            _screenState.update { it.copy(isFilterActive = values != RecipeFilters.EMPTY) }
        }
    }

    private fun onFilterClear() {
        filter = RecipeFilters.EMPTY
        query.update { RecipeQuery(search = it.search) }
        _screenState.update { it.copy(isFilterActive = false) }
    }

    companion object {
        private const val SEARCH_DELAY_MS = 400L
    }
}

internal data class RecipeListState(
    val pagingDataRecipeState: Flow<PagingData<RecipeListItemState>>,
    val snackbarState: RecipeListSnackbar? = null,
    val recipeIdToOpen: String? = null,
    val searchQuery: String = "",
    val isFilterActive: Boolean = false,
)

internal sealed interface RecipeListEvent {

    data class DeleteConfirmed(val recipe: RecipeListItemState) : RecipeListEvent

    data class FavoriteClick(val recipe: RecipeListItemState) : RecipeListEvent

    data class RecipeClick(val recipe: RecipeListItemState) : RecipeListEvent

    data object RecipeOpened : RecipeListEvent

    data object SnackbarShown : RecipeListEvent

    data object FilterClick : RecipeListEvent

    data object FilterClear : RecipeListEvent

    data class SearchQueryChanged(val query: String) : RecipeListEvent
}