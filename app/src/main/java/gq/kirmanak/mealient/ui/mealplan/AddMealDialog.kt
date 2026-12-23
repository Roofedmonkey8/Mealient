package gq.kirmanak.mealient.ui.mealplan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.ui.Dimens

/**
 * The text is used to search for a recipe, but it can also be saved as a note.
 */
@Composable
internal fun AddMealDialog(
    newEntry: NewMealPlanEntry,
    onEvent: (MealPlanEvent) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onEvent(MealPlanEvent.AddDismiss) },
        title = { Text(text = stringResource(id = R.string.meal_plan_add_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.Small)) {
                MealTypeSelector(
                    selected = newEntry.type,
                    onSelected = { onEvent(MealPlanEvent.TypeSelected(it)) },
                )

                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = newEntry.text,
                    onValueChange = { onEvent(MealPlanEvent.TextChanged(it)) },
                    label = { Text(text = stringResource(id = R.string.meal_plan_add_hint)) },
                    singleLine = true,
                )

                LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                    items(items = newEntry.recipes, key = { it.remoteId }) { recipe ->
                        Text(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEvent(MealPlanEvent.AddRecipe(recipe.remoteId)) }
                                .padding(vertical = Dimens.Intermediate),
                            text = recipe.name,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onEvent(MealPlanEvent.AddNote) },
                enabled = newEntry.text.isNotBlank(),
            ) {
                Text(text = stringResource(id = R.string.meal_plan_add_note))
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(MealPlanEvent.AddRandom) }) {
                Text(text = stringResource(id = R.string.meal_plan_add_random))
            }
        },
    )
}
