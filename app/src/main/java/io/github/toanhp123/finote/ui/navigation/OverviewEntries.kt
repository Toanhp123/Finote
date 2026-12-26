package io.github.toanhp123.finote.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.component.layout.ScaffoldPadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.networth.NetWorthRoute
import io.github.toanhp123.finote.ui.overview.OverviewRoute
import io.github.toanhp123.finote.ui.report.ReportListRoute
import io.github.toanhp123.finote.ui.report.ReportListViewModel
import io.github.toanhp123.finote.ui.report.logic.contentKey
import io.github.toanhp123.finote.ui.report.logic.toNavKey
import java.time.YearMonth

/**
 * The Overview tab. A tap on an attention row opens what it is about; "set a budget" opens the budget
 * editor over it, a recent row opens its detail, an account card its transactions, and a bank's card the
 * accounts page over Overview.
 */
internal fun EntryProviderScope<NavKey>.overviewEntry(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: PaddingValues,
    rowActions: TransactionRowActions,
    requestedAccount: RequestedAccount,
) {
    entry<Overview> {
        OverviewRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            onOpenReport = { month, filter -> openReport(backStack, month, filter) },
            onOpenNetWorth = { openNetWorth(backStack) },
            // The cash entry sheet and the setup flow guard against a second tap themselves.
            onAddTransaction = { startType -> openAddTransaction(backStack, startType) },
            onOpenSetup = { openSetup(backStack) },
            // The budget editor and the detail sheet guard against a second tap themselves.
            onOpenBudgetEditor = { openBudgetEditor(backStack) },
            onOpenTransaction = { id -> openDetail(backStack, id) },
            rowActions = rowActions,
            onOpenTransactionsTab = { selectTab(backStack, Transactions) },
            onOpenRecurring = { openPage(backStack, RecurringSettings) },
            onOpenAccount = { id -> openAccountTransactions(backStack, requestedAccount, id) },
            onOpenAccounts = { openPage(backStack, AccountsSettings) },
            contentPadding = padding,
        )
    }
}

/** A second tap while a report list is on top does nothing, so a double tap cannot stack it. */
internal fun openReport(
    backStack: MutableList<NavKey>,
    month: YearMonth,
    filter: ReportFilter,
) {
    if (backStack.lastOrNull() !is ReportList) backStack.add(filter.toNavKey(month))
}

/** A second tap while the net worth screen is on top does nothing. */
internal fun openNetWorth(backStack: MutableList<NavKey>) {
    if (backStack.lastOrNull() != NetWorth) backStack.add(NetWorth)
}

/** The screens pushed on top of Overview or Reports. One call keeps `FinoteNavHost` inside its line limit. */
internal fun EntryProviderScope<NavKey>.overviewPushedEntries(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: ScaffoldPadding,
    rowActions: TransactionRowActions,
) {
    reportListEntry(backStack, snackbarState, padding, rowActions)
    netWorthEntry(backStack, snackbarState, padding)
}

/** The rows behind one Overview or Reports amount, pushed over that tab; a row opens its detail. */
private fun EntryProviderScope<NavKey>.reportListEntry(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: ScaffoldPadding,
    rowActions: TransactionRowActions,
) {
    entry<ReportList>(clazzContentKey = { it.contentKey() }) { key ->
        ReportListRoute(
            viewModel =
                hiltViewModel<ReportListViewModel, ReportListViewModel.Factory>(
                    creationCallback = { it.create(key) },
                ),
            snackbarState = snackbarState,
            onOpenDetail = { id -> openDetail(backStack, id) },
            rowActions = rowActions,
            onClose = { backStack.remove(key) },
            contentPadding = padding.list,
        )
    }
}

/** The net worth screen, pushed over Overview or Reports. */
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
