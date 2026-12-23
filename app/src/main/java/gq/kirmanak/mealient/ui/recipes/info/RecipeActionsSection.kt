package gq.kirmanak.mealient.ui.recipes.info

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.datasource.models.GetShoppingListsSummaryResponse
import gq.kirmanak.mealient.datasource.models.MealPlanEntryType
import gq.kirmanak.mealient.ui.Dimens
import gq.kirmanak.mealient.ui.mealplan.MealTypeSelector
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

private const val MAX_RATING = 5

@Composable
internal fun RecipeActionsSection(
    state: RecipeActionsState,
    scale: Double,
    onEvent: (RecipeActionsEvent) -> Unit,
    onMadeClick: () -> Unit,
) {
    var isMealPlanDialogVisible by rememberSaveable { mutableStateOf(false) }

    if (isMealPlanDialogVisible) {
        AddToMealPlanDialog(
            onDismiss = { isMealPlanDialogVisible = false },
            onConfirm = { date, type ->
                isMealPlanDialogVisible = false
                onEvent(RecipeActionsEvent.MealPlanSelected(date, type))
            },
        )
    }

    state.shoppingLists?.let { lists ->
        ShoppingListDialog(lists = lists, scale = scale, onEvent = onEvent)
    }

    Column {
        RatingRow(rating = state.rating, onEvent = onEvent)

        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Dimens.Small),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Small),
        ) {
            ActionChip(
                icon = Icons.Default.AddShoppingCart,
                text = stringResource(id = R.string.recipe_action_shopping_list),
                onClick = { onEvent(RecipeActionsEvent.ShoppingListClick) },
            )
            ActionChip(
                icon = Icons.Default.CalendarMonth,
                text = stringResource(id = R.string.recipe_action_meal_plan),
                onClick = { isMealPlanDialogVisible = true },
            )
            ActionChip(
                icon = Icons.Default.Check,
                text = stringResource(id = R.string.recipe_action_made),
                onClick = onMadeClick,
            )
        }
    }
}

@Composable
private fun ActionChip(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
) {
    AssistChip(
        onClick = onClick,
        label = { Text(text = text) },
        leadingIcon = { Icon(imageVector = icon, contentDescription = null) },
    )
}

@Composable
private fun RatingRow(
    rating: Double?,
    onEvent: (RecipeActionsEvent) -> Unit,
) {
    Row {
        for (star in 1..MAX_RATING) {
            IconButton(onClick = { onEvent(RecipeActionsEvent.RatingSelected(star)) }) {
                Icon(
                    imageVector = if (star <= (rating ?: 0.0)) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = stringResource(id = R.string.recipe_action_rate, star, MAX_RATING),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ShoppingListDialog(
    lists: List<GetShoppingListsSummaryResponse>,
    scale: Double,
    onEvent: (RecipeActionsEvent) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onEvent(RecipeActionsEvent.ShoppingListDismissed) },
        title = { Text(text = stringResource(id = R.string.recipe_action_shopping_list)) },
        text = {
            if (lists.isEmpty()) {
                Text(text = stringResource(id = R.string.recipe_action_no_shopping_lists))
            }
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                items(items = lists, key = { it.id }) { list ->
                    Text(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEvent(RecipeActionsEvent.ShoppingListSelected(list.id, scale)) }
                            .padding(vertical = Dimens.Intermediate),
                        text = list.name.orEmpty(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onEvent(RecipeActionsEvent.ShoppingListDismissed) }) {
                Text(text = stringResource(id = R.string.generic_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToMealPlanDialog(
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, MealPlanEntryType) -> Unit,
) {
    var type by rememberSaveable { mutableStateOf(MealPlanEntryType.DINNER) }
    // The date picker works with the start of the day in UTC
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = Clock.System.todayIn(TimeZone.currentSystemDefault())
            .atStartOfDayIn(TimeZone.UTC)
            .toEpochMilliseconds(),
    )
    val selectedMillis = datePickerState.selectedDateMillis

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = selectedMillis != null,
                onClick = {
                    if (selectedMillis != null) {
                        val date = Instant.fromEpochMilliseconds(selectedMillis)
                            .toLocalDateTime(TimeZone.UTC)
                            .date
                        onConfirm(date, type)
                    }
                },
            ) {
                Text(text = stringResource(id = R.string.recipe_action_meal_plan_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = R.string.generic_cancel))
            }
        },
    ) {
        DatePicker(
            modifier = Modifier.weight(1f, fill = false),
            state = datePickerState,
            showModeToggle = false,
        )
        MealTypeSelector(
            modifier = Modifier.padding(horizontal = Dimens.Medium),
            selected = type,
            onSelected = { type = it },
        )
    }
}
