package gq.kirmanak.mealient.ui.recipes.info

import com.google.common.truth.Truth.assertThat
import gq.kirmanak.mealient.database.CAKE_SUGAR_RECIPE_INGREDIENT_ENTITY
import gq.kirmanak.mealient.database.recipe.entity.IngredientFormat
import org.junit.Test

internal class ScaleTest {

    @Test
    fun `when recipe has servings then they change by one`() {
        assertThat(changeScale(4.0, 1.0, isIncrease = true)).isEqualTo(1.25)
        assertThat(changeScale(4.0, 1.0, isIncrease = false)).isEqualTo(0.75)
    }

    @Test
    fun `when recipe has no servings then the multiplier changes by half`() {
        assertThat(changeScale(0.0, 1.0, isIncrease = true)).isEqualTo(1.5)
    }

    @Test
    fun `when it's already the minimum then nothing changes`() {
        assertThat(changeScale(1.0, 1.0, isIncrease = false)).isEqualTo(1.0)
        assertThat(changeScale(0.0, 0.5, isIncrease = false)).isEqualTo(0.5)
    }

    @Test
    fun `when ingredient has a quantity then its text is scaled`() {
        val ingredient = CAKE_SUGAR_RECIPE_INGREDIENT_ENTITY.copy(
            quantity = 1.0, note = "brown", format = IngredientFormat(unit = "cup", unitPlural = "cups", food = "sugar"),
        )
        assertThat(ingredient.scale(2.5).display).isEqualTo("2 ¹/₂ cups sugar brown")
        assertThat(ingredient.scale(1.0)).isEqualTo(ingredient)
    }

    @Test
    fun `when ingredient has no quantity then it stays the same`() {
        val ingredient = CAKE_SUGAR_RECIPE_INGREDIENT_ENTITY.copy(quantity = 0.0, format = IngredientFormat())
        assertThat(ingredient.scale(2.0)).isEqualTo(ingredient)
    }
}
