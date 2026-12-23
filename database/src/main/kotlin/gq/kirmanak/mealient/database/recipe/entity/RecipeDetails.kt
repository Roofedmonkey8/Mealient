package gq.kirmanak.mealient.database.recipe.entity

import kotlinx.serialization.Serializable

/**
 * Parts of the recipe which are only displayed and never queried, stored as a single JSON column.
 */
@Serializable
data class RecipeDetails(
    val servings: Double = 0.0,
    val yieldQuantity: Double = 0.0,
    val totalTime: String? = null,
    val prepTime: String? = null,
    val performTime: String? = null,
    val originalUrl: String? = null,
    val categories: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val tools: List<String> = emptyList(),
    val notes: List<RecipeNote> = emptyList(),
    val nutrition: Map<Nutrient, String> = emptyMap(),
    val areCommentsEnabled: Boolean = false,
    val assets: List<RecipeAsset> = emptyList(),
)

@Serializable
data class RecipeAsset(
    val name: String,
    val fileName: String,
)

@Serializable
data class RecipeNote(
    val title: String,
    val text: String,
)

@Serializable
enum class Nutrient {
    CALORIES,
    CARBOHYDRATES,
    CHOLESTEROL,
    FAT,
    FIBER,
    PROTEIN,
    SATURATED_FAT,
    SODIUM,
    SUGAR,
    TRANS_FAT,
    UNSATURATED_FAT,
}
