package gq.kirmanak.mealient.data.recipes.impl

import androidx.paging.PagingSource
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidTest
import gq.kirmanak.mealient.database.TEST_RECIPE_SUMMARY_ENTITIES
import gq.kirmanak.mealient.database.recipe.RecipeStorage
import gq.kirmanak.mealient.database.recipe.entity.RecipeSummaryEntity
import gq.kirmanak.mealient.test.HiltRobolectricTest
import kotlinx.coroutines.test.runTest
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class RecipePagingSourceFactoryImplTest : HiltRobolectricTest() {

    @Inject
    lateinit var subject: RecipePagingSourceFactory

    @Inject
    lateinit var storage: RecipeStorage

    @Test
    fun `when created expect cake and porridge are returned`() = runTest {
        storage.saveRecipes(TEST_RECIPE_SUMMARY_ENTITIES)
        assertThat(queryRecipes()).isEqualTo(TEST_RECIPE_SUMMARY_ENTITIES)
    }

    private suspend fun queryRecipes(): List<RecipeSummaryEntity> {
        val loadParam = PagingSource.LoadParams.Refresh<Int>(null, Int.MAX_VALUE, false)
        val loadResult = subject.invoke().load(loadParam)
        return (loadResult as PagingSource.LoadResult.Page).data
    }

}

