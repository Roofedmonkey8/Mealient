package gq.kirmanak.mealient.ui.recipes.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.recipes.edit.RecipeEditRepo
import gq.kirmanak.mealient.datasource.api.children
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.api.with
import gq.kirmanak.mealient.datasource.models.OrganizerType
import gq.kirmanak.mealient.datasource.runCatchingExceptCancel
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.common.ActionEffect
import gq.kirmanak.mealient.ui.common.ActionsViewModel
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.FormField.Text.Kind
import gq.kirmanak.mealient.ui.common.UiText
import gq.kirmanak.mealient.ui.common.text
import gq.kirmanak.mealient.ui.common.toUiText
import gq.kirmanak.mealient.ui.navArgs
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

@HiltViewModel
internal class RecipeEditViewModel @Inject constructor(
    private val repo: RecipeEditRepo,
    logger: Logger,
    savedStateHandle: SavedStateHandle,
) : ActionsViewModel(logger) {

    private val recipeId = savedStateHandle.navArgs<RecipeEditScreenArgs>().recipeId

    private val _state = MutableStateFlow(RecipeEditState())
    val state: StateFlow<RecipeEditState> = _state.asStateFlow()

    private var recipeForm: RecipeForm? = null

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(error = null) }
        viewModelScope.launch {
            runCatchingExceptCancel {
                coroutineScope {
                    val foods = async { repo.getFoods() }
                    val units = async { repo.getUnits() }
                    val organizers = OrganizerType.entries.map { async { it to repo.getOrganizers(it) } }
                    val recipe = RecipeForm(repo.getRecipe(recipeId))
                    recipeForm = recipe
                    val catalog = RecipeForm.Catalog(foods.await(), units.await(), organizers.awaitAll().toMap())
                    _state.update { it.copy(form = recipe.initial, catalog = catalog) }
                }
            }.onFailure { error ->
                logger.e(error) { "Can't load the recipe" }
                _state.update { it.copy(error = error.toUiText()) }
            }
        }
    }

    fun onFormChange(form: JsonObject) = _state.update { it.copy(form = form) }

    fun onBack() {
        if (_state.value.form == recipeForm?.initial) {
            sendEffect(ActionEffect.GoBack)
        } else {
            confirm(text(R.string.recipe_edit_discard_title), text(R.string.recipe_edit_discard_message)) {
                sendEffect(ActionEffect.GoBack)
            }
        }
    }

    fun onSave() {
        val form = _state.value.form ?: return
        val recipe = recipeForm ?: return
        val invalidNumber = RecipeForm.findInvalidNumber(form)
        when {
            form.string(RecipeForm.FIELD_NAME).isBlank() ->
                showMessage(text(R.string.fragment_add_recipe_name_error))

            invalidNumber != null -> showMessage(text(R.string.recipe_edit_invalid_number, invalidNumber))

            else -> perform {
                val patch = recipe.toPatch(form, _state.value.catalog)
                if (patch.isNotEmpty()) repo.updateRecipe(recipeId, patch)
                sendEffect(ActionEffect.GoBack)
            }
        }
    }

    /**
     * Imported recipes often have ingredients without a quantity, which can't be scaled.
     */
    fun onParseIngredients() {
        val ingredients = items(RecipeForm.FIELD_INGREDIENTS).filter { it.isPlainText }
        if (ingredients.isEmpty()) {
            showMessage(text(R.string.recipe_edit_nothing_to_parse))
            return
        }
        perform(text(R.string.recipe_edit_parsed)) {
            val parsed = repo.parseIngredients(ingredients.map { it.string("note") })
            val parsedById = ingredients.map { it.string(RecipeForm.FIELD_REFERENCE_ID) }.zip(parsed).toMap()
            updateItems(RecipeForm.FIELD_INGREDIENTS) { items ->
                items.map { item ->
                    val result = parsedById[item.string(RecipeForm.FIELD_REFERENCE_ID)] ?: return@map item
                    val form = RecipeForm.ingredientToForm(result)
                    JsonObject(item + PARSED_FIELDS.associateWith { form.getValue(it) })
                }
            }
        }
    }

    private val JsonObject.isPlainText: Boolean
        get() = string("note").isNotBlank() &&
                listOf("quantity", "unit", "food", "recipe").all { string(it).isEmpty() }

    fun onMove(list: String, from: Int, to: Int) = updateItems(list) { items ->
        if (to !in items.indices) items
        else items.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun onDelete(list: String, index: Int) = updateItems(list) { items -> items.filterIndexed { i, _ -> i != index } }

    /**
     * @param index is null for a new item
     */
    fun onEditItem(list: String, index: Int?) {
        val item = index?.let { items(list).getOrNull(it) }
        when (list) {
            RecipeForm.FIELD_INGREDIENTS -> showItemForm(
                title = text(R.string.recipe_edit_ingredient),
                fields = ingredientFields(),
                list = list,
                index = index,
                values = item ?: RecipeForm.newIngredient(),
            )

            RecipeForm.FIELD_STEPS -> showItemForm(
                title = text(R.string.recipe_edit_step),
                fields = stepFields(),
                list = list,
                index = index,
                values = item ?: RecipeForm.newStep(),
            )

            else -> showItemForm(
                title = text(R.string.recipe_edit_note),
                fields = listOf(
                    FormField.Text("title", text(R.string.recipe_edit_note_title)),
                    FormField.Text("text", text(R.string.recipe_edit_note), Kind.MULTILINE),
                ),
                list = list,
                index = index,
                values = item ?: RecipeForm.newNote(),
            )
        }
    }

    private fun showItemForm(
        title: UiText,
        fields: List<FormField>,
        list: String,
        index: Int?,
        values: JsonObject,
    ) = showForm(title, fields, values) { result ->
        updateItems(list) { items ->
            if (index == null) items + result
            else items.mapIndexed { i, item -> if (i == index) result else item }
        }
    }

    private fun ingredientFields(): List<FormField> {
        val catalog = _state.value.catalog
        return listOf(
            FormField.Text(
                key = "quantity",
                label = text(R.string.recipe_edit_quantity),
                hint = text(R.string.recipe_edit_quantity_hint),
            ),
            FormField.Text(
                key = "unit",
                label = text(R.string.recipe_edit_unit),
                suggestions = catalog.units.map { it.string("name") },
            ),
            FormField.Text(
                key = "food",
                label = text(R.string.recipe_edit_food),
                suggestions = catalog.foods.map { it.string("name") },
            ),
            FormField.Text("note", text(R.string.recipe_edit_note)),
            FormField.Text("title", text(R.string.recipe_edit_section_title)),
        )
    }

    private fun stepFields(): List<FormField> = listOf(
        FormField.Text("text", text(R.string.fragment_add_recipe_instruction_hint), Kind.MULTILINE),
        FormField.Text("title", text(R.string.recipe_edit_section_title)),
        FormField.MultiChoice(
            key = "ingredients",
            label = text(R.string.recipe_edit_step_ingredients),
            options = items(RecipeForm.FIELD_INGREDIENTS).map {
                FormField.Option(
                    value = it.string(RecipeForm.FIELD_REFERENCE_ID),
                    label = text(RecipeForm.describeIngredient(it)),
                )
            },
        ),
    )

    private fun items(list: String): List<JsonObject> = _state.value.form?.children(list).orEmpty()

    private fun updateItems(list: String, block: (List<JsonObject>) -> List<JsonObject>) = _state.update {
        it.copy(form = it.form?.with(list, JsonArray(block(it.form.children(list)))))
    }

    companion object {
        private val PARSED_FIELDS = listOf("quantity", "unit", "food", "note")
    }
}

internal data class RecipeEditState(
    val form: JsonObject? = null,
    val catalog: RecipeForm.Catalog = RecipeForm.Catalog(),
    val error: UiText? = null,
)
