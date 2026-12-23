package gq.kirmanak.mealient.ui.timeline

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavController
import com.ramcosta.composedestinations.annotation.Destination
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.data.recipes.TimelineEvent
import gq.kirmanak.mealient.data.recipes.TimelineRepo
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.common.ActionDialog
import gq.kirmanak.mealient.ui.common.ActionEffect
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.FormField.Text.Kind
import gq.kirmanak.mealient.ui.common.MenuAction
import gq.kirmanak.mealient.ui.common.Row
import gq.kirmanak.mealient.ui.common.RowsScreen
import gq.kirmanak.mealient.ui.common.RowsViewModel
import gq.kirmanak.mealient.ui.common.formatDateTime
import gq.kirmanak.mealient.ui.common.text
import gq.kirmanak.mealient.ui.components.BaseScreenState
import gq.kirmanak.mealient.ui.navArgs
import javax.inject.Inject

/**
 * @param recipeId is null to display events of all recipes
 */
data class TimelineScreenArgs(
    val recipeId: String? = null,
)

@Destination(navArgsDelegate = TimelineScreenArgs::class)
@Composable
internal fun TimelineScreen(
    args: TimelineScreenArgs,
    navController: NavController,
    baseScreenState: BaseScreenState,
    viewModel: TimelineViewModel = hiltViewModel(),
) {
    RowsScreen(
        title = text(R.string.timeline_title),
        viewModel = viewModel,
        navController = navController,
        baseScreenState = baseScreenState.takeIf { args.recipeId == null },
    )
}

@HiltViewModel
internal class TimelineViewModel @Inject constructor(
    private val timelineRepo: TimelineRepo,
    private val recipeRepo: RecipeRepo,
    logger: Logger,
    savedStateHandle: SavedStateHandle,
) : RowsViewModel(logger) {

    private val recipeId = savedStateHandle.navArgs<TimelineScreenArgs>().recipeId

    private var pagesCount = 1

    override suspend fun loadRows(): List<Row> {
        // New events move old ones to other pages, so everything visible has to be loaded again
        val pages = mutableListOf(timelineRepo.getEvents(recipeId, page = 1))
        while (pages.last().hasMore && pages.size < pagesCount) {
            pages += timelineRepo.getEvents(recipeId, page = pages.size + 1)
        }
        val events = pages.flatMap { it.events }.distinctBy { it.id }
        val more = Row.Item(title = text(R.string.timeline_load_more), onClick = ::onLoadMoreClick)
        return events.map { it.toRow() } + listOfNotNull(more.takeIf { pages.last().hasMore })
    }

    private fun onLoadMoreClick() {
        pagesCount++
        refresh()
    }

    private fun TimelineEvent.toRow(): Row {
        val title = if (recipeId == null) recipeName else subject
        val details = listOf(
            formatDateTime(timestamp),
            if (recipeId == null) subject else "",
            message,
        )
        return Row.Item(
            title = text(title),
            subtitle = text(details.filter { it.isNotBlank() }.joinToString("\n")),
            imageUrl = imageUrl,
            onClick = { onEventClick(this) },
        )
    }

    private fun onEventClick(event: TimelineEvent) {
        val actions = listOfNotNull(
            MenuAction(text(R.string.timeline_open_recipe)) { openRecipe(event) }
                .takeIf { recipeId == null && event.recipeSlug != null },
            MenuAction(text(R.string.generic_edit)) { onEditClick(event) }.takeIf { event.isEditable },
            MenuAction(text(R.string.generic_remove)) { onDeleteClick(event) }.takeIf { event.isEditable },
        )
        if (actions.isNotEmpty()) showDialog(ActionDialog.Menu(text(event.subject), actions))
    }

    private fun openRecipe(event: TimelineEvent) = perform {
        val id = recipeRepo.fetchRecipe(event.recipeSlug.orEmpty()).getOrThrow()
        sendEffect(ActionEffect.OpenRecipe(id))
    }

    private fun onEditClick(event: TimelineEvent) = showForm(
        title = text(R.string.generic_edit),
        fields = listOf(FormField.Text("message", text(R.string.recipe_comment_hint), Kind.MULTILINE)),
        values = jsonObjectOf("message" to event.message),
    ) {
        timelineRepo.updateEvent(event, it.string("message").trim())
        refresh()
    }

    private fun onDeleteClick(event: TimelineEvent) = confirm(
        title = text(R.string.generic_remove),
        message = text(R.string.generic_remove_message, event.subject),
    ) {
        timelineRepo.deleteEvent(event.id)
        refresh()
    }
}
