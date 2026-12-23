package gq.kirmanak.mealient.ui

import com.ramcosta.composedestinations.spec.DestinationSpec
import com.ramcosta.composedestinations.spec.NavGraphSpec
import com.ramcosta.composedestinations.spec.Route
import gq.kirmanak.mealient.shopping_lists.ui.destinations.ShoppingListScreenDestination
import gq.kirmanak.mealient.shopping_lists.ui.destinations.ShoppingListsScreenDestination
import gq.kirmanak.mealient.ui.destinations.AdminScreenDestination
import gq.kirmanak.mealient.ui.destinations.GroupScreenDestination
import gq.kirmanak.mealient.ui.destinations.HouseholdScreenDestination
import gq.kirmanak.mealient.ui.destinations.ImportRecipeScreenDestination
import gq.kirmanak.mealient.ui.destinations.SettingsScreenDestination
import gq.kirmanak.mealient.ui.destinations.SuggestionsScreenDestination
import gq.kirmanak.mealient.ui.destinations.TimelineScreenDestination
import gq.kirmanak.mealient.ui.destinations.RecipeEditScreenDestination
import gq.kirmanak.mealient.ui.destinations.AddRecipeScreenDestination
import gq.kirmanak.mealient.ui.destinations.AuthenticationScreenDestination
import gq.kirmanak.mealient.ui.destinations.BaseURLScreenDestination
import gq.kirmanak.mealient.ui.destinations.BrowseRecipesScreenDestination
import gq.kirmanak.mealient.ui.destinations.BrowseScreenDestination
import gq.kirmanak.mealient.ui.destinations.DisclaimerScreenDestination
import gq.kirmanak.mealient.ui.destinations.MealPlanScreenDestination
import gq.kirmanak.mealient.ui.destinations.RecipeScreenDestination
import gq.kirmanak.mealient.ui.destinations.RecipesListDestination

internal object NavGraphs {

    val recipes: NavGraphSpec = NavGraphImpl(
        route = "recipes",
        startRoute = RecipesListDestination,
        destinations = listOf(
            RecipesListDestination,
            RecipeScreenDestination,
            RecipeEditScreenDestination,
        ),
    )

    val shoppingLists: NavGraphSpec = NavGraphImpl(
        route = "shopping_lists",
        startRoute = ShoppingListsScreenDestination,
        destinations = listOf(
            ShoppingListsScreenDestination,
            ShoppingListScreenDestination,
        ),
    )

    val browse: NavGraphSpec = NavGraphImpl(
        route = "browse",
        startRoute = BrowseScreenDestination,
        destinations = listOf(
            BrowseScreenDestination,
            BrowseRecipesScreenDestination,
        ),
    )

    val root: NavGraphSpec = NavGraphImpl(
        route = "root",
        startRoute = recipes,
        destinations = listOf(
            AddRecipeScreenDestination,
            DisclaimerScreenDestination,
            BaseURLScreenDestination,
            MealPlanScreenDestination,
            AuthenticationScreenDestination,
            AdminScreenDestination,
            GroupScreenDestination,
            HouseholdScreenDestination,
            ImportRecipeScreenDestination,
            SettingsScreenDestination,
            SuggestionsScreenDestination,
            TimelineScreenDestination,
        ),
        nestedNavGraphs = listOf(
            recipes,
            shoppingLists,
            browse,
        ),
    )

}

private data class NavGraphImpl(
    override val route: String,
    override val startRoute: Route,
    val destinations: List<DestinationSpec<*>>,
    override val nestedNavGraphs: List<NavGraphSpec> = emptyList()
) : NavGraphSpec {

    override val destinationsByRoute: Map<String, DestinationSpec<*>> =
        destinations.associateBy { it.route }
}