package gq.kirmanak.mealient.database.recipe.entity

import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * What is needed to display an ingredient with a quantity different from the one in the recipe.
 * Follows the way the server builds the text for the original quantity.
 */
@Serializable
data class IngredientFormat(
    val unit: String? = null,
    val unitPlural: String? = null,
    val food: String? = null,
    val foodPlural: String? = null,
    val useFraction: Boolean = true,
) {

    fun format(quantity: Double?, note: String): String {
        val hasQuantity = quantity != null && quantity > 0
        val isPlural = quantity != null && quantity > 1
        val foodText = when {
            hasQuantity && (unit != null || !isPlural) -> food
            else -> foodPlural ?: food
        }
        return listOfNotNull(
            quantity?.takeIf { hasQuantity }?.let { typesetFraction(formatQuantity(it, useFraction)) },
            (if (isPlural) unitPlural ?: unit else unit)?.takeIf { hasQuantity },
            foodText,
            note,
        ).filter { it.isNotBlank() }.joinToString(" ")
    }
}

private const val SUPERSCRIPT = "⁰¹²³⁴⁵⁶⁷⁸⁹"
private const val SUBSCRIPT = "₀₁₂₃₄₅₆₇₈₉"

/**
 * Turns "1 1/2" into "1 ¹/₂" because that's how the server displays fractions.
 */
private fun typesetFraction(quantity: String): String {
    if ('/' !in quantity) return quantity
    val numerator = quantity.substringBefore('/').substringAfter(' ').map { SUPERSCRIPT[it.digitToInt()] }
    val denominator = quantity.substringAfter('/').map { SUBSCRIPT[it.digitToInt()] }
    val whole = quantity.substringBefore(' ', missingDelimiterValue = "")
    return "$whole ${numerator.joinToString("")}/${denominator.joinToString("")}".trim()
}

private const val MAX_DENOMINATOR = 32
private const val PRECISION = 3

fun formatQuantity(quantity: Double, useFraction: Boolean = true): String {
    val decimal = BigDecimal(quantity).setScale(PRECISION, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()
    if (!useFraction) return decimal

    val whole = floor(quantity).toInt()
    val rest = quantity - whole
    val (numerator, denominator) = (1..MAX_DENOMINATOR)
        .map { (rest * it).roundToInt() to it }
        .minBy { (numerator, denominator) -> abs(rest - numerator.toDouble() / denominator) }
    return when {
        numerator == 0 && whole == 0 -> decimal
        numerator == 0 -> whole.toString()
        numerator == denominator -> (whole + 1).toString()
        whole == 0 -> "$numerator/$denominator"
        else -> "$whole $numerator/$denominator"
    }
}

/**
 * Understands "2", "2.5", "2,5", "1/2" and "1 1/2".
 */
fun parseQuantity(text: String): Double? {
    val parts = text.trim().replace(',', '.').split(Regex("\\s+"))
    if (parts.size > 2) return null
    val numbers = parts.map { part ->
        val fraction = part.split('/')
        when (fraction.size) {
            1 -> part.toDoubleOrNull()
            2 -> {
                val numerator = fraction[0].toDoubleOrNull()
                val denominator = fraction[1].toDoubleOrNull()?.takeUnless { it == 0.0 }
                if (numerator == null || denominator == null) null else numerator / denominator
            }
            else -> null
        } ?: return null
    }
    return numbers.sum().takeIf { it.isFinite() && it >= 0 }
}
