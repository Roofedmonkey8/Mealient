package gq.kirmanak.mealient.database.recipe

import com.google.common.truth.Truth.assertThat
import gq.kirmanak.mealient.database.recipe.entity.IngredientFormat
import gq.kirmanak.mealient.database.recipe.entity.formatQuantity
import gq.kirmanak.mealient.database.recipe.entity.parseQuantity
import org.junit.Test

class IngredientFormatTest {

    @Test
    fun `when quantity is formatted then common fractions are readable`() {
        val quantities = listOf(0.5, 1.5, 0.333, 0.6667, 2.0, 10.25, 0.999)
        assertThat(quantities.map { formatQuantity(it) })
            .isEqualTo(listOf("1/2", "1 1/2", "1/3", "2/3", "2", "10 1/4", "1"))
    }

    @Test
    fun `when fractions are disabled then quantity is decimal`() {
        assertThat(formatQuantity(1.5, useFraction = false)).isEqualTo("1.5")
        assertThat(formatQuantity(100.0, useFraction = false)).isEqualTo("100")
    }

    @Test
    fun `when quantity is typed in then all usual forms are accepted`() {
        assertThat(listOf("2", " 2.5 ", "2,5", "1/2", "1 1/2").map { parseQuantity(it) })
            .isEqualTo(listOf(2.0, 2.5, 2.5, 0.5, 1.5))
    }

    @Test
    fun `when quantity isn't a number then it's rejected`() {
        assertThat(listOf("", "two", "1/0", "1/2/3", "1 2 3", "-1", "NaN").mapNotNull { parseQuantity(it) })
            .isEmpty()
    }

    @Test
    fun `when there is more than one then plural forms are used`() {
        val format = IngredientFormat(unit = "cup", unitPlural = "cups", food = "onion", foodPlural = "onions")
        assertThat(format.format(2.0, "chopped")).isEqualTo("2 cups onion chopped")
        assertThat(format.copy(unit = null, unitPlural = null).format(2.0, "")).isEqualTo("2 onions")
        assertThat(format.format(1.0, "")).isEqualTo("1 cup onion")
    }

    @Test
    fun `when quantity is a fraction then it's typeset like on the server`() {
        val format = IngredientFormat(unit = "cup", food = "milk")
        assertThat(format.format(0.5, "")).isEqualTo("¹/₂ cup milk")
        assertThat(format.format(1.3125, "")).isEqualTo("1 ⁵/₁₆ cup milk")
        assertThat(format.copy(useFraction = false).format(1.5, "")).isEqualTo("1.5 cup milk")
    }

    @Test
    fun `when there is no quantity then unit isn't displayed`() {
        assertThat(IngredientFormat(unit = "cup", food = "salt").format(null, "to taste"))
            .isEqualTo("salt to taste")
    }
}
