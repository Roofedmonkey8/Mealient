package gq.kirmanak.mealient.data.recipes.impl

import androidx.paging.InvalidatingPagingSourceFactory
import gq.kirmanak.mealient.database.recipe.RecipeStorage
import gq.kirmanak.mealient.logging.Logger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecipePagingSourceFactoryImpl @Inject constructor(
    private val recipeStorage: RecipeStorage,
    private val logger: Logger,
) : RecipePagingSourceFactory {

    private val delegate = InvalidatingPagingSourceFactory {
        logger.d { "Creating paging source" }
        recipeStorage.queryRecipes(null)
    }

    override fun invoke() = delegate.invoke()

    override fun invalidate() = delegate.invalidate()
}