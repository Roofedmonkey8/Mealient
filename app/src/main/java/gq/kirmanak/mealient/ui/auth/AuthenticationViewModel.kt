package gq.kirmanak.mealient.ui.auth

import android.app.Application
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.auth.AuthRepo
import gq.kirmanak.mealient.data.auth.OidcRepo
import gq.kirmanak.mealient.datasource.NetworkError
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.at
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.runCatchingExceptCancel
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.common.ActionEffect
import gq.kirmanak.mealient.ui.common.ActionsViewModel
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.FormField.Text.Kind
import gq.kirmanak.mealient.ui.common.LocalizedException
import gq.kirmanak.mealient.ui.common.text
import io.ktor.http.HttpMethod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

@HiltViewModel
internal class AuthenticationViewModel @Inject constructor(
    private val application: Application,
    private val authRepo: AuthRepo,
    private val api: MealieApi,
    private val oidcRepo: OidcRepo,
    logger: Logger,
) : ActionsViewModel(logger) {

    private val _screenState = MutableStateFlow(AuthenticationScreenState())
    val screenState = _screenState.asStateFlow()

    init {
        viewModelScope.launch {
            runCatchingExceptCancel { api.getObject("/api/app/about") }
                .onSuccess { about ->
                    _screenState.update {
                        it.copy(
                            // Old servers don't have this property
                            isPasswordAllowed = about.at("allowPasswordLogin") == null ||
                                    about.boolean("allowPasswordLogin"),
                            oidcProvider = about.string("oidcProviderName")
                                .takeIf { about.boolean("enableOidc") },
                        )
                    }
                }
                .onFailure { logger.e(it) { "Can't load the server info" } }
        }
    }

    fun onEvent(event: AuthenticationScreenEvent) {
        // The event might contain a password
        logger.v { "onEvent() called with: event = ${event::class.simpleName}" }
        when (event) {
            is AuthenticationScreenEvent.OnLoginClick -> {
                onLoginClick()
            }

            is AuthenticationScreenEvent.OnEmailInput -> {
                onEmailInput(event.input)
            }

            is AuthenticationScreenEvent.OnPasswordInput -> {
                onPasswordInput(event.input)
            }

            AuthenticationScreenEvent.TogglePasswordVisibility -> {
                togglePasswordVisibility()
            }

            AuthenticationScreenEvent.OnOidcClick -> perform {
                sendEffect(ActionEffect.OpenUrl(oidcRepo.start()))
            }

            AuthenticationScreenEvent.OnRegisterClick -> onRegisterClick()

            AuthenticationScreenEvent.OnForgotPasswordClick -> onForgotPasswordClick()
        }
    }

    private fun togglePasswordVisibility() {
        _screenState.update {
            it.copy(isPasswordVisible = !it.isPasswordVisible)
        }
    }

    private fun onPasswordInput(passwordInput: String) {
        _screenState.update {
            it.copy(
                passwordInput = passwordInput,
                buttonEnabled = passwordInput.isNotEmpty() && it.emailInput.isNotEmpty(),
            )
        }
    }

    private fun onEmailInput(emailInput: String) {
        _screenState.update {
            it.copy(
                emailInput = emailInput.trim(),
                buttonEnabled = emailInput.isNotEmpty() && it.passwordInput.isNotEmpty(),
            )
        }
    }

    private fun onLoginClick() {
        val screenState = _screenState.updateAndGet {
            it.copy(
                isLoading = true,
                errorText = null,
                buttonEnabled = false,
            )
        }
        viewModelScope.launch {
            val result = runCatchingExceptCancel {
                authRepo.authenticate(
                    email = screenState.emailInput,
                    password = screenState.passwordInput
                )
            }
            logger.d { "onLoginClick: result = $result" }
            val errorText = result.fold(
                onSuccess = { null },
                onFailure = {
                    when (it) {
                        is NetworkError.Unauthorized -> application.getString(R.string.fragment_authentication_credentials_incorrect)
                        else -> it.message
                    }
                }
            )
            _screenState.update {
                it.copy(
                    isLoading = false,
                    isSuccessful = result.isSuccess,
                    errorText = errorText,
                    buttonEnabled = true,
                )
            }
        }
    }

    private fun onForgotPasswordClick() = showForm(
        title = text(R.string.auth_forgot_password),
        message = text(R.string.auth_forgot_password_message),
        fields = listOf(FormField.Text("email", text(R.string.user_email), Kind.EMAIL, isRequired = true)),
        success = text(R.string.auth_forgot_password_sent),
    ) { values ->
        api.send(HttpMethod.Post, "/api/users/forgot-password", values, isSlow = true)
    }

    private fun onRegisterClick() = showForm(
        title = text(R.string.auth_register),
        message = text(R.string.auth_register_message),
        fields = listOf(
            FormField.Text("groupToken", text(R.string.auth_register_invitation)),
            FormField.Text("group", text(R.string.auth_register_group)),
            FormField.Text("household", text(R.string.auth_register_household)),
            FormField.Text("fullName", text(R.string.user_full_name), isRequired = true),
            FormField.Text("username", text(R.string.user_username), isRequired = true),
            FormField.Text("email", text(R.string.user_email), Kind.EMAIL, isRequired = true),
            FormField.Text(
                key = "password",
                label = text(R.string.fragment_authentication_input_hint_password),
                kind = Kind.PASSWORD,
                isRequired = true,
            ),
            FormField.Text(
                key = "passwordConfirm",
                label = text(R.string.user_repeat_password),
                kind = Kind.PASSWORD,
                isRequired = true,
            ),
        ),
    ) { values ->
        if (values.string("password") != values.string("passwordConfirm")) {
            throw LocalizedException(text(R.string.user_passwords_differ))
        }
        api.send(HttpMethod.Post, "/api/users/register", createRegistration(values), isSlow = true)
        authRepo.authenticate(values.string("username").trim(), values.string("password"))
    }

    companion object {
        /**
         * Users join an existing group with an invitation or create a new one.
         */
        fun createRegistration(values: JsonObject): JsonObject {
            val invitation = values.string("groupToken").trim()
            // The invitation is sent as a link, but its token is also accepted
            val token = invitation.substringAfter("token=").substringBefore('&').ifEmpty { null }
            val group = values.string("group").trim().takeIf { token == null && it.isNotEmpty() }
            val household = values.string("household").trim().takeIf { token == null && it.isNotEmpty() }
            return JsonObject(
                values + jsonObjectOf("groupToken" to token, "group" to group, "household" to household)
            )
        }
    }

}