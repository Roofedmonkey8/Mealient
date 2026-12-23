package gq.kirmanak.mealient.ui.recipes.info

import androidx.lifecycle.SavedStateHandle
import dagger.hilt.android.lifecycle.HiltViewModel
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.data.recipes.RecipeShareRepo
import gq.kirmanak.mealient.data.recipes.ShareLink
import gq.kirmanak.mealient.data.recipes.TimelineRepo
import gq.kirmanak.mealient.data.recipes.edit.RecipeEditRepo
import gq.kirmanak.mealient.database.recipe.entity.RecipeAsset
import gq.kirmanak.mealient.database.recipe.entity.RecipeWithSummaryAndIngredientsAndInstructions
import gq.kirmanak.mealient.datasource.api.string
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.ui.common.ActionDialog
import gq.kirmanak.mealient.ui.common.ActionEffect
import gq.kirmanak.mealient.ui.common.ActionsViewModel
import gq.kirmanak.mealient.ui.common.FormField
import gq.kirmanak.mealient.ui.common.FormField.Text.Kind
import gq.kirmanak.mealient.ui.common.MenuAction
import gq.kirmanak.mealient.ui.common.UploadFileFactory
import gq.kirmanak.mealient.ui.common.formatDateTime
import gq.kirmanak.mealient.ui.common.text
import gq.kirmanak.mealient.ui.navArgs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
internal class RecipeMenuViewModel @Inject constructor(
    private val recipeRepo: RecipeRepo,
    private val editRepo: RecipeEditRepo,
    private val shareRepo: RecipeShareRepo,
    private val timelineRepo: TimelineRepo,
    private val uploadFileFactory: UploadFileFactory,
    logger: Logger,
    savedStateHandle: SavedStateHandle,
) : ActionsViewModel(logger) {

    private val recipeId = savedStateHandle.navArgs<RecipeScreenArgs>().recipeId

    private val _changesCount = MutableStateFlow(0)

    /**
     * The recipe has to be reloaded every time the value changes.
     */
    val changesCount: StateFlow<Int> = _changesCount.asStateFlow()

    private suspend fun getRecipe(): RecipeWithSummaryAndIngredientsAndInstructions =
        checkNotNull(recipeRepo.loadRecipeInfo(recipeId)) { "Recipe isn't loaded" }

    private suspend fun getSlug(): String = getRecipe().recipeSummaryEntity.slug

    private fun change(block: suspend (slug: String) -> Unit) = perform {
        block(getSlug())
        _changesCount.update { it + 1 }
    }

    fun onMenuClick(scale: Double) = showMenu(
        R.string.recipe_menu_title,
        R.string.recipe_menu_photo to ::onPhotoClick,
        R.string.recipe_menu_attach to ::onAttachClick,
        R.string.recipe_menu_duplicate to ::onDuplicateClick,
        R.string.recipe_menu_actions to { onActionsClick(scale) },
        R.string.fragment_recipes_delete_recipe_confirm_dialog_title to ::onDeleteClick,
    )

    fun onShareClick() = showMenu(
        R.string.recipe_menu_share,
        R.string.recipe_share_link to {
            perform { sendEffect(ActionEffect.ShareText(shareRepo.createLink(recipeId).url)) }
        },
        R.string.recipe_share_pdf to {
            perform { sendEffect(ActionEffect.ShareFile(shareRepo.exportPdf(getSlug()), "application/pdf")) }
        },
        R.string.recipe_share_json to {
            perform { sendEffect(ActionEffect.ShareFile(shareRepo.exportJson(getSlug()), "application/json")) }
        },
        R.string.recipe_share_manage to ::onManageLinksClick,
    )

    private fun showMenu(title: Int, vararg actions: Pair<Int, () -> Unit>) = showDialog(
        ActionDialog.Menu(text(title), actions.map { (name, onClick) -> MenuAction(text(name), onClick) })
    )

    private fun onManageLinksClick() = perform {
        val links = shareRepo.getLinks(recipeId)
        if (links.isEmpty()) {
            showMessage(text(R.string.recipe_share_no_links))
        } else {
            val actions = links.map { link -> MenuAction(link.describe()) { onLinkClick(link) } }
            showDialog(ActionDialog.Menu(text(R.string.recipe_share_manage), actions))
        }
    }

    private fun ShareLink.describe() = expiresAt
        ?.let { text(R.string.recipe_share_link_expires, formatDateTime(it)) }
        ?: text(url)

    private fun onLinkClick(link: ShareLink) = showMenu(
        R.string.recipe_share_link,
        R.string.recipe_menu_share to { sendEffect(ActionEffect.ShareText(link.url)) },
        R.string.generic_remove to {
            perform(text(R.string.generic_removed)) { shareRepo.deleteLink(link.id) }
        },
    )

    private fun onPhotoClick() = showMenu(
        R.string.recipe_menu_photo,
        R.string.recipe_photo_upload to {
            showForm(
                title = text(R.string.recipe_photo_upload),
                fields = listOf(PHOTO_FIELD.copy(isRequired = true)),
            ) { values ->
                val photo = uploadFileFactory.create(values.string(PHOTO_FIELD.key), "image")
                editRepo.uploadImage(getSlug(), photo)
                _changesCount.update { it + 1 }
            }
        },
        R.string.recipe_photo_url to {
            showForm(
                title = text(R.string.recipe_photo_url),
                fields = listOf(FormField.Text("url", text(R.string.recipe_photo_url_hint), Kind.URL, true)),
            ) { values ->
                editRepo.setImageFromUrl(getSlug(), values.string("url").trim())
                _changesCount.update { it + 1 }
            }
        },
        R.string.generic_remove to { change { editRepo.deleteImage(it) } },
    )

    private fun onAttachClick() = showForm(
        title = text(R.string.recipe_menu_attach),
        fields = listOf(FormField.File("file", text(R.string.generic_choose_file), "*/*", isRequired = true)),
    ) { values ->
        editRepo.uploadAsset(getSlug(), uploadFileFactory.create(values.string("file"), "file"))
        _changesCount.update { it + 1 }
    }

    fun onAssetClick(asset: RecipeAsset) = showDialog(
        ActionDialog.Menu(
            title = text(asset.name),
            actions = listOf(
                MenuAction(text(R.string.recipe_asset_open)) {
                    perform { sendEffect(ActionEffect.OpenUrl(editRepo.getAssetUrl(recipeId, asset.fileName))) }
                },
                MenuAction(text(R.string.generic_remove)) {
                    change { editRepo.deleteAsset(recipeId, asset.fileName) }
                },
            ),
        )
    )

    private fun onDuplicateClick() = perform {
        sendEffect(ActionEffect.OpenRecipe(shareRepo.duplicate(getSlug())))
    }

    private fun onActionsClick(scale: Double) = perform {
        val actions = shareRepo.getRecipeActions()
        if (actions.isEmpty()) {
            showMessage(text(R.string.recipe_actions_empty))
            return@perform
        }
        val menuActions = actions.map { action ->
            MenuAction(text(action.string("title"))) {
                perform {
                    val url = shareRepo.executeAction(action, getRecipe(), scale)
                    if (url == null) showMessage(text(R.string.recipe_action_done))
                    else sendEffect(ActionEffect.OpenUrl(url))
                }
            }
        }
        showDialog(ActionDialog.Menu(text(R.string.recipe_menu_actions), menuActions))
    }

    private fun onDeleteClick() = perform {
        val summary = getRecipe().recipeSummaryEntity
        confirm(
            title = text(R.string.fragment_recipes_delete_recipe_confirm_dialog_title),
            message = text(R.string.fragment_recipes_delete_recipe_confirm_dialog_message, summary.name),
        ) {
            shareRepo.delete(summary)
            sendEffect(ActionEffect.GoBack)
        }
    }

    fun onMadeClick() = showForm(
        title = text(R.string.recipe_action_made),
        fields = listOf(
            FormField.Text("comment", text(R.string.recipe_comment_hint), Kind.MULTILINE),
            PHOTO_FIELD,
        ),
        success = text(R.string.recipe_message_made),
    ) { values ->
        timelineRepo.markAsMade(
            slug = getSlug(),
            recipeId = recipeId,
            comment = values.string("comment"),
            photo = values.string(PHOTO_FIELD.key)
                .takeIf { it.isNotEmpty() }
                ?.let { uploadFileFactory.create(it, "image") },
        )
    }

    companion object {
        private val PHOTO_FIELD = FormField.File("photo", text(R.string.generic_choose_photo), "image/*")
    }
}
