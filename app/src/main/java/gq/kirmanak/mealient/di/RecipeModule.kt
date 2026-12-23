package gq.kirmanak.mealient.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import gq.kirmanak.mealient.data.browse.BrowseRepo
import gq.kirmanak.mealient.data.browse.BrowseRepoImpl
import gq.kirmanak.mealient.data.mealplan.MealPlanRepo
import gq.kirmanak.mealient.data.mealplan.MealPlanRepoImpl
import gq.kirmanak.mealient.data.network.MealieDataSourceWrapper
import gq.kirmanak.mealient.data.recipes.RecipeActionsRepo
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.data.recipes.impl.*
import gq.kirmanak.mealient.data.recipes.network.RecipeDataSource

@Module
@InstallIn(SingletonComponent::class)
interface RecipeModule {

    @Binds
    fun provideRecipeDataSource(mealieDataSourceWrapper: MealieDataSourceWrapper): RecipeDataSource

    @Binds
    fun provideRecipeRepo(recipeRepoImpl: RecipeRepoImpl): RecipeRepo

    @Binds
    fun bindRecipeActionsRepo(impl: RecipeActionsRepoImpl): RecipeActionsRepo

    @Binds
    fun bindMealPlanRepo(impl: MealPlanRepoImpl): MealPlanRepo

    @Binds
    fun bindBrowseRepo(impl: BrowseRepoImpl): BrowseRepo

    @Binds
    fun bindImageUrlProvider(recipeImageUrlProviderImpl: RecipeImageUrlProviderImpl): RecipeImageUrlProvider

    @Binds
    fun bindRecipePagingSourceFactory(recipePagingSourceFactoryImpl: RecipePagingSourceFactoryImpl): RecipePagingSourceFactory
}