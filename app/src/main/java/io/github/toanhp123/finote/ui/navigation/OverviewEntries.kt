package io.github.toanhp123.finote.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.ui.common.component.layout.ScaffoldPadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.networth.NetWorthRoute
import io.github.toanhp123.finote.ui.overview.OverviewRoute
import io.github.toanhp123.finote.ui.report.ReportListRoute
import io.github.toanhp123.finote.ui.report.ReportListViewModel
import io.github.toanhp123.finote.ui.report.logic.contentKey
import io.github.toanhp123.finote.ui.report.logic.toNavKey

/**
 * The Overview tab. A tap on a bucket or merchant opens the rows behind that number; "set a budget" opens the budget
 * editor over it, and a recent row opens its detail.
 */
internal fun EntryProviderScope<NavKey>.overviewEntry(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: PaddingValues,
    onOpenMenu: (id: String, source: MenuSource) -> Unit,
) {
    entry<Overview> {
        OverviewRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            // A second tap while a report list is on top does nothing, so a double tap cannot stack it.
            onOpenReport = { month, filter ->
                if (backStack.lastOrNull() !is ReportList) backStack.add(filter.toNavKey(month))
            },
            // A second tap while the net worth screen is on top does nothing.
            onOpenNetWorth = { if (backStack.lastOrNull() != NetWorth) backStack.add(NetWorth) },
            // The cash entry sheet and the setup flow guard against a second tap themselves.
            onAddTransaction = { startType -> openAddTransaction(backStack, startType) },
            onOpenSetup = { openSetup(backStack) },
            // The budget editor and the detail sheet guard against a second tap themselves.
            onOpenBudgetEditor = { openBudgetEditor(backStack) },
            onOpenBudgetTab = { selectTab(backStack, Budget) },
            onOpenTransaction = { id -> openDetail(backStack, id) },
            onOpenMenu = onOpenMenu,
            onOpenTransactionsTab = { selectTab(backStack, Transactions) },
            contentPadding = padding,
        )
    }
}

/** The screens pushed on top of Overview. One call keeps `FinoteNavHost` inside its line limit. */
internal fun EntryProviderScope<NavKey>.overviewPushedEntries(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: ScaffoldPadding,
    onOpenMenu: (id: String, source: MenuSource) -> Unit,
) {
    reportListEntry(backStack, snackbarState, padding, onOpenMenu)
    netWorthEntry(backStack, snackbarState, padding)
}

/** The rows behind one Overview amount, pushed on top of Overview; a row opens its detail. */
private fun EntryProviderScope<NavKey>.reportListEntry(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: ScaffoldPadding,
    onOpenMenu: (id: String, source: MenuSource) -> Unit,
) {
    entry<ReportList>(clazzContentKey = { it.contentKey() }) { key ->
        ReportListRoute(
            viewModel =
                hiltViewModel<ReportListViewModel, ReportListViewModel.Factory>(
                    creationCallback = { it.create(key) },
                ),
            snackbarState = snackbarState,
            onOpenDetail = { id -> openDetail(backStack, id) },
            onOpenMenu = onOpenMenu,
            onClose = { backStack.remove(key) },
            contentPadding = padding.list,
        )
    }
}

/** The net worth screen, pushed on top of Overview. */
private fun EntryProviderScope<NavKey>.netWorthEntry(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: ScaffoldPadding,
) {
    entry<NetWorth> {
        NetWorthRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            onClose = { backStack.remove(NetWorth) },
            contentPadding = padding.list,
        )
    }
}
