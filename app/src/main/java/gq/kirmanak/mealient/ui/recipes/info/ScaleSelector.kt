package gq.kirmanak.mealient.ui.recipes.info

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.database.recipe.entity.RecipeIngredientEntity
import gq.kirmanak.mealient.database.recipe.entity.formatQuantity
import gq.kirmanak.mealient.ui.Dimens

/**
 * Changes the number of servings or the multiplier if the recipe doesn't have servings.
 */
@Composable
internal fun ScaleSelector(
    servings: Double,
    scale: Double,
    onScaleChange: (Double) -> Unit,
) {
    Row(
        modifier = Modifier.padding(horizontal = Dimens.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val smaller = changeScale(servings, scale, isIncrease = false)
        IconButton(onClick = { onScaleChange(smaller) }, enabled = smaller < scale) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = stringResource(id = R.string.recipe_scale_decrease),
            )
        }
        Text(
            text = if (servings > 0) {
                stringResource(id = R.string.recipe_scale_servings, formatQuantity(servings * scale))
            } else {
                stringResource(id = R.string.recipe_scale_multiplier, formatQuantity(scale))
            },
        )
        IconButton(onClick = { onScaleChange(changeScale(servings, scale, isIncrease = true)) }) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(id = R.string.recipe_scale_increase),
            )
        }
        if (scale != 1.0) {
            TextButton(onClick = { onScaleChange(1.0) }) {
                Text(text = stringResource(id = R.string.recipe_scale_reset))
            }
        }
    }
}

private const val MULTIPLIER_STEP = 0.5

internal fun changeScale(servings: Double, scale: Double, isIncrease: Boolean): Double {
    val total = if (servings > 0) servings * scale else scale
    val step = if (servings > 0) 1.0 else MULTIPLIER_STEP
    val newTotal = if (isIncrease) total + step else total - step
    return when {
        newTotal < step -> scale
        servings > 0 -> newTotal / servings
        else -> newTotal
    }
}

/**
 * Only ingredients with a quantity can be scaled, others stay as they are in the recipe.
 */
internal fun RecipeIngredientEntity.scale(scale: Double): RecipeIngredientEntity {
    val originalQuantity = quantity
    val format = format
    if (scale == 1.0 || originalQuantity == null || originalQuantity <= 0 || format == null) return this
    val newQuantity = originalQuantity * scale
    return copy(quantity = newQuantity, display = format.format(newQuantity, note))
}
