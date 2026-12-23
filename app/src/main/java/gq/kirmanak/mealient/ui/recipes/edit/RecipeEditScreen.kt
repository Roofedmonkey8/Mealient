package gq.kirmanak.mealient.ui.recipes.edit

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.ramcosta.composedestinations.annotation.Destination
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.recipes.edit.recipeField
import gq.kirmanak.mealient.datasource.api.children
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.models.OrganizerType
import gq.kirmanak.mealient.ui.Dimens
import gq.kirmanak.mealient.ui.common.ActionsHost
import gq.kirmanak.mealient.ui.common.BackTopAppBar
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.FormField.Text.Kind
import gq.kirmanak.mealient.ui.common.FormFields
import gq.kirmanak.mealient.ui.common.resolve
import gq.kirmanak.mealient.ui.common.text
import gq.kirmanak.mealient.ui.components.BaseScreen
import gq.kirmanak.mealient.ui.components.CenteredProgressIndicator
import gq.kirmanak.mealient.ui.components.EmptyListError
import kotlinx.serialization.json.JsonObject

data class RecipeEditScreenArgs(
    val recipeId: String,
)

@Destination(navArgsDelegate = RecipeEditScreenArgs::class)
@Composable
internal fun RecipeEditScreen(
    navController: NavController,
    viewModel: RecipeEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val actionsState by viewModel.actionsState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler(enabled = state.form != null, onBack = viewModel::onBack)
    ActionsHost(viewModel, navController, snackbarHostState)

    BaseScreen(
        topAppBar = {
            BackTopAppBar(
                title = stringResource(id = R.string.recipe_menu_edit),
                onBack = { if (state.form == null) navController.navigateUp() else viewModel.onBack() },
                actions = {
                    TextButton(
                        onClick = viewModel::onSave,
                        enabled = state.form != null && !actionsState.isBusy,
                    ) {
                        Text(text = stringResource(id = R.string.generic_save))
                    }
                },
            )
        },
        snackbarHostState = snackbarHostState,
    ) { modifier ->
        val form = state.form
        val error = state.error
        when {
            form != null -> RecipeEditor(
                modifier = modifier,
                form = form,
                catalog = state.catalog,
                isBusy = actionsState.isBusy,
                viewModel = viewModel,
            )

            error != null -> EmptyListError(
                modifier = modifier,
                text = error.resolve(),
                retryButtonText = stringResource(id = R.string.generic_try_again),
                onRetry = viewModel::load,
            )

            else -> CenteredProgressIndicator(modifier = modifier)
        }
    }
}

private enum class EditTab(@StringRes val title: Int) {
    DETAILS(R.string.recipe_edit_details),
    INGREDIENTS(R.string.fragment_recipe_info_ingredients_header),
    STEPS(R.string.fragment_recipe_info_instructions_header),
    NOTES(R.string.recipe_notes),
    NUTRITION(R.string.recipe_nutrition),
    SETTINGS(R.string.settings_title),
}

@Composable
private fun RecipeEditor(
    form: JsonObject,
    catalog: RecipeForm.Catalog,
    isBusy: Boolean,
    viewModel: RecipeEditViewModel,
    modifier: Modifier = Modifier,
) {
    var tab by rememberSaveable { mutableStateOf(EditTab.DETAILS) }
    Column(modifier = modifier.imePadding()) {
        if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

        ScrollableTabRow(selectedTabIndex = tab.ordinal) {
            EditTab.entries.forEach {
                Tab(
                    selected = it == tab,
                    onClick = { tab = it },
                    text = { Text(text = stringResource(id = it.title)) },
                )
            }
        }

        when (tab) {
            EditTab.DETAILS -> FormTab(remember(catalog) { detailsFields(catalog) }, form, viewModel::onFormChange)

            EditTab.INGREDIENTS -> ListTab(
                list = RecipeForm.FIELD_INGREDIENTS,
                form = form,
                addText = R.string.fragment_add_recipe_new_ingredient,
                description = RecipeForm::describeIngredient,
                viewModel = viewModel,
                header = {
                    TextButton(onClick = viewModel::onParseIngredients, enabled = !isBusy) {
                        Text(text = stringResource(id = R.string.recipe_edit_parse))
                    }
                },
            )

            EditTab.STEPS -> ListTab(
                list = RecipeForm.FIELD_STEPS,
                form = form,
                addText = R.string.fragment_add_recipe_new_instruction,
                description = { it.string("text") },
                viewModel = viewModel,
            )

            EditTab.NOTES -> ListTab(
                list = RecipeForm.FIELD_NOTES,
                form = form,
                addText = R.string.recipe_edit_new_note,
                description = { it.string("text") },
                viewModel = viewModel,
            )

            EditTab.NUTRITION -> FormTab(NUTRITION_FIELDS, form, viewModel::onFormChange)

            EditTab.SETTINGS -> FormTab(SETTINGS_FIELDS, form, viewModel::onFormChange)
        }
    }
}

@Composable
private fun FormTab(
    fields: List<FormField>,
    form: JsonObject,
    onChange: (JsonObject) -> Unit,
) {
    FormFields(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.Medium),
        fields = fields,
        values = form,
        onValuesChange = onChange,
    )
}

@Composable
private fun ListTab(
    list: String,
    form: JsonObject,
    @StringRes addText: Int,
    description: (JsonObject) -> String,
    viewModel: RecipeEditViewModel,
    header: @Composable () -> Unit = {},
) {
    val items = remember(form, list) { form.children(list) }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { header() }

        itemsIndexed(items) { index, item ->
            ListTabItem(
                title = item.string("title"),
                description = description(item),
                onClick = { viewModel.onEditItem(list, index) },
                onMoveUp = { viewModel.onMove(list, index, index - 1) }.takeIf { index > 0 },
                onMoveDown = { viewModel.onMove(list, index, index + 1) }.takeIf { index < items.lastIndex },
                onDelete = { viewModel.onDelete(list, index) },
            )
            HorizontalDivider()
        }

        item {
            TextButton(onClick = { viewModel.onEditItem(list, null) }) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                Text(text = stringResource(id = addText))
            }
        }
    }
}

@Composable
private fun ListTabItem(
    title: String,
    description: String,
    onClick: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = Dimens.Medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Dimens.Small),
        ) {
            if (title.isNotBlank()) Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(text = description, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        ListTabButton(Icons.Default.KeyboardArrowUp, R.string.recipe_edit_move_up, onMoveUp)
        ListTabButton(Icons.Default.KeyboardArrowDown, R.string.recipe_edit_move_down, onMoveDown)
        ListTabButton(Icons.Default.Delete, R.string.generic_remove, onDelete)
    }
}

@Composable
private fun ListTabButton(icon: ImageVector, @StringRes description: Int, onClick: (() -> Unit)?) {
    IconButton(onClick = onClick ?: {}, enabled = onClick != null) {
        Icon(imageVector = icon, contentDescription = stringResource(id = description))
    }
}

private fun detailsFields(catalog: RecipeForm.Catalog): List<FormField> {
    fun organizer(type: OrganizerType, @StringRes label: Int) = FormField.Tags(
        key = type.recipeField,
        label = text(label),
        options = catalog.organizers[type].orEmpty().map { it.string("name") },
        canCreate = true,
    )
    return listOf(
        FormField.Text("name", text(R.string.fragment_add_recipe_recipe_name)),
        FormField.Text("description", text(R.string.fragment_add_recipe_recipe_description), Kind.MULTILINE),
        FormField.Text("recipeServings", text(R.string.recipe_servings), Kind.NUMBER),
        FormField.Text("recipeYieldQuantity", text(R.string.recipe_edit_yield_quantity), Kind.NUMBER),
        FormField.Text("recipeYield", text(R.string.fragment_add_recipe_recipe_yield)),
        FormField.Text("totalMinutes", text(R.string.recipe_edit_total_minutes), Kind.NUMBER),
        FormField.Text("totalTime", text(R.string.recipe_edit_total_text)),
        FormField.Text("prepMinutes", text(R.string.recipe_edit_prep_minutes), Kind.NUMBER),
        FormField.Text("prepTime", text(R.string.recipe_edit_prep_text)),
        FormField.Text("performMinutes", text(R.string.recipe_edit_perform_minutes), Kind.NUMBER),
        FormField.Text("performTime", text(R.string.recipe_edit_perform_text)),
        FormField.Text("orgURL", text(R.string.recipe_original_url), Kind.URL),
        organizer(OrganizerType.CATEGORY, R.string.recipe_categories),
        organizer(OrganizerType.TAG, R.string.recipe_tags),
        organizer(OrganizerType.TOOL, R.string.recipe_tools),
    )
}

private val NUTRITION_FIELDS: List<FormField> = RecipeForm.NUTRIENTS.zip(
    listOf(
        R.string.nutrient_calories,
        R.string.nutrient_carbohydrates,
        R.string.nutrient_cholesterol,
        R.string.nutrient_fat,
        R.string.nutrient_fiber,
        R.string.nutrient_protein,
        R.string.nutrient_saturated_fat,
        R.string.nutrient_sodium,
        R.string.nutrient_sugar,
        R.string.nutrient_trans_fat,
        R.string.nutrient_unsaturated_fat,
    )
) { key, label -> FormField.Text("${RecipeForm.FIELD_NUTRITION}.$key", text(label)) }

private val SETTINGS_FIELDS: List<FormField> = RecipeForm.SETTINGS.zip(
    listOf(
        R.string.fragment_add_recipe_public_recipe,
        R.string.recipe_setting_show_nutrition,
        R.string.recipe_setting_show_assets,
        R.string.recipe_setting_landscape_view,
        R.string.fragment_add_recipe_disable_comments,
        R.string.recipe_setting_locked,
    )
) { key, label -> FormField.Switch("${RecipeForm.FIELD_SETTINGS}.$key", text(label)) }
