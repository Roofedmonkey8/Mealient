package gq.kirmanak.mealient.ui.recipes.info

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.data.mealplan.MealPlanRepo
import gq.kirmanak.mealient.data.recipes.RecipeActionsRepo
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.datasource.models.GetRecipeCommentResponse
import gq.kirmanak.mealient.datasource.models.GetShoppingListsSummaryResponse
import gq.kirmanak.mealient.datasource.models.MealPlanEntryType
import gq.kirmanak.mealient.datasource.runCatchingExceptCancel
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.navArgs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import javax.inject.Inject

/**
 * Online part of the recipe screen. The recipe itself is available offline, so
 * nothing here is allowed to prevent it from being displayed.
 */
@HiltViewModel
internal class RecipeActionsViewModel @Inject constructor(
    private val recipeRepo: RecipeRepo,
    private val actionsRepo: RecipeActionsRepo,
    private val mealPlanRepo: MealPlanRepo,
    private val logger: Logger,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val recipeId = savedStateHandle.navArgs<RecipeScreenArgs>().recipeId

    private val _state = MutableStateFlow(RecipeActionsState())
    val state: StateFlow<RecipeActionsState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            runCatchingExceptCancel {
                val rating = actionsRepo.getUserRating(recipeId)
                _state.update { it.copy(rating = rating) }
            }.onFailure { logger.e(it) { "Can't load the rating" } }
        }
        viewModelScope.launch {
            runCatchingExceptCancel { loadComments() }
                .onFailure { logger.e(it) { "Can't load comments" } }
        }
    }

    fun onEvent(event: RecipeActionsEvent) {
        logger.v { "onEvent() called with: event = $event" }
        when (event) {
            is RecipeActionsEvent.RatingSelected -> perform {
                actionsRepo.setUserRating(getSlug(), event.rating)
                _state.update { it.copy(rating = event.rating.toDouble()) }
            }

            is RecipeActionsEvent.MadeClick -> perform(RecipeActionMessage.MarkedAsMade) {
                actionsRepo.markAsMade(getSlug())
            }

            is RecipeActionsEvent.ShoppingListClick -> perform {
                val lists = actionsRepo.getShoppingLists()
                _state.update { it.copy(shoppingLists = lists) }
            }

            is RecipeActionsEvent.ShoppingListSelected -> {
                _state.update { it.copy(shoppingLists = null) }
                perform(RecipeActionMessage.AddedToShoppingList) {
                    actionsRepo.addToShoppingList(event.listId, recipeId)
                }
            }

            is RecipeActionsEvent.ShoppingListDismissed -> {
                _state.update { it.copy(shoppingLists = null) }
            }

            is RecipeActionsEvent.MealPlanSelected -> perform(RecipeActionMessage.AddedToMealPlan) {
                mealPlanRepo.addRecipe(event.date, event.type, recipeId)
            }

            is RecipeActionsEvent.CommentChanged -> {
                _state.update { it.copy(newComment = event.text) }
            }

            is RecipeActionsEvent.CommentSubmitted -> submitComment()

            is RecipeActionsEvent.CommentDeleted -> perform {
                actionsRepo.deleteComment(event.id)
                loadComments()
            }

            is RecipeActionsEvent.MessageShown -> _state.update { it.copy(message = null) }
        }
    }

    private fun submitComment() {
        val text = _state.value.newComment.trim()
        if (text.isEmpty() || _state.value.isSubmittingComment) return
        _state.update { it.copy(isSubmittingComment = true) }
        perform {
            try {
                actionsRepo.addComment(recipeId, text)
                _state.update { it.copy(newComment = "") }
            } finally {
                _state.update { it.copy(isSubmittingComment = false) }
            }
            loadComments()
        }
    }

    private suspend fun loadComments() {
        val userId = actionsRepo.getCurrentUserId()
        val comments = actionsRepo.getComments(getSlug()).sortedBy { it.createdAt }
        _state.update { it.copy(userId = userId, comments = comments) }
    }

    private suspend fun getSlug(): String {
        val info = checkNotNull(recipeRepo.loadRecipeInfo(recipeId)) { "Recipe isn't loaded" }
        return info.recipeSummaryEntity.slug
    }

    private fun perform(
        successMessage: RecipeActionMessage? = null,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            val message = runCatchingExceptCancel { block() }.fold(
                onSuccess = { successMessage },
                onFailure = {
                    logger.e(it) { "Recipe action failed" }
                    RecipeActionMessage.Failure(it)
                },
            )
            if (message != null) _state.update { it.copy(message = message) }
        }
    }
}

internal data class RecipeActionsState(
    val rating: Double? = null,
    val userId: String? = null,
    val comments: List<GetRecipeCommentResponse> = emptyList(),
    val newComment: String = "",
    val isSubmittingComment: Boolean = false,
    val shoppingLists: List<GetShoppingListsSummaryResponse>? = null,
    val message: RecipeActionMessage? = null,
)

internal sealed interface RecipeActionMessage {
    data object MarkedAsMade : RecipeActionMessage
    data object AddedToShoppingList : RecipeActionMessage
    data object AddedToMealPlan : RecipeActionMessage
    data class Failure(val error: Throwable) : RecipeActionMessage
}

internal sealed interface RecipeActionsEvent {
    data class RatingSelected(val rating: Int) : RecipeActionsEvent
    data object MadeClick : RecipeActionsEvent
    data object ShoppingListClick : RecipeActionsEvent
    data class ShoppingListSelected(val listId: String) : RecipeActionsEvent
    data object ShoppingListDismissed : RecipeActionsEvent
    data class MealPlanSelected(val date: LocalDate, val type: MealPlanEntryType) : RecipeActionsEvent
    data class CommentChanged(val text: String) : RecipeActionsEvent
    data object CommentSubmitted : RecipeActionsEvent
    data class CommentDeleted(val id: String) : RecipeActionsEvent
    data object MessageShown : RecipeActionsEvent
}
