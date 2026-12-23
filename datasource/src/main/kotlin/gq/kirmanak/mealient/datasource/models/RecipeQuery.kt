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
    val foods: List<String> = emptyList(),
    val households: List<String> = emptyList(),
    val requireAll: Boolean = false,
    val sort: RecipeSort = RecipeSort.DEFAULT,
    val filter: String? = null,
)

enum class RecipeSort(internal val orderBy: String?, internal val direction: String) {
    DEFAULT(null, "desc"),
    NAME("name", "asc"),
    NEWEST("created_at", "desc"),
    UPDATED("updated_at", "desc"),
    LAST_MADE("last_made", "desc"),
    RATING("rating", "desc"),
}
