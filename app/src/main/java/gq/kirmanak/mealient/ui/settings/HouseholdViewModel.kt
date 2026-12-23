package gq.kirmanak.mealient.ui.settings

import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.baseurl.ServerInfoRepo
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.child
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.api.with
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.common.ActionDialog
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.FormField.Text.Kind
import gq.kirmanak.mealient.ui.common.LocalizedException
import gq.kirmanak.mealient.ui.common.MenuAction
import gq.kirmanak.mealient.ui.common.Row
import gq.kirmanak.mealient.ui.common.strings
import gq.kirmanak.mealient.ui.common.text
import gq.kirmanak.mealient.ui.common.toJson
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
internal class HouseholdViewModel @Inject constructor(
    api: MealieApi,
    private val serverInfoRepo: ServerInfoRepo,
    logger: Logger,
) : CrudViewModel(api, logger) {

    override suspend fun loadRows(): List<Row> {
        val user = api.getObject("/api/users/self")
        val isManager = user.boolean("canManageHousehold")
        return buildList {
            addAll(getOverview())
            if (isManager) addAll(getPreferences())
            if (user.boolean("canManage")) addAll(getMembers(user))
            if (user.boolean("canInvite")) addAll(getInvitations(user))
            if (isManager) {
                addAll(getWebhooks())
                addAll(getNotifiers())
            }
            addAll(getRecipeActions(user.boolean("canOrganize")))
        }
    }

    private suspend fun getOverview(): List<Row> {
        val household = api.getObject("$PATH/self")
        val statistics = api.getObject("$PATH/statistics")
        return listOf(
            Row.Item(
                title = text(household.string("name")),
                subtitle = text(
                    R.string.household_statistics,
                    statistics.string("totalRecipes"),
                    statistics.string("totalUsers"),
                    statistics.string("totalCategories"),
                    statistics.string("totalTags"),
                    statistics.string("totalTools"),
                ),
            )
        )
    }

    private suspend fun getPreferences(): List<Row> {
        val path = "$PATH/preferences"
        val preferences = api.getObject(path)
        val firstDay = preferences.string(FIRST_DAY).toIntOrNull() ?: 0
        val firstDayRow = Row.Item(
            title = text(R.string.household_first_day),
            subtitle = text(getDayName(firstDay)),
            onClick = {
                showEditForm(
                    name = getDayName(firstDay),
                    fields = listOf(
                        FormField.Choice(
                            key = FIRST_DAY,
                            label = text(R.string.household_first_day),
                            options = (0..6).map { FormField.Option(it.toString(), text(getDayName(it))) },
                        )
                    ),
                    values = jsonObjectOf(FIRST_DAY to firstDay.toString()),
                ) { values ->
                    val day = JsonPrimitive(values.string(FIRST_DAY).toInt())
                    api.send(HttpMethod.Put, path, preferences.with(FIRST_DAY, day))
                }
            },
        )
        return listOf(Row.Header(text(R.string.settings_preferences)), firstDayRow) +
                toggles(path, preferences, PREFERENCES)
    }

    /**
     * The server counts days from Sunday.
     */
    private fun getDayName(day: Int): String =
        DayOfWeek.SUNDAY.plus(day.toLong()).getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())

    private suspend fun getMembers(user: JsonObject): List<Row> {
        val members = api.getList("$PATH/members").map { member ->
            val isSelf = member.string("id") == user.string("id")
            Row.Item(
                title = text(member.string("fullName")),
                subtitle = text(member.string("email")),
                // The server doesn't let users change their own permissions
                onClick = { onMemberClick(member) }.takeUnless { isSelf },
            )
        }
        return listOf(Row.Header(text(R.string.household_members))) + members
    }

    private fun onMemberClick(member: JsonObject) = showEditForm(
        name = member.string("fullName"),
        fields = PERMISSION_FIELDS,
        values = member,
    ) { values ->
        val permissions = PERMISSION_FIELDS.map { it.key to values.boolean(it.key) }
        val body = jsonObjectOf("userId" to member.string("id"), *permissions.toTypedArray())
        api.send(HttpMethod.Put, "$PATH/permissions", body)
    }

    private suspend fun getInvitations(user: JsonObject): List<Row> {
        // Only administrators can see existing invitations
        val invitations = if (user.boolean("admin")) api.getList(PATH_INVITATIONS) else emptyList()
        val rows = invitations.map { invitation ->
            Row.Item(
                title = text(R.string.invitations_uses_left, invitation.string("usesLeft")),
                subtitle = text(invitation.string("token")),
                onClick = { perform { showInvitation(invitation) } },
            )
        }
        val createRow = addRow(
            title = R.string.invitations_create,
            fields = listOf(
                FormField.Text(USES, text(R.string.invitations_uses), Kind.NUMBER, isRequired = true),
                FormField.Text(EMAIL, text(R.string.invitations_email), Kind.EMAIL),
            ),
            values = jsonObjectOf(USES to "1"),
        ) { values ->
            val uses = values.string(USES).trim().toIntOrNull()?.takeIf { it > 0 }
                ?: throw LocalizedException(text(R.string.recipe_edit_invalid_number, values.string(USES)))
            val invitation = api.send(HttpMethod.Post, PATH_INVITATIONS, jsonObjectOf(USES to uses)) as JsonObject
            showInvitation(invitation)
            val email = values.string(EMAIL).trim()
            if (email.isNotEmpty()) {
                val body = jsonObjectOf(EMAIL to email, "token" to invitation.string("token"))
                api.send(HttpMethod.Post, "$PATH_INVITATIONS/email", body, isSlow = true).checkSuccess()
            }
        }
        return listOf(Row.Header(text(R.string.invitations_title))) + rows + createRow
    }

    private suspend fun showInvitation(invitation: JsonObject) {
        val baseUrl = checkNotNull(serverInfoRepo.getUrl()).trimEnd('/')
        showDialog(
            ActionDialog.Copy(
                title = text(R.string.invitations_title),
                message = text(R.string.invitations_message),
                value = "$baseUrl/register?token=${invitation.string("token")}",
            )
        )
    }

    private suspend fun getWebhooks(): List<Row> {
        val webhooks = api.getList(PATH_WEBHOOKS).map { webhook ->
            val time = convertTime(webhook.string(TIME), fromUtc = true)
            Row.Item(
                title = text(webhook.string("name")),
                subtitle = text("$time · ${webhook.string("url")}"),
                onClick = { onWebhookClick(webhook.with(TIME, time)) },
            )
        }
        val createRow = addRow(
            title = R.string.webhooks_create,
            fields = WEBHOOK_FIELDS,
            values = jsonObjectOf("enabled" to true, "webhookType" to "mealplan"),
        ) { api.send(HttpMethod.Post, PATH_WEBHOOKS, it.with(TIME, convertTime(it.string(TIME), fromUtc = false))) }
        return listOf(Row.Header(text(R.string.webhooks_title))) + webhooks + createRow
    }

    private fun onWebhookClick(webhook: JsonObject) {
        val path = "$PATH_WEBHOOKS/${webhook.string("id")}"
        showItemMenu(
            name = webhook.string("name"),
            edit = {
                showEditForm(webhook.string("name"), WEBHOOK_FIELDS, webhook) {
                    val time = convertTime(it.string(TIME), fromUtc = false)
                    api.send(HttpMethod.Put, path, it.with(TIME, time))
                }
            },
            delete = { api.send(HttpMethod.Delete, path) },
            testAction("$path/test"),
        )
    }

    private fun testAction(path: String) = MenuAction(text(R.string.generic_test)) {
        perform(text(R.string.generic_test_sent)) { api.send(HttpMethod.Post, path, isSlow = true) }
    }

    private suspend fun getNotifiers(): List<Row> {
        val notifiers = api.getList(PATH_NOTIFIERS).map { notifier ->
            Row.Item(
                title = text(notifier.string("name")),
                subtitle = text(
                    if (notifier.boolean("enabled")) R.string.generic_enabled else R.string.generic_disabled
                ),
                onClick = { onNotifierClick(notifier) },
            )
        }
        val createRow = addRow(
            title = R.string.notifiers_create,
            fields = listOf(
                FormField.Text("name", text(R.string.generic_name), isRequired = true),
                FormField.Text(APPRISE_URL, text(R.string.notifiers_url), Kind.URL, isRequired = true),
            ),
        ) { api.send(HttpMethod.Post, PATH_NOTIFIERS, it) }
        return listOf(Row.Header(text(R.string.notifiers_title))) + notifiers + createRow
    }

    private fun onNotifierClick(notifier: JsonObject) {
        val path = "$PATH_NOTIFIERS/${notifier.string("id")}"
        val events = NOTIFIER_EVENTS.map { it.first }
        val values = notifier.with(EVENTS, events.filter { notifier.boolean("options.$it") }.toJson())
        showItemMenu(
            name = notifier.string("name"),
            edit = {
                showEditForm(
                    name = notifier.string("name"),
                    fields = listOf(
                        FormField.Text("name", text(R.string.generic_name), isRequired = true),
                        FormField.Text(
                            key = APPRISE_URL,
                            label = text(R.string.notifiers_url),
                            kind = Kind.URL,
                            hint = text(R.string.notifiers_url_hint),
                        ),
                        FormField.Switch("enabled", text(R.string.generic_enabled)),
                        FormField.MultiChoice(
                            key = EVENTS,
                            label = text(R.string.notifiers_events),
                            options = NOTIFIER_EVENTS.map { (key, name) -> FormField.Option(key, text(name)) },
                        ),
                    ),
                    values = values,
                ) { result ->
                    val selected = result.strings(EVENTS)
                    val options = events.associateWith { JsonPrimitive(it in selected) }
                    val url = result.string(APPRISE_URL).trim()
                    val body = JsonObject(result - EVENTS)
                        .with("options", JsonObject(notifier.child("options").orEmpty() + options))
                        // The server never returns the URL and keeps the old one if there is none
                        .with(APPRISE_URL, if (url.isEmpty()) JsonNull else JsonPrimitive(url))
                    api.send(HttpMethod.Put, path, body)
                }
            },
            delete = { api.send(HttpMethod.Delete, path) },
            testAction("$path/test"),
        )
    }

    private suspend fun getRecipeActions(isEditable: Boolean): List<Row> {
        val actions = api.getList(PATH_ACTIONS).map { action ->
            Row.Item(
                title = text(action.string("title")),
                subtitle = text(action.string("url")),
                onClick = { onRecipeActionClick(action) }.takeIf { isEditable },
            )
        }
        val createRow = addRow(
            title = R.string.recipe_actions_create,
            fields = RECIPE_ACTION_FIELDS,
            values = jsonObjectOf("actionType" to "link"),
        ) { api.send(HttpMethod.Post, PATH_ACTIONS, it) }
        if (actions.isEmpty() && !isEditable) return emptyList()
        return listOf(Row.Header(text(R.string.recipe_menu_actions))) + actions +
                listOfNotNull(createRow.takeIf { isEditable })
    }

    private fun onRecipeActionClick(action: JsonObject) {
        val path = "$PATH_ACTIONS/${action.string("id")}"
        val name = action.string("title")
        showItemMenu(
            name = name,
            edit = {
                showEditForm(name, RECIPE_ACTION_FIELDS, action) { api.send(HttpMethod.Put, path, it) }
            },
            delete = { api.send(HttpMethod.Delete, path) },
        )
    }

    companion object {
        private const val PATH = "/api/households"
        private const val PATH_INVITATIONS = "$PATH/invitations"
        private const val PATH_WEBHOOKS = "$PATH/webhooks"
        private const val PATH_NOTIFIERS = "$PATH/events/notifications"
        private const val PATH_ACTIONS = "$PATH/recipe-actions"
        private const val FIRST_DAY = "firstDayOfWeek"
        private const val USES = "uses"
        private const val EMAIL = "email"
        private const val TIME = "scheduledTime"
        private const val APPRISE_URL = "appriseUrl"
        private const val EVENTS = "events"

        private val PREFERENCES = listOf(
            "privateHousehold" to R.string.household_private,
            "lockRecipeEditsFromOtherHouseholds" to R.string.household_lock_recipes,
            "showAnnouncements" to R.string.settings_show_announcements,
            "recipePublic" to R.string.household_recipe_public,
            "recipeShowNutrition" to R.string.household_recipe_nutrition,
            "recipeShowAssets" to R.string.household_recipe_assets,
            "recipeLandscapeView" to R.string.household_recipe_landscape,
            "recipeDisableComments" to R.string.household_recipe_comments,
        )

        val PERMISSION_FIELDS: List<FormField> = listOf(
            FormField.Switch("canManageHousehold", text(R.string.user_can_manage_household)),
            FormField.Switch("canManage", text(R.string.user_can_manage)),
            FormField.Switch("canInvite", text(R.string.user_can_invite)),
            FormField.Switch("canOrganize", text(R.string.user_can_organize)),
        )

        private val WEBHOOK_FIELDS = listOf(
            FormField.Text("name", text(R.string.generic_name), isRequired = true),
            FormField.Text("url", text(R.string.webhooks_url), Kind.URL, isRequired = true),
            FormField.Text(TIME, text(R.string.webhooks_time), isRequired = true),
            FormField.Switch("enabled", text(R.string.generic_enabled)),
        )

        private val RECIPE_ACTION_FIELDS = listOf(
            FormField.Text("title", text(R.string.generic_name), isRequired = true),
            FormField.Text(
                key = "url",
                label = text(R.string.recipe_actions_url),
                kind = Kind.URL,
                isRequired = true,
                hint = text(R.string.recipe_actions_url_hint),
            ),
            FormField.Choice(
                key = "actionType",
                label = text(R.string.recipe_actions_type),
                options = listOf(
                    FormField.Option("link", text(R.string.recipe_actions_type_link)),
                    FormField.Option("post", text(R.string.recipe_actions_type_post)),
                ),
            ),
        )

        private val NOTIFIER_EVENTS = listOf(
            "recipeCreated" to R.string.event_recipe_created,
            "recipeUpdated" to R.string.event_recipe_updated,
            "recipeDeleted" to R.string.event_recipe_deleted,
            "userSignup" to R.string.event_user_signup,
            "mealplanEntryCreated" to R.string.event_mealplan_created,
            "mealplanEntryUpdated" to R.string.event_mealplan_updated,
            "mealplanEntryDeleted" to R.string.event_mealplan_deleted,
            "shoppingListCreated" to R.string.event_shopping_list_created,
            "shoppingListUpdated" to R.string.event_shopping_list_updated,
            "shoppingListDeleted" to R.string.event_shopping_list_deleted,
            "cookbookCreated" to R.string.event_cookbook_created,
            "cookbookUpdated" to R.string.event_cookbook_updated,
            "cookbookDeleted" to R.string.event_cookbook_deleted,
            "tagCreated" to R.string.event_tag_created,
            "tagUpdated" to R.string.event_tag_updated,
            "tagDeleted" to R.string.event_tag_deleted,
            "categoryCreated" to R.string.event_category_created,
            "categoryUpdated" to R.string.event_category_updated,
            "categoryDeleted" to R.string.event_category_deleted,
            "labelCreated" to R.string.event_label_created,
            "labelUpdated" to R.string.event_label_updated,
            "labelDeleted" to R.string.event_label_deleted,
        )

        /**
         * The server runs webhooks by UTC time.
         */
        fun convertTime(
            time: String,
            fromUtc: Boolean,
            zone: ZoneId = ZoneId.systemDefault(),
            now: Instant = Instant.now(),
        ): String {
            val parsed = try {
                LocalTime.parse(time.trim().let { if (it.indexOf(':') == 1) "0$it" else it })
            } catch (e: DateTimeParseException) {
                throw LocalizedException(text(R.string.webhooks_invalid_time, time))
            }
            val from = if (fromUtc) ZoneOffset.UTC else zone
            val to = if (fromUtc) zone else ZoneOffset.UTC
            return now.atZone(from).with(parsed).withZoneSameInstant(to).toLocalTime().let {
                "%02d:%02d".format(Locale.ROOT, it.hour, it.minute)
            }
        }
    }
}
