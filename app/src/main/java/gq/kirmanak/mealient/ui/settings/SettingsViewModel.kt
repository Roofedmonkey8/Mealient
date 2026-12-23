package gq.kirmanak.mealient.ui.settings

import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.baseurl.ServerInfoRepo
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.children
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.common.ActionDialog
import gq.kirmanak.mealient.ui.common.ActionEffect
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.FormField.Text.Kind
import gq.kirmanak.mealient.ui.common.LocalizedException
import gq.kirmanak.mealient.ui.common.Row
import gq.kirmanak.mealient.ui.common.RowsViewModel
import gq.kirmanak.mealient.ui.common.UploadFileFactory
import gq.kirmanak.mealient.ui.common.text
import gq.kirmanak.mealient.ui.destinations.AdminScreenDestination
import gq.kirmanak.mealient.ui.destinations.GroupScreenDestination
import gq.kirmanak.mealient.ui.destinations.HouseholdScreenDestination
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

/**
 * Profile of the current user and links to other settings.
 */
@HiltViewModel
internal class SettingsViewModel @Inject constructor(
    private val api: MealieApi,
    private val serverInfoRepo: ServerInfoRepo,
    private val uploadFileFactory: UploadFileFactory,
    logger: Logger,
) : RowsViewModel(logger) {

    override suspend fun loadRows(): List<Row> {
        val user = api.getObject(PATH_SELF)
        val baseUrl = checkNotNull(serverInfoRepo.getUrl()).trimEnd('/')
        val avatar = "$baseUrl/api/media/users/${user.string("id")}/profile.webp?cacheKey=${user.string("cacheKey")}"
        // Users of other providers have no password on the server
        val hasPassword = user.string("authMethod") == "Mealie"

        return buildList {
            add(
                Row.Item(
                    title = text(user.string("fullName")),
                    subtitle = text(
                        listOf(user.string("email"), "${user.string("group")} · ${user.string("household")}")
                            .joinToString("\n")
                    ),
                    imageUrl = avatar,
                    onClick = { onProfileClick(user) },
                )
            )
            add(Row.Item(text(R.string.profile_edit), onClick = { onProfileClick(user) }))
            add(Row.Item(text(R.string.profile_avatar), onClick = { onAvatarClick(user) }))
            if (hasPassword) add(Row.Item(text(R.string.profile_password), onClick = ::onPasswordClick))

            add(Row.Header(text(R.string.settings_title)))
            add(navigationItem(R.string.household_title) { ActionEffect.Navigate(HouseholdScreenDestination) })
            add(navigationItem(R.string.group_title) { ActionEffect.Navigate(GroupScreenDestination) })
            if (user.boolean("admin")) {
                add(navigationItem(R.string.admin_title) { ActionEffect.Navigate(AdminScreenDestination) })
            }

            add(Row.Header(text(R.string.tokens_title)))
            user.children("tokens").forEach { token ->
                add(
                    Row.Item(
                        title = text(token.string("name")),
                        subtitle = text(R.string.tokens_created, token.string("createdAt").substringBefore('T')),
                        onClick = { onTokenClick(token) },
                    )
                )
            }
            add(Row.Item(text(R.string.tokens_create), onClick = ::onCreateTokenClick))
        }
    }

    private fun navigationItem(title: Int, effect: () -> ActionEffect) =
        Row.Item(title = text(title), onClick = { sendEffect(effect()) })

    private fun onProfileClick(user: JsonObject) = showForm(
        title = text(R.string.profile_edit),
        fields = listOf(
            FormField.Text("fullName", text(R.string.user_full_name), isRequired = true),
            FormField.Text("username", text(R.string.user_username), isRequired = true),
            FormField.Text("email", text(R.string.user_email), Kind.EMAIL, isRequired = true),
            FormField.Switch("advanced", text(R.string.user_advanced)),
            FormField.Switch("showAnnouncements", text(R.string.settings_show_announcements)),
        ),
        values = user,
        success = text(R.string.generic_saved),
    ) { values ->
        // The server replaces the whole user, so permissions have to be sent as they are
        api.send(HttpMethod.Put, "/api/users/${user.string("id")}", values)
        refresh()
    }

    private fun onAvatarClick(user: JsonObject) = showForm(
        title = text(R.string.profile_avatar),
        fields = listOf(
            FormField.File("image", text(R.string.generic_choose_photo), "image/*", isRequired = true),
        ),
        success = text(R.string.generic_saved),
    ) { values ->
        val image = uploadFileFactory.create(values.string("image"), "profile")
        api.upload(HttpMethod.Post, "/api/users/${user.string("id")}/image", emptyList(), listOf(image))
        refresh()
    }

    private fun onPasswordClick() = showForm(
        title = text(R.string.profile_password),
        fields = listOf(
            FormField.Text(CURRENT_PASSWORD, text(R.string.profile_current_password), Kind.PASSWORD, true),
            FormField.Text(NEW_PASSWORD, text(R.string.profile_new_password), Kind.PASSWORD, true),
            FormField.Text(REPEAT_PASSWORD, text(R.string.user_repeat_password), Kind.PASSWORD, true),
        ),
        success = text(R.string.generic_saved),
    ) { values ->
        checkPasswordsMatch(values.string(NEW_PASSWORD), values.string(REPEAT_PASSWORD))
        val body = JsonObject(values - REPEAT_PASSWORD)
        api.send(HttpMethod.Put, "/api/users/password", body)
    }

    private fun checkPasswordsMatch(password: String, repeated: String) {
        if (password != repeated) throw LocalizedException(text(R.string.user_passwords_differ))
    }

    private fun onCreateTokenClick() = showForm(
        title = text(R.string.tokens_create),
        fields = listOf(FormField.Text("name", text(R.string.generic_name), isRequired = true)),
    ) { values ->
        val token = api.send(HttpMethod.Post, PATH_TOKENS, values) as JsonObject
        refresh()
        showDialog(
            ActionDialog.Copy(
                title = text(values.string("name")),
                message = text(R.string.tokens_created_message),
                value = token.string("token"),
            )
        )
    }

    private fun onTokenClick(token: JsonObject) = confirm(
        title = text(R.string.tokens_delete),
        message = text(R.string.tokens_delete_message, token.string("name")),
    ) {
        api.send(HttpMethod.Delete, "$PATH_TOKENS/${token.string("id")}")
        refresh()
    }

    companion object {
        private const val PATH_SELF = "/api/users/self"
        private const val PATH_TOKENS = "/api/users/api-tokens"
        private const val CURRENT_PASSWORD = "currentPassword"
        private const val NEW_PASSWORD = "newPassword"
        private const val REPEAT_PASSWORD = "repeatPassword"
    }
}
