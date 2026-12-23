package gq.kirmanak.mealient.model_mapper

import gq.kirmanak.mealient.database.recipe.entity.IngredientFormat
import gq.kirmanak.mealient.database.recipe.entity.Nutrient
import gq.kirmanak.mealient.database.recipe.entity.RecipeAsset
import gq.kirmanak.mealient.database.recipe.entity.RecipeDetails
import gq.kirmanak.mealient.database.recipe.entity.RecipeEntity
import gq.kirmanak.mealient.database.recipe.entity.RecipeIngredientEntity
import gq.kirmanak.mealient.database.recipe.entity.RecipeInstructionEntity
import gq.kirmanak.mealient.database.recipe.entity.RecipeNote
import gq.kirmanak.mealient.database.recipe.entity.RecipeSummaryEntity
import gq.kirmanak.mealient.datasource.models.AddRecipeInfo
import gq.kirmanak.mealient.datasource.models.AddRecipeIngredient
import gq.kirmanak.mealient.datasource.models.AddRecipeIngredientInfo
import gq.kirmanak.mealient.datasource.models.AddRecipeInstruction
import gq.kirmanak.mealient.datasource.models.AddRecipeInstructionInfo
import gq.kirmanak.mealient.datasource.models.AddRecipeSettings
import gq.kirmanak.mealient.datasource.models.AddRecipeSettingsInfo
import gq.kirmanak.mealient.datasource.models.CreateRecipeRequest
import gq.kirmanak.mealient.datasource.models.GetRecipeIngredientResponse
import gq.kirmanak.mealient.datasource.models.GetRecipeInstructionResponse
import gq.kirmanak.mealient.datasource.models.GetRecipeNutritionResponse
import gq.kirmanak.mealient.datasource.models.GetRecipeResponse
import gq.kirmanak.mealient.datasource.models.GetRecipeSummaryResponse
import gq.kirmanak.mealient.datasource.models.UpdateRecipeRequest
import gq.kirmanak.mealient.datastore.recipe.AddRecipeDraft
import kotlinx.datetime.LocalDate
import java.util.UUID
import javax.inject.Inject

class ModelMapperImpl @Inject constructor() : ModelMapper {


    override fun toRecipeEntity(getRecipeResponse: GetRecipeResponse) = RecipeEntity(
        remoteId = getRecipeResponse.remoteId,
        recipeYield = getRecipeResponse.recipeYield,
        disableAmounts = false, // removed from the API
        details = toRecipeDetails(getRecipeResponse),
    )

    /**
     * The server has both a duration and a free text for every time.
     */
    private fun formatTime(seconds: Int?, text: String?): String? {
        val minutes = (seconds ?: 0) / 60
        return listOfNotNull(
            (minutes / 60).takeIf { it > 0 }?.let { "$it h" },
            (minutes % 60).takeIf { it > 0 }?.let { "$it min" },
            text?.trim(),
        ).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { null }
    }

    private fun toRecipeDetails(recipe: GetRecipeResponse) = RecipeDetails(
        servings = recipe.recipeServings,
        yieldQuantity = recipe.recipeYieldQuantity,
        totalTime = formatTime(recipe.totalTimeSeconds, recipe.totalTime),
        prepTime = formatTime(recipe.prepTimeSeconds, recipe.prepTime),
        performTime = formatTime(recipe.performTimeSeconds, recipe.performTime),
        originalUrl = recipe.originalUrl,
        categories = recipe.categories.map { it.name },
        tags = recipe.tags.map { it.name },
        tools = recipe.tools.map { it.name },
        notes = recipe.notes.map { RecipeNote(title = it.title, text = it.text) },
        nutrition = recipe.nutrition
            ?.takeIf { recipe.settings?.showNutrition == true }
            ?.let { toNutrition(it) }
            .orEmpty(),
        areCommentsEnabled = recipe.settings?.disableComments == false,
        assets = recipe.assets.mapNotNull { asset ->
            asset.fileName?.let { RecipeAsset(name = asset.name, fileName = it) }
        },
    )

    private fun toNutrition(nutrition: GetRecipeNutritionResponse): Map<Nutrient, String> = listOf(
        Nutrient.CALORIES to nutrition.calories,
        Nutrient.CARBOHYDRATES to nutrition.carbohydrates,
        Nutrient.CHOLESTEROL to nutrition.cholesterol,
        Nutrient.FAT to nutrition.fat,
        Nutrient.FIBER to nutrition.fiber,
        Nutrient.PROTEIN to nutrition.protein,
        Nutrient.SATURATED_FAT to nutrition.saturatedFat,
        Nutrient.SODIUM to nutrition.sodium,
        Nutrient.SUGAR to nutrition.sugar,
        Nutrient.TRANS_FAT to nutrition.transFat,
        Nutrient.UNSATURATED_FAT to nutrition.unsaturatedFat,
    ).mapNotNull { (nutrient, value) ->
        value?.takeUnless { it.isBlank() }?.let { nutrient to it }
    }.toMap()

    override fun toRecipeSummaryEntity(
        recipe: GetRecipeResponse,
        isFavorite: Boolean,
    ) = RecipeSummaryEntity(
        remoteId = recipe.remoteId,
        name = recipe.name,
        slug = recipe.slug,
        description = recipe.description,
        dateAdded = recipe.dateAdded ?: LocalDate.fromEpochDays(0),
        imageId = recipe.remoteId,
        isFavorite = isFavorite,
        imageVersion = recipe.imageVersion,
    )

    override fun toRecipeIngredientEntity(
        ingredientResponse: GetRecipeIngredientResponse,
        recipeId: String
    ) = RecipeIngredientEntity(
        id = ingredientResponse.referenceId,
        recipeId = recipeId,
        note = ingredientResponse.note,
        food = ingredientResponse.food?.name,
        unit = ingredientResponse.unit?.name,
        quantity = ingredientResponse.quantity,
        display = ingredientResponse.display,
        title = ingredientResponse.title,
        isFood = true, // ingredientResponse.isFood,
        disableAmount = false, // ingredientResponse.disableAmount,
        format = toIngredientFormat(ingredientResponse),
    )

    private fun toIngredientFormat(ingredient: GetRecipeIngredientResponse): IngredientFormat {
        val unit = ingredient.unit
        val abbreviation = unit?.abbreviation?.takeIf { unit.useAbbreviation && it.isNotBlank() }
        val unitPlural = if (abbreviation == null) unit?.pluralName else unit.pluralAbbreviation
        return IngredientFormat(
            unit = abbreviation ?: unit?.name,
            unitPlural = unitPlural?.takeUnless { it.isBlank() },
            food = ingredient.food?.name,
            foodPlural = ingredient.food?.pluralName?.takeUnless { it.isBlank() },
            useFraction = unit?.fraction ?: true,
        )
    }

    override fun toRecipeInstructionEntity(
        instructionResponse: GetRecipeInstructionResponse,
        recipeId: String
    ) = RecipeInstructionEntity(
        id = instructionResponse.id,
        recipeId = recipeId,
        text = instructionResponse.text,
        title = instructionResponse.title,
    )

    override fun toRecipeSummaryEntity(
        recipeSummaryInfo: GetRecipeSummaryResponse,
        isFavorite: Boolean
    ) =
        RecipeSummaryEntity(
            remoteId = recipeSummaryInfo.remoteId,
            name = recipeSummaryInfo.name,
            slug = recipeSummaryInfo.slug,
            description = recipeSummaryInfo.description,
            dateAdded = recipeSummaryInfo.dateAdded ?: LocalDate.fromEpochDays(0),
            imageId = recipeSummaryInfo.remoteId,
            isFavorite = isFavorite,
            imageVersion = recipeSummaryInfo.imageVersion,
        )

    override fun toAddRecipeInfo(addRecipeDraft: AddRecipeDraft) = AddRecipeInfo(
        name = addRecipeDraft.recipeName,
        description = addRecipeDraft.recipeDescription,
        recipeYield = addRecipeDraft.recipeYield,
        recipeIngredient = addRecipeDraft.recipeIngredients.map { AddRecipeIngredientInfo(note = it) },
        recipeInstructions = addRecipeDraft.recipeInstructions.map { AddRecipeInstructionInfo(text = it) },
        settings = AddRecipeSettingsInfo(
            public = addRecipeDraft.isRecipePublic,
            disableComments = addRecipeDraft.areCommentsDisabled,
        )
    )

    override fun toDraft(addRecipeInfo: AddRecipeInfo): AddRecipeDraft = AddRecipeDraft(
        recipeName = addRecipeInfo.name,
        recipeDescription = addRecipeInfo.description,
        recipeYield = addRecipeInfo.recipeYield,
        recipeInstructions = addRecipeInfo.recipeInstructions.map { it.text },
        recipeIngredients = addRecipeInfo.recipeIngredient.map { it.note },
        isRecipePublic = addRecipeInfo.settings.public,
        areCommentsDisabled = addRecipeInfo.settings.disableComments,
    )


    override fun toCreateRequest(addRecipeInfo: AddRecipeInfo) = CreateRecipeRequest(
        name = addRecipeInfo.name,
    )

    override fun toUpdateRequest(addRecipeInfo: AddRecipeInfo) = UpdateRecipeRequest(
        description = addRecipeInfo.description,
        recipeYield = addRecipeInfo.recipeYield,
        recipeIngredient = addRecipeInfo.recipeIngredient.map { toIngredient(it) },
        recipeInstructions = addRecipeInfo.recipeInstructions.map { toInstruction(it) },
        settings = toSettings(addRecipeInfo.settings),
    )

    override fun toSettings(addRecipeSettingsInfo: AddRecipeSettingsInfo) = AddRecipeSettings(
        disableComments = addRecipeSettingsInfo.disableComments,
        public = addRecipeSettingsInfo.public,
    )

    override fun toIngredient(addRecipeIngredientInfo: AddRecipeIngredientInfo) =
        AddRecipeIngredient(
            id = UUID.randomUUID().toString(),
            note = addRecipeIngredientInfo.note,
        )

    override fun toInstruction(addRecipeInstructionInfo: AddRecipeInstructionInfo) =
        AddRecipeInstruction(
            id = UUID.randomUUID().toString(),
            text = addRecipeInstructionInfo.text,
            ingredientReferences = emptyList(),
        )


}