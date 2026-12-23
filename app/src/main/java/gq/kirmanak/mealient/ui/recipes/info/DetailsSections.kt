package gq.kirmanak.mealient.ui.recipes.info

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.database.recipe.entity.Nutrient
import gq.kirmanak.mealient.database.recipe.entity.RecipeAsset
import gq.kirmanak.mealient.database.recipe.entity.RecipeDetails
import gq.kirmanak.mealient.database.recipe.entity.RecipeNote
import gq.kirmanak.mealient.datasource.models.GetRecipeCommentResponse
import gq.kirmanak.mealient.ui.Dimens
import java.text.NumberFormat

@Composable
internal fun OverviewSection(
    details: RecipeDetails,
    recipeYield: String,
) {
    val numberFormat = NumberFormat.getNumberInstance()
    val yieldText = listOfNotNull(
        details.yieldQuantity.takeIf { it > 0 }?.let { numberFormat.format(it) },
        recipeYield.takeIf { it.isNotBlank() },
    ).joinToString(" ")
    val rows = listOf(
        R.string.recipe_servings to details.servings.takeIf { it > 0 }?.let { numberFormat.format(it) },
        R.string.recipe_yield to yieldText,
        R.string.recipe_total_time to details.totalTime,
        R.string.recipe_prep_time to details.prepTime,
        R.string.recipe_perform_time to details.performTime,
        R.string.recipe_categories to details.categories.joinToString(),
        R.string.recipe_tags to details.tags.joinToString(),
        R.string.recipe_tools to details.tools.joinToString(),
    ).filterNot { it.second.isNullOrBlank() }

    Column(modifier = Modifier.padding(horizontal = Dimens.Small)) {
        rows.forEach { (name, value) -> LabeledValue(name = name, value = value.orEmpty()) }

        // The URL comes from the server and may be anything, only web pages can be opened
        val url = details.originalUrl
        if (url != null && (url.startsWith("https://") || url.startsWith("http://"))) {
            val uriHandler = LocalUriHandler.current
            TextButton(onClick = { runCatching { uriHandler.openUri(url) } }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Default.OpenInNew,
                    contentDescription = null,
                )
                Text(
                    modifier = Modifier.padding(start = Dimens.Small),
                    text = stringResource(id = R.string.recipe_original_url),
                )
            }
        }
    }
}

@Composable
private fun LabeledValue(@StringRes name: Int, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Small),
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(id = name),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            modifier = Modifier.weight(2f),
            text = value,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun CardSection(
    @StringRes title: Int,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.Small)) {
        Text(
            modifier = Modifier.padding(horizontal = Dimens.Large),
            text = stringResource(id = title),
            style = MaterialTheme.typography.titleLarge,
        )
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.Small),
        ) {
            Column(
                modifier = Modifier.padding(Dimens.Medium),
                verticalArrangement = Arrangement.spacedBy(Dimens.Small),
            ) {
                content()
            }
        }
    }
}

@Composable
internal fun NotesSection(notes: List<RecipeNote>) {
    CardSection(title = R.string.recipe_notes) {
        notes.forEach { note ->
            if (note.title.isNotBlank()) {
                Text(text = note.title, style = MaterialTheme.typography.titleMedium)
            }
            Text(text = note.text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
internal fun NutritionSection(nutrition: Map<Nutrient, String>) {
    CardSection(title = R.string.recipe_nutrition) {
        nutrition.forEach { (nutrient, value) ->
            LabeledValue(name = nutrient.nameRes, value = value)
        }
    }
}

@Composable
internal fun AssetsSection(
    assets: List<RecipeAsset>,
    onAssetClick: (RecipeAsset) -> Unit,
) {
    CardSection(title = R.string.recipe_assets) {
        assets.forEach { asset ->
            TextButton(onClick = { onAssetClick(asset) }) {
                Icon(imageVector = Icons.Default.AttachFile, contentDescription = null)
                Text(text = asset.name)
            }
        }
    }
}

@get:StringRes
private val Nutrient.nameRes: Int
    get() = when (this) {
        Nutrient.CALORIES -> R.string.nutrient_calories
        Nutrient.CARBOHYDRATES -> R.string.nutrient_carbohydrates
        Nutrient.CHOLESTEROL -> R.string.nutrient_cholesterol
        Nutrient.FAT -> R.string.nutrient_fat
        Nutrient.FIBER -> R.string.nutrient_fiber
        Nutrient.PROTEIN -> R.string.nutrient_protein
        Nutrient.SATURATED_FAT -> R.string.nutrient_saturated_fat
        Nutrient.SODIUM -> R.string.nutrient_sodium
        Nutrient.SUGAR -> R.string.nutrient_sugar
        Nutrient.TRANS_FAT -> R.string.nutrient_trans_fat
        Nutrient.UNSATURATED_FAT -> R.string.nutrient_unsaturated_fat
    }

@Composable
internal fun CommentsSection(
    state: RecipeActionsState,
    onEvent: (RecipeActionsEvent) -> Unit,
) {
    CardSection(title = R.string.recipe_comments) {
        state.comments.forEach { comment ->
            Comment(
                comment = comment,
                isOwn = comment.userId == state.userId,
                onDelete = { onEvent(RecipeActionsEvent.CommentDeleted(comment.id)) },
            )
        }

        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.newComment,
            onValueChange = { onEvent(RecipeActionsEvent.CommentChanged(it)) },
            label = { Text(text = stringResource(id = R.string.recipe_comment_hint)) },
            trailingIcon = {
                IconButton(
                    onClick = { onEvent(RecipeActionsEvent.CommentSubmitted) },
                    enabled = state.newComment.isNotBlank() && !state.isSubmittingComment,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Default.Send,
                        contentDescription = stringResource(id = R.string.recipe_comment_send),
                    )
                }
            },
        )
    }
}

@Composable
private fun Comment(
    comment: GetRecipeCommentResponse,
    isOwn: Boolean,
    onDelete: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = comment.user.fullName ?: comment.user.username.orEmpty(),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(text = comment.text, style = MaterialTheme.typography.bodyLarge)
        }

        if (isOwn) {
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(id = R.string.recipe_comment_delete),
                )
            }
        }
    }
}
