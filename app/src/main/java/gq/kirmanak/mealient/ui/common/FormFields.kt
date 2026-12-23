package gq.kirmanak.mealient.ui.common

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.api.with
import gq.kirmanak.mealient.ui.Dimens
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Composable
internal fun FormFields(
    fields: List<FormField>,
    values: JsonObject,
    onValuesChange: (JsonObject) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.Small),
    ) {
        fields.forEach { field -> FormField(field, values, onValuesChange) }
    }
}

@Composable
internal fun FormField(
    field: FormField,
    values: JsonObject,
    onValuesChange: (JsonObject) -> Unit,
) {
    when (field) {
        is FormField.Text -> TextField(
            field = field,
            value = values.string(field.key),
            onValueChange = { onValuesChange(values.with(field.key, it)) },
        )

        is FormField.Switch -> SwitchField(
            field = field,
            isChecked = values.boolean(field.key),
            onCheckedChange = { onValuesChange(values.with(field.key, JsonPrimitive(it))) },
        )

        is FormField.Choice -> ChoiceField(
            field = field,
            value = values.string(field.key),
            onValueChange = { onValuesChange(values.with(field.key, it)) },
        )

        is FormField.Tags -> TagsField(
            field = field,
            selected = values.strings(field.key),
            onSelectedChange = { onValuesChange(values.with(field.key, it.toJson())) },
        )

        is FormField.MultiChoice -> MultiChoiceField(
            field = field,
            selected = values.strings(field.key),
            onSelectedChange = { onValuesChange(values.with(field.key, it.toJson())) },
        )

        is FormField.File -> FileField(
            field = field,
            value = values.string(field.key),
            onValueChange = { onValuesChange(values.with(field.key, it)) },
        )
    }
}

@Composable
private fun TextField(
    field: FormField.Text,
    value: String,
    onValueChange: (String) -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    Column {
        OutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { isFocused = it.isFocused },
            value = value,
            onValueChange = onValueChange,
            label = { Text(text = field.label.resolve()) },
            supportingText = field.hint?.let { hint -> { Text(text = hint.resolve()) } },
            singleLine = field.kind != FormField.Text.Kind.MULTILINE,
            minLines = if (field.kind == FormField.Text.Kind.MULTILINE) 3 else 1,
            visualTransformation = when (field.kind) {
                FormField.Text.Kind.PASSWORD -> PasswordVisualTransformation()
                else -> VisualTransformation.None
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = when (field.kind) {
                    FormField.Text.Kind.PASSWORD -> KeyboardType.Password
                    FormField.Text.Kind.NUMBER -> KeyboardType.Decimal
                    FormField.Text.Kind.EMAIL -> KeyboardType.Email
                    FormField.Text.Kind.URL -> KeyboardType.Uri
                    else -> KeyboardType.Text
                },
            ),
        )
        if (isFocused) {
            Suggestions(
                options = field.suggestions,
                query = value,
                onClick = onValueChange,
            )
        }
    }
}

private const val MAX_SUGGESTIONS = 6

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Suggestions(
    options: List<String>,
    query: String,
    onClick: (String) -> Unit,
) {
    val suggestions = remember(options, query) { findSuggestions(options, query) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.Small)) {
        suggestions.forEach { suggestion ->
            SuggestionChip(
                onClick = { onClick(suggestion) },
                label = { Text(text = suggestion) },
            )
        }
    }
}

internal fun findSuggestions(options: List<String>, query: String): List<String> {
    val text = query.trim()
    if (text.isEmpty() || options.any { it == text }) return emptyList()
    return options.asSequence()
        .filter { it.contains(text, ignoreCase = true) }
        .sortedBy { !it.startsWith(text, ignoreCase = true) }
        .take(MAX_SUGGESTIONS)
        .toList()
}

@Composable
private fun SwitchField(
    field: FormField.Switch,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isChecked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = Dimens.Small),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(modifier = Modifier.weight(1f), text = field.label.resolve())
        Switch(checked = isChecked, onCheckedChange = null)
    }
}

@Composable
private fun ChoiceField(
    field: FormField.Choice,
    value: String,
    onValueChange: (String) -> Unit,
) {
    Column {
        FieldLabel(field.label)
        field.options.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = option.value == value,
                        role = Role.RadioButton,
                        onClick = { onValueChange(option.value) },
                    )
                    .padding(vertical = Dimens.Small),
                horizontalArrangement = Arrangement.spacedBy(Dimens.Small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option.value == value, onClick = null)
                Text(text = option.label.resolve())
            }
        }
    }
}

@Composable
private fun MultiChoiceField(
    field: FormField.MultiChoice,
    selected: List<String>,
    onSelectedChange: (List<String>) -> Unit,
) {
    Column {
        FieldLabel(field.label)
        field.options.forEach { option ->
            val isChecked = option.value in selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = isChecked,
                        role = Role.Checkbox,
                        onValueChange = {
                            onSelectedChange(if (it) selected + option.value else selected - option.value)
                        },
                    )
                    .padding(vertical = Dimens.Small),
                horizontalArrangement = Arrangement.spacedBy(Dimens.Small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = isChecked, onCheckedChange = null)
                Text(text = option.label.resolve())
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagsField(
    field: FormField.Tags,
    selected: List<String>,
    onSelectedChange: (List<String>) -> Unit,
) {
    var input by rememberSaveable(field.key) { mutableStateOf("") }

    fun add(name: String) {
        val text = name.trim()
        val value = field.options.find { it.equals(text, ignoreCase = true) }
            ?: text.takeIf { field.canCreate && it.isNotEmpty() }
            ?: return
        if (selected.none { it.equals(value, ignoreCase = true) }) onSelectedChange(selected + value)
        input = ""
    }

    Column {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.Small)) {
            selected.forEach { name ->
                InputChip(
                    selected = true,
                    onClick = { onSelectedChange(selected - name) },
                    label = { Text(text = name) },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(id = R.string.generic_remove),
                        )
                    },
                )
            }
        }
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = input,
            onValueChange = { input = it },
            label = { Text(text = field.label.resolve()) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add(input) }),
            trailingIcon = {
                IconButton(onClick = { add(input) }, enabled = input.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(id = R.string.generic_add),
                    )
                }
            },
        )
        val options = remember(field.options, selected) { field.options - selected.toSet() }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.Small)) {
            val suggestions = remember(options, input) {
                if (input.isBlank()) emptyList()
                else options.filter { it.contains(input.trim(), ignoreCase = true) }.take(MAX_SUGGESTIONS)
            }
            suggestions.forEach { name ->
                SuggestionChip(onClick = { add(name) }, label = { Text(text = name) })
            }
        }
    }
}

@Composable
private fun FileField(
    field: FormField.File,
    value: String,
    onValueChange: (String?) -> Unit,
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onValueChange(uri.toString())
    }
    val fileName = remember(value) {
        value.takeIf { it.isNotEmpty() }?.let { context.contentResolver.getFileName(Uri.parse(it)) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(
            modifier = Modifier.weight(1f),
            onClick = { launcher.launch(field.mimeType) },
        ) {
            Icon(imageVector = Icons.Default.AttachFile, contentDescription = null)
            Text(text = fileName ?: field.label.resolve())
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onValueChange(null) }) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(id = R.string.generic_remove),
                )
            }
        }
    }
}

@Composable
private fun FieldLabel(label: UiText) {
    Text(
        modifier = Modifier.padding(top = Dimens.Small),
        text = label.resolve(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}
