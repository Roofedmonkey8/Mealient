package gq.kirmanak.mealient.ui.settings

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.ramcosta.composedestinations.annotation.Destination
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.ui.common.RowsScreen
import gq.kirmanak.mealient.ui.common.text
import gq.kirmanak.mealient.ui.components.BaseScreenState

@Destination
@Composable
internal fun SettingsScreen(
    navController: NavController,
    baseScreenState: BaseScreenState,
    viewModel: SettingsViewModel = hiltViewModel(),
) = RowsScreen(text(R.string.settings_title), viewModel, navController, baseScreenState)

@Destination
@Composable
internal fun HouseholdScreen(
    navController: NavController,
    viewModel: HouseholdViewModel = hiltViewModel(),
) = RowsScreen(text(R.string.household_title), viewModel, navController)

@Destination
@Composable
internal fun GroupScreen(
    navController: NavController,
    viewModel: GroupViewModel = hiltViewModel(),
) = RowsScreen(text(R.string.group_title), viewModel, navController)

@Destination
@Composable
internal fun AdminScreen(
    navController: NavController,
    viewModel: AdminViewModel = hiltViewModel(),
) = RowsScreen(text(R.string.admin_title), viewModel, navController)
