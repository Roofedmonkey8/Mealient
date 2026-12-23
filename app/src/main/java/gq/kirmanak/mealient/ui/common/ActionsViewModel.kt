package gq.kirmanak.mealient.ui.common

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ramcosta.composedestinations.spec.Direction
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.datasource.NetworkError
import gq.kirmanak.mealient.datasource.runCatchingExceptCancel
import gq.kirmanak.mealient.logging.Logger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import java.io.File

/**
 * View model of a screen with actions which need dialogs, forms, and other apps.
 * [ActionsHost] displays its state.
 */
internal abstract class ActionsViewModel(
    protected val logger: Logger,
) : ViewModel() {

    private val _actionsState = MutableStateFlow(ActionsState())
    val actionsState: StateFlow<ActionsState> = _actionsState.asStateFlow()

    /**
     * Runs a request to the server. If there is an open form then it is closed only after a success
     * to not lose the user's input.
     */
    protected fun perform(
        success: UiText? = null,
        block: suspend () -> Unit,
    ) {
        // The same button might be clicked twice before the dialog is closed
        if (_actionsState.value.isBusy) return
        _actionsState.update { it.copy(isBusy = true, message = null) }
        val initialDialog = _actionsState.value.dialog
        viewModelScope.launch {
            runCatchingExceptCancel { block() }
                .onSuccess {
                    _actionsState.update { state ->
                        state.copy(
                            message = success ?: state.message,
                            // The action might have opened another dialog
                            dialog = state.dialog.takeUnless { it === initialDialog },
                        )
                    }
                }
                .onFailure { error ->
                    logger.e(error) { "Action failed" }
                    showMessage(error.toUiText())
                }
            _actionsState.update { it.copy(isBusy = false) }
        }
    }

    protected fun showDialog(dialog: ActionDialog?) = _actionsState.update { it.copy(dialog = dialog) }

    protected fun showMessage(message: UiText) = _actionsState.update { it.copy(message = message) }

    protected fun sendEffect(effect: ActionEffect) = _actionsState.update { it.copy(effect = effect) }

    /**
     * Asks before an action which can't be undone.
     */
    protected fun confirm(
        title: UiText,
        message: UiText,
        success: UiText? = null,
        block: suspend () -> Unit,
    ) = showDialog(ActionDialog.Confirm(title, message, onConfirm = { perform(success, block) }))

    protected fun showForm(
        title: UiText,
        fields: List<FormField>,
        values: JsonObject = JsonObject(emptyMap()),
        message: UiText? = null,
        success: UiText? = null,
        block: suspend (JsonObject) -> Unit,
    ) = showDialog(
        ActionDialog.Form(title, message, fields, values, onConfirm = { perform(success) { block(it) } })
    )

    fun onDialogDismissed() {
        if (!_actionsState.value.isBusy) showDialog(null)
    }

    fun onMessageShown() = _actionsState.update { it.copy(message = null) }

    fun onEffectHandled() = _actionsState.update { it.copy(effect = null) }
}

/**
 * Has a message which can be displayed to the user.
 */
internal class LocalizedException(val text: UiText) : RuntimeException()

internal fun Throwable.toUiText(): UiText = when (this) {
    is LocalizedException -> text
    is NetworkError.Unauthorized -> text(R.string.generic_error_unauthorized)
    is NetworkError.NoServerConnection -> text(R.string.generic_error_no_connection)
    else -> message?.let { text(it) } ?: text(R.string.fragment_authentication_unknown_error)
}

@Immutable
internal data class ActionsState(
    val isBusy: Boolean = false,
    val message: UiText? = null,
    val dialog: ActionDialog? = null,
    val effect: ActionEffect? = null,
)

internal sealed interface ActionDialog {

    val title: UiText

    class Confirm(
        override val title: UiText,
        val message: UiText,
        val onConfirm: () -> Unit,
    ) : ActionDialog

    class Form(
        override val title: UiText,
        val message: UiText?,
        val fields: List<FormField>,
        val values: JsonObject,
        val onConfirm: (JsonObject) -> Unit,
    ) : ActionDialog

    class Menu(
        override val title: UiText,
        val actions: List<MenuAction>,
    ) : ActionDialog

    /**
     * Something the user needs to pass to another app, e.g. a token which is displayed only once.
     */
    class Copy(
        override val title: UiText,
        val message: UiText?,
        val value: String,
    ) : ActionDialog
}

@Immutable
internal class MenuAction(
    val title: UiText,
    val onClick: () -> Unit,
)

internal sealed interface ActionEffect {
    data class ShareText(val text: String) : ActionEffect
    data class ShareFile(val file: File, val mimeType: String) : ActionEffect
    data class OpenUrl(val url: String) : ActionEffect
    data class OpenRecipe(val id: String) : ActionEffect
    data class Navigate(val direction: Direction) : ActionEffect
    data object GoBack : ActionEffect
}
