package gq.kirmanak.mealient.datasource.models

/**
 * Server-side recipe search and filters. Empty values are not sent.
 */
data class RecipeQuery(
    val search: String? = null,
    val cookbook: String? = null,
    val categories: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val tools: List<String> = emptyList(),
)
