package eu.kanade.presentation.more.settings.screen.browse

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.screen.browse.components.BlacklistAddRuleDialog
import eu.kanade.presentation.more.settings.screen.browse.components.BlacklistClearAllDialog
import eu.kanade.presentation.more.settings.screen.browse.components.BlacklistScreenContent
import kotlinx.coroutines.launch
import mihon.core.navigation.LocalNavigator
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun BlacklistScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel = metroViewModel<BlacklistViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    if (state is BlacklistScreenState.Loading) {
        LoadingScreen()
        return
    }

    val successState = state as BlacklistScreenState.Success

    BlacklistScreenContent(
        state = successState,
        snackbarHostState = snackbarHostState,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSelectTypeFilter = viewModel::selectTypeFilter,
        onClickAdd = { viewModel.showDialog(BlacklistDialog.AddRule) },
        onClickDeleteRule = { rule ->
            viewModel.deleteRule(rule.id)
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = context.stringResource(MR.strings.blacklist_removed_snackbar),
                    actionLabel = context.stringResource(MR.strings.action_undo),
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.restoreRule(rule)
                }
            }
        },
        onClickClearAll = { viewModel.showDialog(BlacklistDialog.ClearAll) },
        navigateUp = navigator::pop,
    )

    when (successState.dialog) {
        null -> {}
        BlacklistDialog.AddRule -> {
            BlacklistAddRuleDialog(
                onDismissRequest = viewModel::dismissDialog,
                onAdd = viewModel::addRule,
            )
        }
        BlacklistDialog.ClearAll -> {
            BlacklistClearAllDialog(
                count = successState.allRulesCount,
                onDismissRequest = viewModel::dismissDialog,
                onConfirm = viewModel::clearAllRules,
            )
        }
    }
}
