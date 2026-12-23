package gq.kirmanak.mealient.data.recipes.search

import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import gq.kirmanak.mealient.data.recipes.network.RecipeDataSource
import gq.kirmanak.mealient.database.recipe.RecipeStorage
import gq.kirmanak.mealient.database.recipe.entity.RecipeSummaryEntity
import gq.kirmanak.mealient.datasource.MealieDataSource
import gq.kirmanak.mealient.datasource.models.RecipeQuery
import gq.kirmanak.mealient.datasource.runCatchingExceptCancel
import gq.kirmanak.mealient.logging.Logger
import gq.kirmanak.mealient.model_mapper.ModelMapper
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Search performed by the server. It covers all recipes, their ingredients and descriptions,
 * unlike the local storage which only knows the recipes which were already loaded.
 */
@Singleton
class RecipeSearch @Inject constructor(
    private val dataSource: MealieDataSource,
    private val recipeDataSource: RecipeDataSource,
    private val storage: RecipeStorage,
    private val modelMapper: ModelMapper,
    private val logger: Logger,
) {

    private var currentFactory: InvalidatingPagingSourceFactory<Int, RecipeSummaryEntity>? = null

    fun createPager(query: RecipeQuery): Pager<Int, RecipeSummaryEntity> {
        val factory = InvalidatingPagingSourceFactory { createPagingSource(query) }
        currentFactory = factory
        val config = PagingConfig(
            pageSize = PAGE_SIZE,
            initialLoadSize = PAGE_SIZE,
            enablePlaceholders = false,
        )
        return Pager(config = config, pagingSourceFactory = factory)
    }

    fun invalidate() {
        currentFactory?.invalidate()
    }

    internal fun createPagingSource(query: RecipeQuery): PagingSource<Int, RecipeSummaryEntity> =
        SearchPagingSource(query)

    private inner class SearchPagingSource(
        private val query: RecipeQuery,
    ) : PagingSource<Int, RecipeSummaryEntity>() {

        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, RecipeSummaryEntity> {
            val page = params.key ?: FIRST_PAGE
            return runCatchingExceptCancel { loadPage(page) }.getOrElse { error ->
                logger.e(error) { "Can't search for recipes" }
                val offlineResults = if (page == FIRST_PAGE) searchOffline() else emptyList()
                if (offlineResults.isEmpty()) LoadResult.Error(error)
                else LoadResult.Page(offlineResults, prevKey = null, nextKey = null)
            }
        }

        private suspend fun loadPage(page: Int): LoadResult<Int, RecipeSummaryEntity> {
            val recipes = dataSource.requestRecipes(page, PAGE_SIZE, query)
            val favorites = runCatchingExceptCancel { recipeDataSource.getFavoriteRecipeIds().toSet() }
                .getOrDefault(emptySet())
            return LoadResult.Page(
                data = recipes.map { modelMapper.toRecipeSummaryEntity(it, it.remoteId in favorites) },
                prevKey = null,
                nextKey = (page + 1).takeIf { recipes.size == PAGE_SIZE },
            )
        }

        /**
         * Filters aren't available offline, so only a plain search by name is.
         */
        private suspend fun searchOffline(): List<RecipeSummaryEntity> {
            if (query != RecipeQuery(search = query.search, sort = query.sort)) return emptyList()
            val params = LoadParams.Refresh<Int>(null, OFFLINE_LIMIT, placeholdersEnabled = false)
            return when (val result = storage.queryRecipes(query.search).load(params)) {
                is LoadResult.Page -> result.data
                else -> emptyList()
            }
        }

        override fun getRefreshKey(state: PagingState<Int, RecipeSummaryEntity>): Int? = null
    }

    companion object {
        internal const val PAGE_SIZE = 50
        private const val FIRST_PAGE = 1
        private const val OFFLINE_LIMIT = 200
    }
}
