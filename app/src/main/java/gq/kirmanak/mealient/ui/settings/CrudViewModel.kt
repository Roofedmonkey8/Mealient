package gq.kirmanak.mealient.ui.settings

import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.api.with
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.common.ActionDialog
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.LocalizedException
import gq.kirmanak.mealient.ui.common.MenuAction
import gq.kirmanak.mealient.ui.common.Row
import gq.kirmanak.mealient.ui.common.RowsViewModel
import gq.kirmanak.mealient.ui.common.UiText
import gq.kirmanak.mealient.ui.common.text
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Common parts of screens which edit objects on the server.
 */
internal abstract class CrudViewModel(
    protected val api: MealieApi,
    logger: Logger,
) : RowsViewModel(logger) {

    /**
     * Rows which switch boolean values of the object at [path].
     */
    protected fun toggles(path: String, values: JsonObject, names: List<Pair<String, Int>>): List<Row> =
        names.map { (key, name) ->
            Row.Toggle(text(name), values.boolean(key)) { isChecked ->
                change { api.send(HttpMethod.Put, path, values.with(key, JsonPrimitive(isChecked))) }
            }
        }

    protected fun addRow(
        title: Int,
        fields: List<FormField>,
        values: JsonObject = JsonObject(emptyMap()),
        create: suspend (JsonObject) -> Unit,
    ): Row = Row.Item(
        title = text(title),
        onClick = {
            showForm(text(title), fields, values) {
                create(it)
                refresh()
            }
        },
    )

    /**
     * Menu of a single item. [edit] and [delete] are not available if they are null.
     */
    protected fun showItemMenu(
        name: String,
        edit: (() -> Unit)?,
        delete: (suspend () -> Unit)?,
        vararg actions: MenuAction,
    ) = showDialog(
        ActionDialog.Menu(
            title = text(name),
            actions = listOfNotNull(
                edit?.let { MenuAction(text(R.string.generic_edit), it) },
                *actions,
                delete?.let { MenuAction(text(R.string.generic_remove)) { confirmDelete(name, it) } },
            ),
        )
    )

    private fun confirmDelete(name: String, delete: suspend () -> Unit) = confirm(
        title = text(R.string.generic_remove),
        message = text(R.string.generic_remove_message, name),
    ) {
        delete()
        refresh()
    }

    protected fun showEditForm(
        name: String,
        fields: List<FormField>,
        values: JsonObject,
        message: UiText? = null,
        save: suspend (JsonObject) -> Unit,
    ) = showForm(text(name), fields, values, message, success = text(R.string.generic_saved)) {
        save(it)
        refresh()
    }

    /**
     * Some endpoints respond with a success code even if they have failed.
     */
    protected fun JsonElement.checkSuccess() {
        if (this is JsonObject && !boolean("success")) {
            val details = string("error").ifEmpty { string("message") }
            throw LocalizedException(
                if (details.isEmpty()) text(R.string.generic_failed) else text(details)
            )
        }
    }
}
