package gq.kirmanak.mealient.ui.recipes

import com.google.common.truth.Truth.assertThat
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.data.auth.AuthRepo
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.data.recipes.impl.RecipeImageUrlProvider
import gq.kirmanak.mealient.data.recipes.search.RecipeSearch
import gq.kirmanak.mealient.database.CAKE_RECIPE_SUMMARY_ENTITY
import gq.kirmanak.mealient.datasource.NetworkError
import gq.kirmanak.mealient.datasource.models.RecipeQuery
import gq.kirmanak.mealient.test.BaseUnitTest
import gq.kirmanak.mealient.ui.common.text
import gq.kirmanak.mealient.ui.recipes.list.RecipeFilters
import gq.kirmanak.mealient.ui.recipes.list.RecipeListEvent
import gq.kirmanak.mealient.ui.recipes.list.RecipeListItemState
import gq.kirmanak.mealient.ui.recipes.list.RecipeListSnackbar
import gq.kirmanak.mealient.ui.recipes.list.RecipesListViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
internal class RecipesListViewModelTest : BaseUnitTest() {

    @MockK
    lateinit var authRepo: AuthRepo

    @MockK(relaxed = true)
    lateinit var recipeRepo: RecipeRepo

    @MockK(relaxed = true)
    lateinit var recipeSearch: RecipeSearch

    @MockK
    lateinit var recipeFilters: RecipeFilters

    @MockK(relaxed = true)
    lateinit var recipeImageUrlProvider: RecipeImageUrlProvider

    @Before
    override fun setUp() {
        super.setUp()
        every { authRepo.isAuthorizedFlow } returns flowOf(true)
    }

    @Test
    fun `when authRepo isAuthorized changes to true expect that recipes are refreshed`() {
        every { authRepo.isAuthorizedFlow } returns flowOf(false, true)
        createSubject()
        coVerify { recipeRepo.refreshRecipes() }
    }

    @Test
    fun `when authRepo isAuthorized changes to false expect that recipes are not refreshed`() {
        every { authRepo.isAuthorizedFlow } returns flowOf(true, false)
        createSubject()
        coVerify(inverse = true) { recipeRepo.refreshRecipes() }
    }

    @Test
    fun `when authRepo isAuthorized doesn't change expect that recipes are not refreshed`() {
        createSubject()
        coVerify(inverse = true) { recipeRepo.refreshRecipes() }
    }

    @Test
    fun `when there is no query expect local recipes`() = runTest {
        backgroundScope.launch { createSubject().screenState.value.pagingDataRecipeState.collect {} }
        runCurrent()
        verify { recipeRepo.createPager() }
        verify(inverse = true) { recipeSearch.createPager(any()) }
    }

    @Test
    fun `when SearchQueryChanged happens with query expect search on the server`() = runTest {
        val subject = createSubject()
        backgroundScope.launch { subject.screenState.value.pagingDataRecipeState.collect {} }
        subject.onEvent(RecipeListEvent.SearchQueryChanged("query"))
        advanceTimeBy(1000)
        verify { recipeSearch.createPager(RecipeQuery(search = "query")) }
    }

    @Test
    fun `when an unknown recipe can't be loaded expect a message`() {
        coEvery { recipeRepo.fetchRecipe("cake") } returns Result.failure(NetworkError.NoServerConnection(IOException()))
        coEvery { recipeRepo.loadRecipeInfo("1") } returns null
        val subject = createSubject()
        subject.onEvent(RecipeListEvent.RecipeClick(RecipeListItemState(null, true, CAKE_RECIPE_SUMMARY_ENTITY)))
        assertThat(subject.screenState.value.recipeIdToOpen).isNull()
        assertThat(subject.actionsState.value.message).isEqualTo(text(R.string.generic_error_no_connection))
    }

    @Test
    fun `when recipe is clicked expect call to repo`() = runTest {
        coEvery { recipeRepo.fetchRecipe(eq("cake")) } returns Result.success("1")
        val subject = createSubject()
        val recipe = RecipeListItemState(
            imageUrl = null,
            showFavoriteIcon = true,
            entity = CAKE_RECIPE_SUMMARY_ENTITY,
        )
        subject.onEvent(RecipeListEvent.RecipeClick(recipe))
        coVerify { recipeRepo.fetchRecipe("cake") }
    }

    @Test
    fun `when recipe is clicked and refresh succeeds expect id to open`() = runTest {
        coEvery { recipeRepo.fetchRecipe(eq("cake")) } returns Result.success("1")
        val subject = createSubject()
        val recipe = RecipeListItemState(
            imageUrl = null,
            showFavoriteIcon = true,
            entity = CAKE_RECIPE_SUMMARY_ENTITY,
        )
        subject.onEvent(RecipeListEvent.RecipeClick(recipe))
        assertThat(subject.screenState.value.recipeIdToOpen).isEqualTo("1")
    }

    @Test
    fun `when recipe is clicked and refresh fails expect id to open`() = runTest {
        coEvery { recipeRepo.fetchRecipe(eq("cake")) } returns Result.failure(IOException())
        val subject = createSubject()
        val recipe = RecipeListItemState(
            imageUrl = null,
            showFavoriteIcon = true,
            entity = CAKE_RECIPE_SUMMARY_ENTITY,
        )
        subject.onEvent(RecipeListEvent.RecipeClick(recipe))
        assertThat(subject.screenState.value.recipeIdToOpen).isEqualTo("1")
    }


    @Test
    fun `when delete recipe expect successful result in flow`() = runTest {
        coEvery { recipeRepo.deleteRecipe(any()) } returns Result.failure(IOException())
        val subject = createSubject()
        val recipe = RecipeListItemState(
            imageUrl = null,
            showFavoriteIcon = true,
            entity = CAKE_RECIPE_SUMMARY_ENTITY,
        )
        subject.onEvent(RecipeListEvent.DeleteConfirmed(recipe))
        assertThat(subject.screenState.value.snackbarState).isEqualTo(RecipeListSnackbar.DeleteFailed)
    }

    private fun createSubject() = RecipesListViewModel(
        recipeRepo = recipeRepo,
        recipeSearch = recipeSearch,
        recipeFilters = recipeFilters,
        logger = logger,
        recipeImageUrlProvider = recipeImageUrlProvider,
        authRepo = authRepo,
    )
}