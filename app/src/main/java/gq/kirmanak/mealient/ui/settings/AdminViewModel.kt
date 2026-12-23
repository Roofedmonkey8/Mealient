package gq.kirmanak.mealient.ui.settings

import android.app.Application
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.baseurl.ServerInfoRepo
import gq.kirmanak.mealient.data.recipes.RecipeShareRepo
import gq.kirmanak.mealient.datasource.api.MealieApi
import gq.kirmanak.mealient.datasource.api.boolean
import gq.kirmanak.mealient.datasource.api.children
import gq.kirmanak.mealient.datasource.api.jsonObjectOf
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.datasource.api.with
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.common.ActionDialog
import gq.kirmanak.mealient.ui.common.ActionEffect
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.FormField.Text.Kind
import gq.kirmanak.mealient.ui.common.MenuAction
import gq.kirmanak.mealient.ui.common.Row
import gq.kirmanak.mealient.ui.common.UploadFileFactory
import gq.kirmanak.mealient.ui.common.text
import io.ktor.http.HttpMethod
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonObject
import java.io.File
import javax.inject.Inject

/**
 * Server administration. The server itself checks that the user is an administrator.
 */
@HiltViewModel
internal class AdminViewModel @Inject constructor(
    private val application: Application,
    private val serverInfoRepo: ServerInfoRepo,
    private val uploadFileFactory: UploadFileFactory,
    api: MealieApi,
    logger: Logger,
) : CrudViewModel(api, logger) {

    override suspend fun loadRows(): List<Row> = coroutineScope {
        val overview = async { getOverview() }
        val groups = async { api.getList(PATH_GROUPS) }
        val households = async { api.getList(PATH_HOUSEHOLDS) }
        val users = async { getUsers(households.await()) }
        val backups = async { getBackups() }
        val maintenance = async { getMaintenance() }
        overview.await() +
                users.await() +
                getHouseholds(households.await(), groups.await()) +
                getGroups(groups.await()) +
                backups.await() +
                maintenance.await()
    }

    private suspend fun getOverview(): List<Row> {
        val about = api.getObject("$PATH/about")
        val statistics = api.getObject("$PATH/about/statistics")
        val checks = api.getObject("$PATH/about/check")
        return listOf(
            Row.Item(
                title = text(R.string.admin_version, about.string("version")),
                subtitle = text(R.string.admin_version_latest, about.string("versionLatest"), about.string("dbType")),
            ),
            Row.Item(
                title = text(R.string.admin_statistics),
                subtitle = text(
                    R.string.admin_statistics_details,
                    statistics.string("totalRecipes"),
                    statistics.string("uncategorizedRecipes"),
                    statistics.string("untaggedRecipes"),
                    statistics.string("totalUsers"),
                    statistics.string("totalHouseholds"),
                    statistics.string("totalGroups"),
                ),
            ),
            checkRow(R.string.admin_check_base_url, checks.boolean("baseUrlSet")),
            checkRow(R.string.admin_check_email, checks.boolean("emailReady"), ::onTestEmailClick),
            checkRow(R.string.admin_check_ldap, checks.boolean("ldapReady")),
            checkRow(R.string.admin_check_oidc, checks.boolean("oidcReady")),
        )
    }

    private fun checkRow(name: Int, isReady: Boolean, onClick: (() -> Unit)? = null) = Row.Item(
        title = text(name),
        subtitle = text(if (isReady) R.string.admin_check_ready else R.string.admin_check_not_ready),
        onClick = onClick,
    )

    private fun onTestEmailClick() = showForm(
        title = text(R.string.admin_test_email),
        fields = listOf(FormField.Text("email", text(R.string.user_email), Kind.EMAIL, isRequired = true)),
        success = text(R.string.generic_test_sent),
    ) { api.send(HttpMethod.Post, "$PATH/email", it, isSlow = true).checkSuccess() }

    private suspend fun getUsers(households: List<JsonObject>): List<Row> {
        val users = api.getList(PATH_USERS).map { user ->
            Row.Item(
                title = text(user.string("fullName")),
                subtitle = text("${user.string("email")}\n${user.string("group")} · ${user.string("household")}"),
                onClick = { onUserClick(user, households) },
            )
        }
        val createRow = addRow(
            title = R.string.admin_user_create,
            fields = userFields(households) +
                    FormField.Text("password", text(R.string.fragment_authentication_input_hint_password), Kind.PASSWORD, true),
            values = jsonObjectOf(HOUSEHOLD_ID to households.firstOrNull()?.string("id").orEmpty()),
        ) { api.send(HttpMethod.Post, PATH_USERS, it.withHousehold(households)) }
        val unlockRow = Row.Item(
            title = text(R.string.admin_user_unlock),
            onClick = {
                perform(text(R.string.admin_user_unlocked)) {
                    api.send(HttpMethod.Post, "$PATH_USERS/unlock", parameters = listOf("force" to "true"))
                }
            },
        )
        return listOf(Row.Header(text(R.string.admin_users))) + users + createRow + unlockRow
    }

    private fun userFields(households: List<JsonObject>): List<FormField> = listOf(
        FormField.Text("fullName", text(R.string.user_full_name), isRequired = true),
        FormField.Text("username", text(R.string.user_username), isRequired = true),
        FormField.Text("email", text(R.string.user_email), Kind.EMAIL, isRequired = true),
        FormField.Choice(
            key = HOUSEHOLD_ID,
            label = text(R.string.household_title),
            options = households.map {
                FormField.Option(it.string("id"), text("${it.string("name")} (${it.string("group")})"))
            },
        ),
    ) + HouseholdViewModel.PERMISSION_FIELDS + FormField.Switch("admin", text(R.string.user_admin))

    /**
     * The server expects names of the group and the household.
     */
    private fun JsonObject.withHousehold(households: List<JsonObject>): JsonObject {
        val household = households.find { it.string("id") == string(HOUSEHOLD_ID) } ?: return this
        return with("household", household.string("name")).with("group", household.string("group"))
    }

    private fun onUserClick(user: JsonObject, households: List<JsonObject>) {
        val name = user.string("fullName")
        val path = "$PATH_USERS/${user.string("id")}"
        showItemMenu(
            name = name,
            edit = {
                showEditForm(name, userFields(households), user) {
                    api.send(HttpMethod.Put, path, it.withHousehold(households))
                }
            },
            delete = { api.send(HttpMethod.Delete, path) },
            MenuAction(text(R.string.admin_reset_password)) { onResetPasswordClick(user) },
        )
    }

    private fun onResetPasswordClick(user: JsonObject) = perform {
        val body = jsonObjectOf("email" to user.string("email"))
        val response = api.send(HttpMethod.Post, "$PATH_USERS/password-reset-token", body) as JsonObject
        val baseUrl = checkNotNull(serverInfoRepo.getUrl()).trimEnd('/')
        showDialog(
            ActionDialog.Copy(
                title = text(R.string.admin_reset_password),
                message = text(R.string.admin_reset_password_message, user.string("fullName")),
                value = "$baseUrl/reset-password/?token=${response.string("token")}",
            )
        )
    }

    private fun getHouseholds(households: List<JsonObject>, groups: List<JsonObject>): List<Row> {
        val rows = households.map { household ->
            Row.Item(
                title = text(household.string("name")),
                subtitle = text(household.string("group")),
                onClick = { onNamedItemClick(PATH_HOUSEHOLDS, household) },
            )
        }
        val createRow = addRow(
            title = R.string.admin_household_create,
            fields = listOf(
                NAME_FIELD,
                FormField.Choice(
                    key = "groupId",
                    label = text(R.string.group_title),
                    options = groups.map { FormField.Option(it.string("id"), text(it.string("name"))) },
                ),
            ),
            values = jsonObjectOf("groupId" to groups.firstOrNull()?.string("id").orEmpty()),
        ) { api.send(HttpMethod.Post, PATH_HOUSEHOLDS, it) }
        return listOf(Row.Header(text(R.string.admin_households))) + rows + createRow
    }

    private fun getGroups(groups: List<JsonObject>): List<Row> {
        val rows = groups.map { group ->
            Row.Item(title = text(group.string("name")), onClick = { onNamedItemClick(PATH_GROUPS, group) })
        }
        val createRow = addRow(R.string.admin_group_create, listOf(NAME_FIELD)) {
            api.send(HttpMethod.Post, PATH_GROUPS, it)
        }
        return listOf(Row.Header(text(R.string.admin_groups))) + rows + createRow
    }

    private fun onNamedItemClick(path: String, item: JsonObject) {
        val name = item.string("name")
        val itemPath = "$path/${item.string("id")}"
        showItemMenu(
            name = name,
            edit = {
                showEditForm(name, listOf(NAME_FIELD), item) { api.send(HttpMethod.Put, itemPath, it) }
            },
            delete = { api.send(HttpMethod.Delete, itemPath) },
        )
    }

    private suspend fun getBackups(): List<Row> {
        val rows = api.getObject(PATH_BACKUPS).children("imports").map { backup ->
            Row.Item(
                title = text(backup.string("name")),
                subtitle = text(backup.string("size")),
                onClick = { onBackupClick(backup.string("name")) },
            )
        }
        val createRow = Row.Item(
            title = text(R.string.admin_backup_create),
            onClick = {
                change(text(R.string.admin_backup_created)) {
                    api.send(HttpMethod.Post, PATH_BACKUPS, isSlow = true)
                }
            },
        )
        val uploadRow = addRow(
            title = R.string.admin_backup_upload,
            fields = listOf(
                FormField.File("file", text(R.string.generic_choose_file), "application/zip", isRequired = true),
            ),
        ) {
            val archive = uploadFileFactory.create(it.string("file"), "archive")
            api.upload(HttpMethod.Post, "$PATH_BACKUPS/upload", emptyList(), listOf(archive))
        }
        return listOf(Row.Header(text(R.string.admin_backups))) + rows + createRow + uploadRow
    }

    private fun onBackupClick(name: String) {
        val path = "$PATH_BACKUPS/$name"
        showItemMenu(
            name = name,
            edit = null,
            delete = { api.send(HttpMethod.Delete, path) },
            MenuAction(text(R.string.admin_backup_download)) {
                perform { sendEffect(ActionEffect.ShareFile(downloadBackup(path, name), "application/zip")) }
            },
            MenuAction(text(R.string.admin_backup_restore)) {
                confirm(
                    title = text(R.string.admin_backup_restore),
                    message = text(R.string.admin_backup_restore_message, name),
                    success = text(R.string.admin_backup_restored),
                ) { api.send(HttpMethod.Post, "$path/restore", isSlow = true) }
            },
        )
    }

    private suspend fun downloadBackup(path: String, name: String): File {
        val directory = File(application.cacheDir, RecipeShareRepo.EXPORTS_DIRECTORY).apply { mkdirs() }
        val file = File(directory, File(name).name)
        val token = api.getObject(path).string("fileToken")
        api.download("/api/utils/download", file, listOf("token" to token))
        return file
    }

    private suspend fun getMaintenance(): List<Row> {
        val summary = api.getObject(PATH_MAINTENANCE)
        val summaryRow = Row.Item(
            title = text(R.string.admin_storage, summary.string("dataDirSize")),
            subtitle = text(
                R.string.admin_cleanable,
                summary.string("cleanableImages"),
                summary.string("cleanableDirs"),
            ),
        )
        val cleanRows = listOf(
            "images" to R.string.admin_clean_images,
            "temp" to R.string.admin_clean_temp,
            "recipe-folders" to R.string.admin_clean_folders,
        ).map { (target, name) ->
            Row.Item(
                title = text(name),
                onClick = {
                    confirm(text(name), text(R.string.admin_clean_message), text(R.string.admin_cleaned)) {
                        api.send(HttpMethod.Post, "$PATH_MAINTENANCE/clean/$target", isSlow = true)
                        refresh()
                    }
                },
            )
        }
        return listOf(Row.Header(text(R.string.admin_maintenance)), summaryRow) + cleanRows
    }

    companion object {
        private const val PATH = "/api/admin"
        private const val PATH_USERS = "$PATH/users"
        private const val PATH_GROUPS = "$PATH/groups"
        private const val PATH_HOUSEHOLDS = "$PATH/households"
        private const val PATH_BACKUPS = "$PATH/backups"
        private const val PATH_MAINTENANCE = "$PATH/maintenance"
        private const val HOUSEHOLD_ID = "householdId"
        private val NAME_FIELD = FormField.Text("name", text(R.string.generic_name), isRequired = true)
    }
}
