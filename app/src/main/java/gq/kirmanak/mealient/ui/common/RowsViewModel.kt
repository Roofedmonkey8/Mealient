package gq.kirmanak.mealient.ui.common

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import gq.kirmanak.mealient.datasource.runCatchingExceptCancel
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.util.LoadingState
import gq.kirmanak.mealient.ui.util.LoadingStateNoData
import gq.kirmanak.mealient.ui.util.LoadingStateWithData
import gq.kirmanak.mealient.ui.util.data
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * View model of a screen which is a list of rows. [RowsScreen] displays it.
 */
internal abstract class RowsViewModel(logger: Logger) : ActionsViewModel(logger) {

    private val _rows = MutableStateFlow<LoadingState<List<Row>>>(LoadingStateNoData.InitialLoad)
    val rows: StateFlow<LoadingState<List<Row>>> = _rows.asStateFlow()

    private var loadJob: Job? = null

    protected abstract suspend fun loadRows(): List<Row>

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _rows.update { state ->
                state.data?.let { LoadingStateWithData.Refreshing(it) } ?: LoadingStateNoData.InitialLoad
            }
            runCatchingExceptCancel { loadRows() }
                .onSuccess { rows -> _rows.value = LoadingStateWithData.Success(rows) }
                .onFailure { error ->
                    logger.e(error) { "Can't load the screen" }
                    val oldRows = _rows.value.data
                    if (oldRows == null) {
                        _rows.value = LoadingStateNoData.LoadError(error)
                    } else {
                        _rows.value = LoadingStateWithData.Success(oldRows)
                        showMessage(error.toUiText())
                    }
                }
        }
    }

    /**
     * Same as [perform] but also shows the changes made by [block].
     */
    protected fun change(success: UiText? = null, block: suspend () -> Unit) = perform(success) {
        block()
        refresh()
    }
}

@Immutable
internal sealed interface Row {

    data class Header(val title: UiText) : Row

    data class Item(
        val title: UiText,
        val subtitle: UiText? = null,
        val imageUrl: String? = null,
        val onClick: (() -> Unit)? = null,
    ) : Row

    data class Toggle(
        val title: UiText,
        val isChecked: Boolean,
        val onChange: (Boolean) -> Unit,
    ) : Row
}
