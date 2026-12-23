package gq.kirmanak.mealient.ui.mealplan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.navigate
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.datasource.models.GetMealPlanResponse
import gq.kirmanak.mealient.datasource.models.MealPlanEntryType
import gq.kirmanak.mealient.shopping_lists.ui.composables.getErrorMessage
import gq.kirmanak.mealient.ui.AppTheme
import gq.kirmanak.mealient.ui.Dimens
import gq.kirmanak.mealient.ui.components.BaseScreenState
import gq.kirmanak.mealient.ui.components.BaseScreenWithNavigation
import gq.kirmanak.mealient.ui.components.LazyColumnWithLoadingState
import gq.kirmanak.mealient.ui.components.previewBaseScreenState
import gq.kirmanak.mealient.ui.destinations.RecipeScreenDestination
import gq.kirmanak.mealient.ui.preview.ColorSchemePreview
import gq.kirmanak.mealient.ui.util.LoadingStateWithData
import gq.kirmanak.mealient.ui.util.error
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.toJavaLocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Destination
@Composable
internal fun MealPlanScreen(
    navController: NavController,
    baseScreenState: BaseScreenState,
    viewModel: MealPlanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state.recipeIdToOpen) {
        state.recipeIdToOpen?.let {
            navController.navigate(RecipeScreenDestination(it))
            viewModel.onEvent(MealPlanEvent.RecipeOpened)
        }
    }

    MealPlanScreen(
        state = state,
        baseScreenState = baseScreenState,
        onEvent = viewModel::onEvent,
    )
}

@Composable
internal fun MealPlanScreen(
    state: MealPlanState,
    baseScreenState: BaseScreenState,
    onEvent: (MealPlanEvent) -> Unit,
) {
    state.newEntry?.let { newEntry ->
        AddMealDialog(newEntry = newEntry, onEvent = onEvent)
    }

    BaseScreenWithNavigation(
        baseScreenState = baseScreenState,
    ) { modifier ->
        Column(modifier = modifier) {
            WeekSelector(weekStart = state.weekStart, onEvent = onEvent)

            LazyColumnWithLoadingState(
                loadingState = state.days,
                emptyListError = state.days.error?.let { getErrorMessage(it) }.orEmpty(),
                retryButtonText = stringResource(id = R.string.generic_try_again),
                snackbarText = state.errorToShow?.let { getErrorMessage(it) },
                onSnackbarShown = { onEvent(MealPlanEvent.ErrorShown) },
                onRefresh = { onEvent(MealPlanEvent.Refresh) },
            ) { days ->
                items(items = days, key = { it.date?.toString() ?: "week" }) { day ->
                    MealPlanDayCard(day = day, onEvent = onEvent)
                }
            }
        }
    }
}

@Composable
private fun WeekSelector(
    weekStart: LocalDate,
    onEvent: (MealPlanEvent) -> Unit,
) {
    val formatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onEvent(MealPlanEvent.PreviousWeek) }) {
            Icon(
                imageVector = Icons.AutoMirrored.Default.KeyboardArrowLeft,
                contentDescription = stringResource(id = R.string.meal_plan_previous_week),
            )
        }

        TextButton(
            modifier = Modifier.weight(1f),
            onClick = { onEvent(MealPlanEvent.CurrentWeek) },
        ) {
            val weekEnd = weekStart.plus(6, DateTimeUnit.DAY)
            Text(
                text = stringResource(
                    id = R.string.meal_plan_week_range,
                    formatter.format(weekStart.toJavaLocalDate()),
                    formatter.format(weekEnd.toJavaLocalDate()),
                ),
            )
        }

        IconButton(onClick = { onEvent(MealPlanEvent.NextWeek) }) {
            Icon(
                imageVector = Icons.AutoMirrored.Default.KeyboardArrowRight,
                contentDescription = stringResource(id = R.string.meal_plan_next_week),
            )
        }
    }
}

@Composable
private fun MealPlanDayCard(
    day: MealPlanDay,
    onEvent: (MealPlanEvent) -> Unit,
) {
    val formatter = remember { DateTimeFormatter.ofPattern("EEEE, d MMMM") }
    val title = day.date
        ?.let { formatter.format(it.toJavaLocalDate()) }
        ?: stringResource(id = R.string.meal_plan_whole_week)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.Medium, vertical = Dimens.Small),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                modifier = Modifier
                    .weight(1f)
                    .padding(Dimens.Medium),
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )

            if (day.date != null) {
                IconButton(onClick = { onEvent(MealPlanEvent.AddClick(day.date)) }) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(id = R.string.meal_plan_add_to_day, title),
                    )
                }
            }
        }

        day.entries.forEach { entry ->
            MealPlanEntry(entry = entry, onEvent = onEvent)
        }
    }
}

@Composable
private fun MealPlanEntry(
    entry: GetMealPlanResponse,
    onEvent: (MealPlanEvent) -> Unit,
) {
    val recipe = entry.recipe
    val name = recipe?.name ?: entry.title
    val clickModifier = if (recipe == null) {
        Modifier
    } else {
        Modifier.clickable { onEvent(MealPlanEvent.RecipeClick(recipe.slug)) }
    }
    Row(
        modifier = clickModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = Dimens.Medium, vertical = Dimens.Small),
        ) {
            Text(
                text = stringResource(id = entry.entryType.nameRes),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(text = name, style = MaterialTheme.typography.bodyLarge)
            if (entry.text.isNotBlank()) {
                Text(text = entry.text, style = MaterialTheme.typography.bodyMedium)
            }
        }

        IconButton(onClick = { onEvent(MealPlanEvent.Delete(entry.id)) }) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = stringResource(id = R.string.meal_plan_delete_entry, name),
            )
        }
    }
}

@ColorSchemePreview
@Composable
private fun MealPlanScreenPreview() {
    val monday = LocalDate(2024, 9, 2)
    AppTheme {
        MealPlanScreen(
            state = MealPlanState(
                weekStart = monday,
                days = LoadingStateWithData.Success(
                    listOf(
                        MealPlanDay(
                            date = monday,
                            entries = listOf(
                                GetMealPlanResponse(1, monday, entryType = MealPlanEntryType.LUNCH, title = "Leftovers"),
                            ),
                        ),
                    )
                ),
            ),
            baseScreenState = previewBaseScreenState(),
            onEvent = {},
        )
    }
}
