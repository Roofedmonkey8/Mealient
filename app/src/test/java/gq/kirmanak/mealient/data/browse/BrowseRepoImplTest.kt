package gq.kirmanak.mealient.data.browse

import com.google.common.truth.Truth.assertThat
import gq.kirmanak.mealient.datasource.MealieDataSource
import gq.kirmanak.mealient.datasource.models.GetOrganizerResponse
import gq.kirmanak.mealient.datasource.models.GetOrganizersResponse
import gq.kirmanak.mealient.datasource.models.OrganizerType
import gq.kirmanak.mealient.datasource.models.RecipeQuery
import gq.kirmanak.mealient.test.BaseUnitTest
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.test.runTest
import org.junit.Test

class BrowseRepoImplTest : BaseUnitTest() {

    @MockK
    lateinit var dataSource: MealieDataSource

    @Test
    fun `when tags are requested then maps tags`() = runTest {
        coEvery { dataSource.getOrganizers(OrganizerType.TAG) } returns GetOrganizersResponse(
            listOf(GetOrganizerResponse("1", "Vegan", "vegan"))
        )
        assertThat(BrowseRepoImpl(dataSource).getItems(BrowseCategory.TAGS))
            .containsExactly(BrowseItem("1", "Vegan"))
    }

    @Test
    fun `when recipes are requested then filters by the category`() = runTest {
        coEvery { dataSource.requestRecipes(any(), any(), any()) } returns emptyList()
        val expected = mapOf(
            BrowseCategory.COOKBOOKS to RecipeQuery(cookbook = "1"),
            BrowseCategory.CATEGORIES to RecipeQuery(categories = listOf("1")),
            BrowseCategory.TAGS to RecipeQuery(tags = listOf("1")),
            BrowseCategory.TOOLS to RecipeQuery(tools = listOf("1")),
        )
        expected.forEach { (category, query) ->
            BrowseRepoImpl(dataSource).getRecipes(category, "1")
            coVerify { dataSource.requestRecipes(1, -1, query) }
        }
    }
}
