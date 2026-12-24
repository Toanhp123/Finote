package io.github.toanhp123.finote.ui.navigation

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.component.layout.ScaffoldPadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.search.SearchRoute
import io.github.toanhp123.finote.ui.search.SearchViewModel
import io.github.toanhp123.finote.ui.transactions.TransactionListRoute
import io.github.toanhp123.finote.ui.transactions.TransactionListViewModel

/** The Transactions tab and the search screen pushed on top of it. One call keeps `FinoteNavHost` inside its limit. */
internal fun EntryProviderScope<NavKey>.transactionsEntries(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: ScaffoldPadding,
    rowActions: TransactionRowActions,
    requestedAccount: RequestedAccount,
) {
    entry<Transactions> {
        TransactionListRoute(
            // The callback runs only when the ViewModel is created, so the asked account is taken once.
            viewModel =
                hiltViewModel<TransactionListViewModel, TransactionListViewModel.Factory>(
                    creationCallback = { factory -> factory.create(requestedAccount.take()) },
                ),
            snackbarState = snackbarState,
            onOpenSetup = { openSetup(backStack) },
            onOpenDetail = { id -> openDetail(backStack, id) },
            rowActions = rowActions,
            onOpenInbox = { openFailedInbox(backStack) },
            // A second tap while a search is on top does nothing, so a double tap cannot stack it.
            onOpenSearch = { if (backStack.lastOrNull() !is Search) backStack.add(Search()) },
            onAddTransaction = { startType -> openAddTransaction(backStack, startType) },
            contentPadding = padding.bar,
        )
    }
    // The key prints as "Search", so the content key carries the tag: two searches never share a ViewModelStore.
    entry<Search>(clazzContentKey = { "search:${it.tagId}" }) { key ->
        SearchRoute(
            viewModel =
                hiltViewModel<SearchViewModel, SearchViewModel.Factory>(
                    creationCallback = { it.create(key.tagId) },
                ),
            snackbarState = snackbarState,
            onOpenDetail = { id -> openDetail(backStack, id) },
            rowActions = rowActions,
            onClose = { backStack.remove(key) },
            contentPadding = padding.list,
        )
    }
}
