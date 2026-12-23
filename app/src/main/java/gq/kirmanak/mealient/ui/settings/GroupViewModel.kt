package gq.kirmanak.mealient.ui.settings

import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.children
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.api.with
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.FormField.Text.Kind
import gq.kirmanak.mealient.ui.common.LocalizedException
import gq.kirmanak.mealient.ui.common.MenuAction
import gq.kirmanak.mealient.ui.common.Row
import gq.kirmanak.mealient.ui.common.text
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject

@HiltViewModel
internal class GroupViewModel @Inject constructor(
    api: MealieApi,
    logger: Logger,
) : CrudViewModel(api, logger) {

    override suspend fun loadRows(): List<Row> {
        val user = api.getObject("/api/users/self")
        val storage = api.getObject("$PATH/storage")
        return buildList {
            add(
                Row.Item(
                    title = text(user.string("group")),
                    subtitle = text(
                        R.string.group_storage,
                        storage.string("usedStorageStr"),
                        storage.string("totalStorageStr"),
                    ),
                )
            )
            if (user.boolean("canManage")) {
                val path = "$PATH/preferences"
                add(Row.Header(text(R.string.settings_preferences)))
                addAll(toggles(path, api.getObject(path), PREFERENCES))
                addAll(getAiProviders())
            }
            add(Row.Header(text(R.string.household_members)))
            addAll(
                api.getList("$PATH/members").map {
                    Row.Item(title = text(it.string("fullName")), subtitle = text(it.string("username")))
                }
            )
        }
    }

    private suspend fun getAiProviders(): List<Row> {
        val settings = api.getObject(PATH_AI_SETTINGS)
        val providers = settings.children("providers")
        val rows = providers.map { provider ->
            Row.Item(title = text(provider.string("name")), onClick = { onProviderClick(provider) })
        }
        val createRow = addRow(
            title = R.string.ai_create,
            fields = providerFields(isNew = true),
            values = jsonObjectOf(TIMEOUT to "300"),
        ) { api.send(HttpMethod.Post, PATH_AI_PROVIDERS, it.toProvider()) }
        val settingsRow = Row.Item(
            title = text(R.string.ai_settings),
            onClick = { onAiSettingsClick(settings, providers) },
        )
        return listOf(Row.Header(text(R.string.ai_title))) + rows + createRow +
                listOfNotNull(settingsRow.takeIf { providers.isNotEmpty() })
    }

    private fun onProviderClick(summary: JsonObject) {
        val path = "$PATH_AI_PROVIDERS/${summary.string("id")}"
        val name = summary.string("name")
        showItemMenu(
            name = name,
            edit = {
                perform {
                    val provider = api.getObject(path)
                    showEditForm(name, providerFields(isNew = false), provider) {
                        api.send(HttpMethod.Put, path, it.toProvider())
                    }
                }
            },
            delete = { api.send(HttpMethod.Delete, path) },
            MenuAction(text(R.string.generic_test)) {
                perform(text(R.string.generic_test_passed)) {
                    val provider = api.getObject(path)
                    api.send(HttpMethod.Post, "$path/test", provider, isSlow = true).checkSuccess()
                }
            },
        )
    }

    private fun providerFields(isNew: Boolean): List<FormField> = listOf(
        FormField.Text("name", text(R.string.generic_name), isRequired = true),
        FormField.Text(BASE_URL, text(R.string.ai_base_url), Kind.URL, hint = text(R.string.ai_base_url_hint)),
        FormField.Text(
            key = API_KEY,
            label = text(R.string.ai_api_key),
            kind = Kind.PASSWORD,
            isRequired = isNew,
            hint = text(R.string.ai_api_key_hint).takeUnless { isNew },
        ),
        FormField.Text("model", text(R.string.ai_model), isRequired = true),
        FormField.Text(TIMEOUT, text(R.string.ai_timeout), Kind.NUMBER, isRequired = true),
    )

    private fun JsonObject.toProvider(): JsonObject {
        val timeout = string(TIMEOUT).trim().toIntOrNull()?.takeIf { it > 0 }
            ?: throw LocalizedException(text(R.string.recipe_edit_invalid_number, string(TIMEOUT)))
        val url = string(BASE_URL).trim()
        val provider = with(TIMEOUT, JsonPrimitive(timeout))
            .with(BASE_URL, if (url.isEmpty()) JsonNull else JsonPrimitive(url))
        // The old key is kept if there is no new one
        return if (string(API_KEY).isEmpty()) JsonObject(provider - API_KEY) else provider
    }

    private fun onAiSettingsClick(settings: JsonObject, providers: List<JsonObject>) {
        val options = listOf(FormField.Option("", text(R.string.ai_no_provider))) +
                providers.map { FormField.Option(it.string("id"), text(it.string("name"))) }
        showForm(
            title = text(R.string.ai_settings),
            fields = listOf(
                FormField.Choice(PROVIDER_KEYS[0], text(R.string.ai_default_provider), options),
                FormField.Choice(PROVIDER_KEYS[1], text(R.string.ai_image_provider), options),
                FormField.Choice(PROVIDER_KEYS[2], text(R.string.ai_audio_provider), options),
                FormField.Switch(ENRICH, text(R.string.ai_enrich)),
            ),
            values = settings,
        ) { values ->
            val ids = PROVIDER_KEYS.map { key -> key to values.string(key).ifEmpty { null } }
            val body = jsonObjectOf(*ids.toTypedArray(), ENRICH to values.boolean(ENRICH))
            api.send(HttpMethod.Put, PATH_AI_SETTINGS, body)
            refresh()
        }
    }

    companion object {
        private const val PATH = "/api/groups"
        private const val PATH_AI_SETTINGS = "$PATH/ai-providers/settings"
        private const val PATH_AI_PROVIDERS = "$PATH/ai-providers/providers"
        private const val BASE_URL = "baseUrl"
        private const val API_KEY = "apiKey"
        private const val TIMEOUT = "timeout"
        private const val ENRICH = "enrichNonAiImports"
        private val PROVIDER_KEYS = listOf("defaultProviderId", "imageProviderId", "audioProviderId")
        private val PREFERENCES = listOf(
            "privateGroup" to R.string.group_private,
            "showAnnouncements" to R.string.settings_show_announcements,
        )
    }
}
