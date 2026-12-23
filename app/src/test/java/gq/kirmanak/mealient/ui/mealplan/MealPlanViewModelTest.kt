package gq.kirmanak.mealient.ui.mealplan

import com.google.common.truth.Truth.assertThat
import gq.kirmanak.mealient.data.mealplan.MealPlanRepo
import gq.kirmanak.mealient.data.recipes.RecipeRepo
import gq.kirmanak.mealient.datasource.models.GetMealPlanResponse
import gq.kirmanak.mealient.datasource.models.MealPlanEntryType
import gq.kirmanak.mealient.datasource_test.RECIPE_SUMMARY_CAKE
import gq.kirmanak.mealient.test.BaseUnitTest
import gq.kirmanak.mealient.ui.util.data
import gq.kirmanak.mealient.ui.util.error
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.plus
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
internal class MealPlanViewModelTest : BaseUnitTest() {

    @MockK(relaxUnitFun = true)
    lateinit var mealPlanRepo: MealPlanRepo

    @MockK
    lateinit var recipeRepo: RecipeRepo

    private fun createSubject() = MealPlanViewModel(mealPlanRepo, recipeRepo, logger)

    @Test
    fun `when created then loads seven days starting on Monday`() {
        coEvery { mealPlanRepo.getEntries(any(), any()) } returns emptyList()
        val state = createSubject().state.value
        assertThat(state.weekStart.dayOfWeek).isEqualTo(DayOfWeek.MONDAY)
        coVerify {
            mealPlanRepo.getEntries(state.weekStart, state.weekStart.plus(6, DateTimeUnit.DAY))
        }
        assertThat(state.days.data).hasSize(7)
    }

    @Test
    fun `when loaded then groups by day and separates week entries`() {
        coEvery { mealPlanRepo.getEntries(any(), any()) } answers {
            val start = firstArg<kotlinx.datetime.LocalDate>()
            listOf(
                GetMealPlanResponse(1, start, entryType = MealPlanEntryType.DINNER),
                GetMealPlanResponse(2, start, entryType = MealPlanEntryType.BREAKFAST),
                GetMealPlanResponse(3, start, endDate = start.plus(6, DateTimeUnit.DAY)),
            )
        }
        val days = createSubject().state.value.days.data.orEmpty()
        assertThat(days).hasSize(8)
        assertThat(days[0].date).isNull()
        assertThat(days[0].entries.map { it.id }).containsExactly(3)
        assertThat(days[1].entries.map { it.id }).containsExactly(2, 1).inOrder()
    }

    @Test
    fun `when initial load fails then shows the error`() {
        val error = IOException()
        coEvery { mealPlanRepo.getEntries(any(), any()) } throws error
        assertThat(createSubject().state.value.days.error).isEqualTo(error)
    }

    @Test
    fun `when week changes during loading then late response is ignored`() {
        val late = CompletableDeferred<List<GetMealPlanResponse>>()
        coEvery { mealPlanRepo.getEntries(any(), any()) } coAnswers { late.await() }
        val subject = createSubject()
        val nextWeek = subject.state.value.weekStart.plus(1, DateTimeUnit.WEEK)
        coEvery { mealPlanRepo.getEntries(eq(nextWeek), any()) } returns emptyList()
        subject.onEvent(MealPlanEvent.NextWeek)
        late.complete(emptyList())
        val state = subject.state.value
        assertThat(state.weekStart).isEqualTo(nextWeek)
        assertThat(state.days.data?.first()?.date).isEqualTo(nextWeek)
    }

    @Test
    fun `when note is added then it's trimmed and the plan is reloaded`() {
        coEvery { mealPlanRepo.getEntries(any(), any()) } returns emptyList()
        val subject = createSubject()
        val date = subject.state.value.weekStart
        subject.onEvent(MealPlanEvent.AddClick(date))
        subject.onEvent(MealPlanEvent.TypeSelected(MealPlanEntryType.LUNCH))
        subject.onEvent(MealPlanEvent.TextChanged(" Leftovers "))
        subject.onEvent(MealPlanEvent.AddNote)
        coVerify { mealPlanRepo.addNote(date, MealPlanEntryType.LUNCH, "Leftovers") }
        coVerify(exactly = 2) { mealPlanRepo.getEntries(any(), any()) }
        assertThat(subject.state.value.newEntry).isNull()
    }

    @Test
    fun `when typing then searches only for the last text`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        coEvery { mealPlanRepo.getEntries(any(), any()) } returns emptyList()
        coEvery { mealPlanRepo.searchRecipes(any()) } returns listOf(RECIPE_SUMMARY_CAKE)
        val subject = createSubject()
        subject.onEvent(MealPlanEvent.AddClick(subject.state.value.weekStart))
        subject.onEvent(MealPlanEvent.TextChanged("ca"))
        subject.onEvent(MealPlanEvent.TextChanged("cake"))
        advanceUntilIdle()
        coVerify(exactly = 0) { mealPlanRepo.searchRecipes("ca") }
        coVerify(exactly = 1) { mealPlanRepo.searchRecipes("cake") }
        assertThat(subject.state.value.newEntry?.recipes).containsExactly(RECIPE_SUMMARY_CAKE)
    }

    @Test
    fun `when deletion fails then keeps the plan and shows the error`() {
        val error = IOException()
        coEvery { mealPlanRepo.getEntries(any(), any()) } returns emptyList()
        coEvery { mealPlanRepo.deleteEntry(any()) } throws error
        val subject = createSubject()
        subject.onEvent(MealPlanEvent.Delete(1))
        assertThat(subject.state.value.errorToShow).isEqualTo(error)
        assertThat(subject.state.value.days.data).hasSize(7)
    }

    @Test
    fun `when recipe is clicked then it's fetched before opening`() {
        coEvery { mealPlanRepo.getEntries(any(), any()) } returns emptyList()
        coEvery { recipeRepo.fetchRecipe("cake") } returns Result.success("1")
        val subject = createSubject()
        subject.onEvent(MealPlanEvent.RecipeClick("cake"))
        assertThat(subject.state.value.recipeIdToOpen).isEqualTo("1")
    }
}
