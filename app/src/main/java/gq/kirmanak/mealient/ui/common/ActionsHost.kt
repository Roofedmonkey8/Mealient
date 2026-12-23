package gq.kirmanak.mealient.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import com.ramcosta.composedestinations.navigation.navigate
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.ui.Dimens
import gq.kirmanak.mealient.ui.destinations.RecipeScreenDestination
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Displays dialogs and messages and launches other screens for [viewModel].
 */
@Composable
internal fun ActionsHost(
    viewModel: ActionsViewModel,
    navController: NavController,
    snackbarHostState: SnackbarHostState,
) {
    val state by viewModel.actionsState.collectAsState()

    state.message?.let { message ->
        val text = message.resolve()
        // The snackbar isn't visible under a dialog
        if (state.dialog == null) {
            LaunchedEffect(message) {
                snackbarHostState.showSnackbar(text)
                viewModel.onMessageShown()
            }
        }
    }

    val context = LocalContext.current
    LaunchedEffect(state.effect) {
        val effect = state.effect ?: return@LaunchedEffect
        viewModel.onEffectHandled()
        when (effect) {
            is ActionEffect.ShareText -> context.shareText(effect.text)
            is ActionEffect.ShareFile -> context.shareFile(effect)
            is ActionEffect.OpenUrl -> context.openUrl(effect.url)
            is ActionEffect.OpenRecipe -> navController.navigate(RecipeScreenDestination(effect.id))
            is ActionEffect.Navigate -> navController.navigate(effect.direction)
            is ActionEffect.GoBack -> navController.navigateUp()
        }
    }

    state.dialog?.let { dialog ->
        ActionDialog(
            dialog = dialog,
            isBusy = state.isBusy,
            error = state.message,
            onDismiss = viewModel::onDialogDismissed,
        )
    }
}

@Composable
private fun ActionDialog(
    dialog: ActionDialog,
    isBusy: Boolean,
    error: UiText?,
    onDismiss: () -> Unit,
) {
    // Dialogs replace each other, their state must not be mixed up
    key(System.identityHashCode(dialog)) {
        when (dialog) {
            is ActionDialog.Confirm -> BaseDialog(
                dialog = dialog,
                isBusy = isBusy,
                error = error,
                onDismiss = onDismiss,
                onConfirm = dialog.onConfirm,
            ) {
                Text(text = dialog.message.resolve())
            }

            is ActionDialog.Form -> FormDialog(dialog, isBusy, error, onDismiss)

            is ActionDialog.Menu -> BaseDialog(
                dialog = dialog,
                isBusy = isBusy,
                error = error,
                onDismiss = onDismiss,
                onConfirm = null,
            ) {
                dialog.actions.forEach { action ->
                    Text(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isBusy) {
                                onDismiss()
                                action.onClick()
                            }
                            .padding(vertical = Dimens.Intermediate),
                        text = action.title.resolve(),
                    )
                }
            }

            is ActionDialog.Copy -> {
                val clipboard = LocalClipboardManager.current
                BaseDialog(
                    dialog = dialog,
                    isBusy = isBusy,
                    error = error,
                    onDismiss = onDismiss,
                    onConfirm = {
                        clipboard.setText(AnnotatedString(dialog.value))
                        onDismiss()
                    },
                    confirmText = stringResource(id = R.string.generic_copy),
                ) {
                    dialog.message?.let { Text(text = it.resolve()) }
                    SelectionContainer { Text(text = dialog.value) }
                }
            }
        }
    }
}

private val jsonSaver = Saver<JsonObject, String>(
    save = { it.toString() },
    restore = { Json.parseToJsonElement(it) as JsonObject },
)

@Composable
private fun FormDialog(
    dialog: ActionDialog.Form,
    isBusy: Boolean,
    error: UiText?,
    onDismiss: () -> Unit,
) {
    val hasPassword = dialog.fields.any {
        it is FormField.Text && it.kind == FormField.Text.Kind.PASSWORD
    }
    // The saved state is written to the disk, passwords must not get there
    var values by if (hasPassword) {
        remember { mutableStateOf(dialog.values) }
    } else {
        rememberSaveable(stateSaver = jsonSaver) { mutableStateOf(dialog.values) }
    }
    BaseDialog(
        dialog = dialog,
        isBusy = isBusy,
        error = error,
        onDismiss = onDismiss,
        onConfirm = { dialog.onConfirm(values) },
        isConfirmEnabled = dialog.fields.areFilled(values),
    ) {
        dialog.message?.let { Text(text = it.resolve()) }
        FormFields(fields = dialog.fields, values = values, onValuesChange = { values = it })
    }
}

@Composable
private fun BaseDialog(
    dialog: ActionDialog,
    isBusy: Boolean,
    error: UiText?,
    onDismiss: () -> Unit,
    onConfirm: (() -> Unit)?,
    isConfirmEnabled: Boolean = true,
    confirmText: String = stringResource(id = R.string.generic_ok),
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = dialog.title.resolve()) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.Small),
            ) {
                if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                error?.let {
                    Text(
                        text = it.resolve(),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                content()
            }
        },
        confirmButton = {
            if (onConfirm != null) {
                TextButton(onClick = onConfirm, enabled = isConfirmEnabled && !isBusy) {
                    Text(text = confirmText)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(text = stringResource(id = R.string.generic_cancel))
            }
        },
    )
}

private fun Context.shareText(text: String) {
    val intent = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(intent, null))
}

private fun Context.shareFile(effect: ActionEffect.ShareFile) {
    val uri = FileProvider.getUriForFile(this, "$packageName.provider", effect.file)
    val intent = Intent(Intent.ACTION_SEND)
        .setType(effect.mimeType)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startActivity(Intent.createChooser(intent, null))
}

private fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        shareText(url)
    }
}
