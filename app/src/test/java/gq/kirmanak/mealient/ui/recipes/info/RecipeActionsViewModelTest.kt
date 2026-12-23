package gq.kirmanak.mealient.ui.recipes.info

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import gq.kirmanak.mealient.data.mealplan.MealPlanRepo
import gq.kirmanak.mealient.data.recipes.RecipeActionsRepo
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.database.FULL_CAKE_INFO_ENTITY
import gq.kirmanak.mealient.datasource.models.GetRecipeCommentResponse
import gq.kirmanak.mealient.datasource.models.GetRecipeCommentUserResponse
import gq.kirmanak.mealient.datasource.models.GetShoppingListsSummaryResponse
import gq.kirmanak.mealient.test.BaseUnitTest
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.MockK
import kotlinx.datetime.Instant
import org.junit.Before
import org.junit.Test
import java.io.IOException

internal class RecipeActionsViewModelTest : BaseUnitTest() {

    @MockK
    lateinit var recipeRepo: RecipeRepo

    @MockK(relaxUnitFun = true)
    lateinit var actionsRepo: RecipeActionsRepo

    @MockK(relaxUnitFun = true)
    lateinit var mealPlanRepo: MealPlanRepo

    @Before
    override fun setUp() {
        super.setUp()
        coEvery { recipeRepo.loadRecipeInfo("1") } returns FULL_CAKE_INFO_ENTITY
        coEvery { actionsRepo.getUserRating("1") } returns 3.0
        coEvery { actionsRepo.getCurrentUserId() } returns "userId"
        coEvery { actionsRepo.getComments("cake") } returns listOf(COMMENT)
    }

    private fun createSubject() = RecipeActionsViewModel(
        recipeRepo = recipeRepo,
        actionsRepo = actionsRepo,
        mealPlanRepo = mealPlanRepo,
        logger = logger,
        savedStateHandle = SavedStateHandle(mapOf("recipeId" to "1")),
    )

    @Test
    fun `when created then loads rating and comments`() {
        val state = createSubject().state.value
        assertThat(state.rating).isEqualTo(3.0)
        assertThat(state.comments).containsExactly(COMMENT)
        assertThat(state.userId).isEqualTo("userId")
    }

    @Test
    fun `when offline then no message is shown on start`() {
        coEvery { actionsRepo.getUserRating(any()) } throws IOException()
        coEvery { actionsRepo.getCurrentUserId() } throws IOException()
        assertThat(createSubject().state.value).isEqualTo(RecipeActionsState())
    }

    @Test
    fun `when rating is selected then it's saved and shown`() {
        val subject = createSubject()
        subject.onEvent(RecipeActionsEvent.RatingSelected(5))
        coVerify { actionsRepo.setUserRating("cake", 5) }
        assertThat(subject.state.value.rating).isEqualTo(5.0)
    }

    @Test
    fun `when rating fails then the old one is kept`() {
        val error = IOException()
        coEvery { actionsRepo.setUserRating(any(), any()) } throws error
        val subject = createSubject()
        subject.onEvent(RecipeActionsEvent.RatingSelected(5))
        assertThat(subject.state.value.rating).isEqualTo(3.0)
        assertThat(subject.state.value.message).isEqualTo(RecipeActionMessage.Failure(error))
    }

    @Test
    fun `when shopping list is selected then adds the recipe and closes the dialog`() {
        val list = GetShoppingListsSummaryResponse("list", "Weekend")
        coEvery { actionsRepo.getShoppingLists() } returns listOf(list)
        val subject = createSubject()
        subject.onEvent(RecipeActionsEvent.ShoppingListClick)
        assertThat(subject.state.value.shoppingLists).containsExactly(list)
        subject.onEvent(RecipeActionsEvent.ShoppingListSelected("list", 2.0))
        coVerify { actionsRepo.addToShoppingList("list", "1", 2.0) }
        assertThat(subject.state.value.shoppingLists).isNull()
        assertThat(subject.state.value.message).isEqualTo(RecipeActionMessage.AddedToShoppingList)
    }

    @Test
    fun `when comment is submitted then the input is cleared`() {
        val subject = createSubject()
        subject.onEvent(RecipeActionsEvent.CommentChanged(" Yum "))
        subject.onEvent(RecipeActionsEvent.CommentSubmitted)
        coVerify { actionsRepo.addComment("1", "Yum") }
        assertThat(subject.state.value.newComment).isEmpty()
    }

    @Test
    fun `when comment submission fails then the text is kept`() {
        coEvery { actionsRepo.addComment(any(), any()) } throws IOException()
        val subject = createSubject()
        subject.onEvent(RecipeActionsEvent.CommentChanged("Yum"))
        subject.onEvent(RecipeActionsEvent.CommentSubmitted)
        assertThat(subject.state.value.newComment).isEqualTo("Yum")
        assertThat(subject.state.value.isSubmittingComment).isFalse()
    }

    companion object {
        private val COMMENT = GetRecipeCommentResponse(
            id = "comment",
            recipeId = "1",
            text = "Tasty",
            createdAt = Instant.fromEpochSeconds(0),
            userId = "userId",
            user = GetRecipeCommentUserResponse("userId", "user"),
        )
    }
}
