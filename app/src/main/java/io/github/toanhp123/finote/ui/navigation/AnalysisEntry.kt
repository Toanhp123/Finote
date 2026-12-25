package io.github.toanhp123.finote.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.ui.analysis.AnalysisRoute
import io.github.toanhp123.finote.ui.analysis.AnalysisViewModel
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState

/**
 * The Reports tab. A tap on a bucket or merchant opens the rows behind that number; net worth opens its screen.
 * The caller's [viewModel] lives in the activity's owner, not in the entry's: picking another tab takes the entry off
 * the stack, and the picked month and section must outlive that.
 */
internal fun EntryProviderScope<NavKey>.analysisEntry(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: PaddingValues,
    viewModel: @Composable () -> AnalysisViewModel,
) {
    entry<Analysis> {
        AnalysisRoute(
            viewModel = viewModel(),
            snackbarState = snackbarState,
            onOpenReport = { month, filter -> openReport(backStack, month, filter) },
            onOpenNetWorth = { openNetWorth(backStack) },
            contentPadding = padding,
        )
    }
}
