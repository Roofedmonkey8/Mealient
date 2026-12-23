package gq.kirmanak.mealient.ui.mealplan

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.datasource.models.MealPlanEntryType
import gq.kirmanak.mealient.ui.Dimens

@get:StringRes
internal val MealPlanEntryType.nameRes: Int
    get() = when (this) {
        MealPlanEntryType.BREAKFAST -> R.string.meal_type_breakfast
        MealPlanEntryType.LUNCH -> R.string.meal_type_lunch
        MealPlanEntryType.DINNER -> R.string.meal_type_dinner
        MealPlanEntryType.SIDE -> R.string.meal_type_side
        MealPlanEntryType.SNACK -> R.string.meal_type_snack
        MealPlanEntryType.DRINK -> R.string.meal_type_drink
        MealPlanEntryType.DESSERT -> R.string.meal_type_dessert
    }

@Composable
internal fun MealTypeSelector(
    selected: MealPlanEntryType,
    onSelected: (MealPlanEntryType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Small),
    ) {
        MealPlanEntryType.entries.forEach { type ->
            FilterChip(
                selected = type == selected,
                onClick = { onSelected(type) },
                label = { Text(text = stringResource(id = type.nameRes)) },
            )
        }
    }
}
