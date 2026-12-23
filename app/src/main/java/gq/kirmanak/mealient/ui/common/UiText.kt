package gq.kirmanak.mealient.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource

/**
 * Lets view models choose what to display without access to resources.
 */
@Immutable
internal sealed interface UiText {
    data class Plain(val text: String) : UiText
    data class Resource(@StringRes val id: Int, val args: List<Any>) : UiText
}

internal fun text(value: String): UiText = UiText.Plain(value)

internal fun text(@StringRes id: Int, vararg args: Any): UiText = UiText.Resource(id, args.toList())

@Composable
internal fun UiText.resolve(): String = when (this) {
    is UiText.Plain -> text
    is UiText.Resource -> stringResource(id, *args.toTypedArray())
}
