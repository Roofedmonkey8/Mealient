package gq.kirmanak.mealient.ui.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.data.browse.BrowseCategory
import gq.kirmanak.mealient.data.browse.BrowseItem
import gq.kirmanak.mealient.data.browse.BrowseRepo
import gq.kirmanak.mealient.datasource.runCatchingExceptCancel
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.util.LoadingState
import gq.kirmanak.mealient.ui.util.LoadingStateNoData
import gq.kirmanak.mealient.ui.util.LoadingStateWithData
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class BrowseViewModel @Inject constructor(
    private val browseRepo: BrowseRepo,
    private val logger: Logger,
) : ViewModel() {

    private val _state = MutableStateFlow(BrowseState())
    val state: StateFlow<BrowseState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(BrowseCategory.COOKBOOKS)
    }

    fun onCategorySelected(category: BrowseCategory) = load(category)

    fun onRefresh() = load(_state.value.category)

    private fun load(category: BrowseCategory) {
        logger.v { "load() called with: category = $category" }
        // Response for the previously selected category must not replace the current one
        loadJob?.cancel()
        _state.update { BrowseState(category, LoadingStateNoData.InitialLoad) }
        loadJob = viewModelScope.launch {
            val items = runCatchingExceptCancel { browseRepo.getItems(category) }.fold(
                onSuccess = { LoadingStateWithData.Success(it) },
                onFailure = {
                    logger.e(it) { "Can't load $category" }
                    LoadingStateNoData.LoadError(it)
                },
            )
            _state.update { it.copy(items = items) }
        }
    }
}

internal data class BrowseState(
    val category: BrowseCategory = BrowseCategory.COOKBOOKS,
    val items: LoadingState<List<BrowseItem>> = LoadingStateNoData.InitialLoad,
)
