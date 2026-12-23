package gq.kirmanak.mealient.ui.recipes.edit

import com.google.common.truth.Truth.assertThat
import gq.kirmanak.mealient.datasource.api.at
import gq.kirmanak.mealient.datasource.api.children
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.api.with
import gq.kirmanak.mealient.datasource.models.OrganizerType
import gq.kirmanak.mealient.ui.common.toJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Test

internal class RecipeFormTest {

    private val recipe = Json.parseToJsonElement(
        """{
        "id": "1", "name": "Cake", "recipeServings": 4, "recipeYieldQuantity": 0, "totalTimeSeconds": 5400,
        "tags": [{"id": "t1", "name": "Sweet", "slug": "sweet"}],
        "settings": {"public": true, "unknown": 1},
        "recipeIngredient": [
            {"referenceId": "a", "quantity": 0.123456, "unit": {"id": "u", "name": "cup"},
             "food": {"id": "f", "name": "flour"}, "note": "sifted", "display": "text", "extra": "kept"},
            {"referenceId": "b", "quantity": 0, "note": "salt", "display": "salt"}
        ],
        "recipeInstructions": [
            {"id": "s", "text": "Mix", "title": "", "summary": "Kept", "ingredientReferences": [{"referenceId": "a"}]}
        ]
        }"""
    ).jsonObject

    private val subject = RecipeForm(recipe)
    private val form = subject.initial

    private fun patch(form: JsonObject, catalog: RecipeForm.Catalog = RecipeForm.Catalog()) =
        subject.toPatch(form, catalog)

    private fun JsonObject.edit(list: String, index: Int, key: String, value: String) = with(
        list,
        JsonArray(
            children(list).mapIndexed { i, item -> if (i == index) item.with(key, JsonPrimitive(value)) else item }
        ),
    )

    @Test
    fun `when nothing is changed then patch is empty`() {
        assertThat(patch(form)).isEmpty()
    }

    @Test
    fun `when a field is changed then only it is sent`() {
        val patch = patch(form.with("name", JsonPrimitive(" Pie ")))
        assertThat(patch).containsExactly("name", JsonPrimitive("Pie"))
    }

    @Test
    fun `when time is edited then it is sent in seconds`() {
        assertThat(form.string("totalMinutes")).isEqualTo("90")
        val patch = patch(form.with("totalMinutes", JsonPrimitive("45")))
        assertThat(patch).containsExactly("totalTimeSeconds", JsonPrimitive(2700L))
    }

    @Test
    fun `when time is cleared then it is removed`() {
        assertThat(patch(form.with("totalMinutes", JsonPrimitive("")))["totalTimeSeconds"]).isEqualTo(JsonNull)
    }

    @Test
    fun `when note is edited then other parts of the ingredient are kept`() {
        val ingredients = patch(form.edit("recipeIngredient", 0, "note", "fine")).children("recipeIngredient")
        assertThat(ingredients).hasSize(2)
        assertThat(ingredients[0].string("note")).isEqualTo("fine")
        assertThat(ingredients[0].at("quantity")).isEqualTo(JsonPrimitive(0.123456))
        assertThat(ingredients[0].string("unit.id")).isEqualTo("u")
        assertThat(ingredients[0].string("extra")).isEqualTo("kept")
        // Otherwise the server keeps the outdated text
        assertThat(ingredients[0]).doesNotContainKey("display")
    }

    @Test
    fun `when food is known then it's reused regardless of case`() {
        val salt = Json.parseToJsonElement("""{"id": "salt", "name": "Salt"}""").jsonObject
        val catalog = RecipeForm.Catalog(foods = listOf(salt))
        val ingredients = patch(form.edit("recipeIngredient", 1, "food", "salt "), catalog)
        assertThat(ingredients.children("recipeIngredient")[1].at("food")).isEqualTo(salt)
    }

    @Test
    fun `when food is unknown then only its name is sent`() {
        val ingredients = patch(form.edit("recipeIngredient", 1, "food", "pepper"))
        assertThat(ingredients.children("recipeIngredient")[1].at("food"))
            .isEqualTo(JsonObject(mapOf("name" to JsonPrimitive("pepper"))))
    }

    @Test
    fun `when tags are changed then existing ones keep their ids`() {
        val vegan = Json.parseToJsonElement("""{"id": "t2", "name": "Vegan"}""").jsonObject
        val catalog = RecipeForm.Catalog(organizers = mapOf(OrganizerType.TAG to listOf(vegan)))
        val tags = patch(form.with("tags", listOf("Sweet", "Vegan", "New").toJson()), catalog).children("tags")
        assertThat(tags.map { it.string("id") }).containsExactly("t1", "t2", "").inOrder()
    }

    @Test
    fun `when step is edited then its references and other data are kept`() {
        val step = patch(form.edit("recipeInstructions", 0, "text", "Mix well")).children("recipeInstructions").single()
        assertThat(step.string("text")).isEqualTo("Mix well")
        assertThat(step.string("summary")).isEqualTo("Kept")
        assertThat(step.children("ingredientReferences").single().string("referenceId")).isEqualTo("a")
    }

    @Test
    fun `when a number is invalid then it's found`() {
        assertThat(RecipeForm.findInvalidNumber(form)).isNull()
        assertThat(RecipeForm.findInvalidNumber(form.edit("recipeIngredient", 1, "quantity", "some"))).isEqualTo("some")
    }
}
