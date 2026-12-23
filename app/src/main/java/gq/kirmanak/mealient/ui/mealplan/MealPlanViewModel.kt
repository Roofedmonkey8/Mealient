package gq.kirmanak.mealient.ui.mealplan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.data.mealplan.MealPlanRepo
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.datasource.models.GetMealPlanResponse
import gq.kirmanak.mealient.datasource.models.GetRecipeSummaryResponse
import gq.kirmanak.mealient.datasource.models.MealPlanEntryType
import gq.kirmanak.mealient.datasource.runCatchingExceptCancel
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.util.LoadingState
import gq.kirmanak.mealient.ui.util.LoadingStateNoData
import gq.kirmanak.mealient.ui.util.LoadingStateWithData
import gq.kirmanak.mealient.ui.util.data
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import javax.inject.Inject

@HiltViewModel
internal class MealPlanViewModel @Inject constructor(
    private val mealPlanRepo: MealPlanRepo,
    private val recipeRepo: RecipeRepo,
    private val logger: Logger,
) : ViewModel() {

    private val _state = MutableStateFlow(MealPlanState(weekStart = currentWeekStart()))
    val state: StateFlow<MealPlanState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var searchJob: Job? = null

    init {
        load()
    }

    fun onEvent(event: MealPlanEvent) {
        logger.v { "onEvent() called with: event = $event" }
        when (event) {
            is MealPlanEvent.Refresh -> load()
            is MealPlanEvent.PreviousWeek -> showWeek(_state.value.weekStart.minus(1, DateTimeUnit.WEEK))
            is MealPlanEvent.NextWeek -> showWeek(_state.value.weekStart.plus(1, DateTimeUnit.WEEK))
            is MealPlanEvent.CurrentWeek -> showWeek(currentWeekStart())
            is MealPlanEvent.AddClick -> _state.update { it.copy(newEntry = NewMealPlanEntry(event.date)) }
            is MealPlanEvent.AddDismiss -> dismissDialog()
            is MealPlanEvent.TypeSelected -> updateNewEntry { it.copy(type = event.type) }
            is MealPlanEvent.TextChanged -> onTextChanged(event.text)
            is MealPlanEvent.AddRecipe -> addEntry { mealPlanRepo.addRecipe(it.date, it.type, event.recipeId) }
            is MealPlanEvent.AddNote -> addEntry { mealPlanRepo.addNote(it.date, it.type, it.text.trim()) }
            is MealPlanEvent.AddRandom -> addEntry { mealPlanRepo.addRandomRecipe(it.date, it.type) }
            is MealPlanEvent.Delete -> changePlan { mealPlanRepo.deleteEntry(event.id) }
            is MealPlanEvent.RecipeClick -> openRecipe(event.slug)
            is MealPlanEvent.RecipeOpened -> _state.update { it.copy(recipeIdToOpen = null) }
            is MealPlanEvent.ErrorShown -> _state.update { it.copy(errorToShow = null) }
        }
    }

    private fun showWeek(weekStart: LocalDate) {
        _state.update { it.copy(weekStart = weekStart, days = LoadingStateNoData.InitialLoad) }
        load()
    }

    private fun load() {
        // Response for the previously selected week must not replace the current one
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val weekStart = _state.value.weekStart
            _state.update { state ->
                val days = state.days.data
                    ?.let { LoadingStateWithData.Refreshing(it) }
                    ?: LoadingStateNoData.InitialLoad
                state.copy(days = days)
            }
            runCatchingExceptCancel {
                mealPlanRepo.getEntries(weekStart, weekStart.plus(DAYS_IN_WEEK - 1, DateTimeUnit.DAY))
            }.onSuccess { entries ->
                _state.update {
                    it.copy(days = LoadingStateWithData.Success(groupByDay(weekStart, entries)))
                }
            }.onFailure { error ->
                logger.e(error) { "Can't load the meal plan" }
                _state.update { state ->
                    val days = state.days.data
                    if (days == null) {
                        state.copy(days = LoadingStateNoData.LoadError(error))
                    } else {
                        state.copy(days = LoadingStateWithData.Success(days), errorToShow = error)
                    }
                }
            }
        }
    }

    private fun dismissDialog() {
        searchJob?.cancel()
        _state.update { it.copy(newEntry = null) }
    }

    private fun updateNewEntry(block: (NewMealPlanEntry) -> NewMealPlanEntry) {
        _state.update { it.copy(newEntry = it.newEntry?.let(block)) }
    }

    private fun onTextChanged(text: String) {
        searchJob?.cancel()
        updateNewEntry { it.copy(text = text, recipes = emptyList()) }
        if (text.isBlank()) return
        searchJob = viewModelScope.launch {
            delay(SEARCH_DELAY_MS)
            runCatchingExceptCancel {
                mealPlanRepo.searchRecipes(text.trim())
            }.onSuccess { recipes ->
                updateNewEntry { it.copy(recipes = recipes) }
            }.onFailure { error ->
                logger.e(error) { "Can't search recipes" }
                _state.update { it.copy(errorToShow = error) }
            }
        }
    }

    private fun addEntry(block: suspend (NewMealPlanEntry) -> Unit) {
        val newEntry = _state.value.newEntry ?: return
        dismissDialog()
        changePlan { block(newEntry) }
    }

    private fun changePlan(block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatchingExceptCancel { block() }
                .onSuccess { load() }
                .onFailure { error ->
                    logger.e(error) { "Can't change the meal plan" }
                    _state.update { it.copy(errorToShow = error) }
                }
        }
    }

    private fun openRecipe(slug: String) {
        viewModelScope.launch {
            recipeRepo.fetchRecipe(slug)
                .onSuccess { id -> _state.update { it.copy(recipeIdToOpen = id) } }
                .onFailure { error -> _state.update { it.copy(errorToShow = error) } }
        }
    }

    companion object {
        private const val SEARCH_DELAY_MS = 300L
        private const val DAYS_IN_WEEK = 7

        private fun currentWeekStart(): LocalDate {
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            return today.minus(today.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
        }

        /**
         * The first group has no date, it contains entries planned for the whole week.
         */
        private fun groupByDay(
            weekStart: LocalDate,
            entries: List<GetMealPlanResponse>,
        ): List<MealPlanDay> {
            val (weekEntries, dayEntries) = entries.partition { it.endDate != null }
            val byDate = dayEntries.groupBy { it.date }
            val days = List(DAYS_IN_WEEK) { index ->
                val date = weekStart.plus(index, DateTimeUnit.DAY)
                MealPlanDay(date, byDate[date].orEmpty().sortedBy { it.entryType })
            }
            return if (weekEntries.isEmpty()) days else listOf(MealPlanDay(null, weekEntries)) + days
        }
    }
}

internal data class MealPlanDay(
    val date: LocalDate?,
    val entries: List<GetMealPlanResponse>,
)

internal data class NewMealPlanEntry(
    val date: LocalDate,
    val type: MealPlanEntryType = MealPlanEntryType.DINNER,
    val text: String = "",
    val recipes: List<GetRecipeSummaryResponse> = emptyList(),
)

internal data class MealPlanState(
    val weekStart: LocalDate,
    val days: LoadingState<List<MealPlanDay>> = LoadingStateNoData.InitialLoad,
    val newEntry: NewMealPlanEntry? = null,
    val recipeIdToOpen: String? = null,
    val errorToShow: Throwable? = null,
)

internal sealed interface MealPlanEvent {
    data object Refresh : MealPlanEvent
    data object PreviousWeek : MealPlanEvent
    data object NextWeek : MealPlanEvent
    data object CurrentWeek : MealPlanEvent
    data class AddClick(val date: LocalDate) : MealPlanEvent
    data object AddDismiss : MealPlanEvent
    data class TypeSelected(val type: MealPlanEntryType) : MealPlanEvent
    data class TextChanged(val text: String) : MealPlanEvent
    data class AddRecipe(val recipeId: String) : MealPlanEvent
    data object AddNote : MealPlanEvent
    data object AddRandom : MealPlanEvent
    data class Delete(val id: Int) : MealPlanEvent
    data class RecipeClick(val slug: String) : MealPlanEvent
    data object RecipeOpened : MealPlanEvent
    data object ErrorShown : MealPlanEvent
}
