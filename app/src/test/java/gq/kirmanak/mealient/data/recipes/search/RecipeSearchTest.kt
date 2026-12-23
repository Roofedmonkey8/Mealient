package gq.kirmanak.mealient.data.recipes.search

import androidx.paging.PagingSource
import androidx.paging.PagingSource.LoadResult
import com.google.common.truth.Truth.assertThat
import gq.kirmanak.mealient.data.recipes.network.RecipeDataSource
import gq.kirmanak.mealient.database.CAKE_RECIPE_SUMMARY_ENTITY
import gq.kirmanak.mealient.database.recipe.RecipeStorage
import gq.kirmanak.mealient.database.recipe.entity.RecipeSummaryEntity
import gq.kirmanak.mealient.datasource.MealieDataSource
import gq.kirmanak.mealient.datasource.models.RecipeQuery
import gq.kirmanak.mealient.datasource_test.RECIPE_SUMMARY_CAKE
import gq.kirmanak.mealient.model_mapper.ModelMapperImpl
import gq.kirmanak.mealient.test.BaseUnitTest
import io.mockk.coEvery
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.io.IOException

class RecipeSearchTest : BaseUnitTest() {

    @MockK
    lateinit var dataSource: MealieDataSource

    @MockK
    lateinit var recipeDataSource: RecipeDataSource

    @MockK
    lateinit var storage: RecipeStorage

    private lateinit var subject: RecipeSearch

    @Before
    override fun setUp() {
        super.setUp()
        subject = RecipeSearch(dataSource, recipeDataSource, storage, ModelMapperImpl(), logger)
        coEvery { recipeDataSource.getFavoriteRecipeIds() } returns listOf(RECIPE_SUMMARY_CAKE.remoteId)
        val localSource = mockk<PagingSource<Int, RecipeSummaryEntity>>()
        coEvery { localSource.load(any()) } returns LoadResult.Page(listOf(CAKE_RECIPE_SUMMARY_ENTITY), null, null)
        every { storage.queryRecipes("cake") } returns localSource
    }

    private suspend fun load(query: RecipeQuery, page: Int? = null) = subject.createPagingSource(query)
        .load(PagingSource.LoadParams.Refresh(page, RecipeSearch.PAGE_SIZE, false))

    @Test
    fun `when page is full then there is the next one`() = runTest {
        val query = RecipeQuery(search = "cake")
        coEvery { dataSource.requestRecipes(1, any(), query) } returns
                List(RecipeSearch.PAGE_SIZE) { RECIPE_SUMMARY_CAKE }
        coEvery { dataSource.requestRecipes(2, any(), query) } returns listOf(RECIPE_SUMMARY_CAKE)
        val first = load(query) as LoadResult.Page
        assertThat(first.nextKey).isEqualTo(2)
        assertThat(first.data.first().isFavorite).isTrue()
        assertThat((load(query, 2) as LoadResult.Page).nextKey).isNull()
    }

    @Test
    fun `when offline then recipes are searched locally by name`() = runTest {
        coEvery { dataSource.requestRecipes(any(), any(), any()) } throws IOException()
        val result = load(RecipeQuery(search = "cake")) as LoadResult.Page
        assertThat(result.data).containsExactly(CAKE_RECIPE_SUMMARY_ENTITY)
    }

    @Test
    fun `when offline with filters then it's an error because results would be wrong`() = runTest {
        coEvery { dataSource.requestRecipes(any(), any(), any()) } throws IOException()
        assertThat(load(RecipeQuery(search = "cake", tags = listOf("1")))).isInstanceOf(LoadResult.Error::class.java)
    }
}
