package gq.kirmanak.mealient.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import gq.kirmanak.mealient.R
import gq.kirmanak.mealient.ui.Dimens
import gq.kirmanak.mealient.ui.components.BaseScreen
import gq.kirmanak.mealient.ui.components.BaseScreenState
import gq.kirmanak.mealient.ui.components.BaseScreenWithNavigation
import gq.kirmanak.mealient.ui.components.LazyColumnWithLoadingState
import gq.kirmanak.mealient.ui.components.OpenDrawerIconButton
import gq.kirmanak.mealient.ui.util.LoadingState
import gq.kirmanak.mealient.ui.util.error

/**
 * @param baseScreenState set only for top level screens, others have a back button
 */
@Composable
internal fun RowsScreen(
    title: UiText,
    viewModel: RowsViewModel,
    navController: NavController,
    baseScreenState: BaseScreenState? = null,
) {
    val rows by viewModel.rows.collectAsState()
    val actionsState by viewModel.actionsState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // The data might have been changed by the screens opened from this one
    LaunchedEffect(viewModel) { viewModel.refresh() }

    ActionsHost(viewModel, navController, snackbarHostState)

    val content: @Composable (Modifier) -> Unit = { modifier ->
        RowsList(modifier = modifier, rows = rows, onRefresh = viewModel::refresh)
        if (actionsState.isBusy) LinearProgressIndicator(modifier = modifier.fillMaxWidth())
    }

    if (baseScreenState == null) {
        BaseScreen(
            topAppBar = { BackTopAppBar(title = title.resolve(), onBack = { navController.navigateUp() }) },
            snackbarHostState = snackbarHostState,
            content = content,
        )
    } else {
        DrawerScreen(title.resolve(), baseScreenState, snackbarHostState, content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DrawerScreen(
    title: String,
    baseScreenState: BaseScreenState,
    snackbarHostState: SnackbarHostState,
    content: @Composable (Modifier) -> Unit,
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    BaseScreenWithNavigation(
        baseScreenState = baseScreenState,
        drawerState = drawerState,
        topAppBar = {
            TopAppBar(
                title = { Text(text = title) },
                navigationIcon = { OpenDrawerIconButton(drawerState = drawerState) },
            )
        },
        snackbarHostState = snackbarHostState,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackTopAppBar(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { Text(text = title, maxLines = 1) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Default.ArrowBack,
                    contentDescription = stringResource(id = R.string.generic_back),
                )
            }
        },
        actions = actions,
    )
}

@Composable
internal fun RowsList(
    rows: LoadingState<List<Row>>,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumnWithLoadingState(
        modifier = modifier,
        loadingState = rows,
        emptyListError = rows.error?.toUiText()?.resolve() ?: stringResource(id = R.string.browse_empty),
        retryButtonText = stringResource(id = R.string.generic_try_again),
        snackbarText = null,
        onRefresh = onRefresh,
    ) { items ->
        items(items = items) { row -> RowItem(row) }
    }
}

@Composable
private fun RowItem(row: Row) {
    when (row) {
        is Row.Header -> Text(
            modifier = Modifier.padding(start = Dimens.Medium, end = Dimens.Medium, top = Dimens.Large),
            text = row.title.resolve(),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )

        is Row.Item -> ListItem(
            modifier = row.onClick?.let { Modifier.clickable(onClick = it) } ?: Modifier,
            headlineContent = { Text(text = row.title.resolve()) },
            supportingContent = row.subtitle?.let { subtitle -> { Text(text = subtitle.resolve()) } },
            leadingContent = row.imageUrl?.let { url -> { RowImage(url) } },
        )

        is Row.Toggle -> ListItem(
            modifier = Modifier.toggleable(
                value = row.isChecked,
                role = Role.Switch,
                onValueChange = row.onChange,
            ),
            headlineContent = { Text(text = row.title.resolve()) },
            trailingContent = { Switch(checked = row.isChecked, onCheckedChange = null) },
        )
    }
}

@Composable
private fun RowImage(url: String) {
    AsyncImage(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(Dimens.Small)),
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
    )
}
