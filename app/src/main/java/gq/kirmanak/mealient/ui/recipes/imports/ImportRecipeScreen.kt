package gq.kirmanak.mealient.ui.recipes.imports

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.ramcosta.composedestinations.annotation.Destination
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.recipes.edit.RecipeImportRepo
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.common.ActionEffect
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.FormField.Text.Kind
import gq.kirmanak.mealient.ui.common.Row
import gq.kirmanak.mealient.ui.common.RowsScreen
import gq.kirmanak.mealient.ui.common.RowsViewModel
import gq.kirmanak.mealient.ui.common.UploadFileFactory
import gq.kirmanak.mealient.ui.common.text
import gq.kirmanak.mealient.ui.components.BaseScreenState
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

@Destination
@Composable
internal fun ImportRecipeScreen(
    navController: NavController,
    baseScreenState: BaseScreenState,
    viewModel: ImportRecipeViewModel = hiltViewModel(),
) {
    RowsScreen(text(R.string.import_title), viewModel, navController, baseScreenState)
}

@HiltViewModel
internal class ImportRecipeViewModel @Inject constructor(
    private val repo: RecipeImportRepo,
    private val uploadFileFactory: UploadFileFactory,
    logger: Logger,
) : RowsViewModel(logger) {

    override suspend fun loadRows(): List<Row> = listOfNotNull(
        importRow(R.string.import_url, R.string.import_url_hint, ::onUrlClick),
        importRow(R.string.import_bulk, R.string.import_bulk_hint, ::onBulkClick),
        importRow(R.string.import_html, R.string.import_html_hint, ::onHtmlClick),
        importRow(R.string.import_zip, R.string.import_zip_hint, ::onZipClick),
        importRow(R.string.import_ai, R.string.import_ai_hint, ::onAiClick).takeIf { repo.isAiEnabled() },
    )

    private fun importRow(title: Int, subtitle: Int, onClick: () -> Unit) =
        Row.Item(title = text(title), subtitle = text(subtitle), onClick = onClick)

    /**
     * [block] returns id of the new recipe.
     */
    private fun showImportForm(title: Int, fields: List<FormField>, block: suspend (JsonObject) -> String) =
        showForm(text(title), fields) { sendEffect(ActionEffect.OpenRecipe(block(it))) }

    private fun onUrlClick() = showImportForm(
        title = R.string.import_url,
        fields = listOf(
            FormField.Text("url", text(R.string.import_url_field), Kind.URL, isRequired = true),
            INCLUDE_TAGS_FIELD,
        ),
    ) { repo.importUrl(it.string("url").trim(), it.boolean(INCLUDE_TAGS_FIELD.key)) }

    private fun onBulkClick() = showForm(
        title = text(R.string.import_bulk),
        fields = listOf(
            FormField.Text("urls", text(R.string.import_bulk_field), Kind.MULTILINE, isRequired = true),
        ),
        success = text(R.string.import_bulk_started),
    ) { values -> repo.importUrls(values.string("urls").split(Regex("\\s+")).filter { it.isNotEmpty() }) }

    private fun onHtmlClick() = showImportForm(
        title = R.string.import_html,
        fields = listOf(
            FormField.Text("data", text(R.string.import_html_field), Kind.MULTILINE, isRequired = true),
            INCLUDE_TAGS_FIELD,
        ),
    ) { repo.importHtmlOrJson(it.string("data"), it.boolean(INCLUDE_TAGS_FIELD.key)) }

    private fun onZipClick() = showImportForm(
        title = R.string.import_zip,
        fields = listOf(
            FormField.File("file", text(R.string.generic_choose_file), "application/zip", isRequired = true),
        ),
    ) { repo.importZip(uploadFileFactory.create(it.string("file"), "archive")) }

    private fun onAiClick() = showImportForm(
        title = R.string.import_ai,
        fields = listOf(
            FormField.Text("text", text(R.string.import_ai_text), Kind.MULTILINE),
            FormField.File("image", text(R.string.generic_choose_photo), "image/*"),
            FormField.File("document", text(R.string.generic_choose_file), "*/*"),
            FormField.Text("language", text(R.string.import_ai_language), hint = text(R.string.import_ai_language_hint)),
        ),
    ) { values ->
        val files = listOf("image" to "images", "document" to "documents").mapNotNull { (key, field) ->
            values.string(key).takeIf { it.isNotEmpty() }?.let { uploadFileFactory.create(it, field) }
        }
        repo.importWithAi(values.string("text"), values.string("language"), files)
    }

    companion object {
        private val INCLUDE_TAGS_FIELD = FormField.Switch("includeTags", text(R.string.import_include_tags))
    }
}
