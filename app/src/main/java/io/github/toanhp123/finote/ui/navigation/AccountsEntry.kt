package io.github.toanhp123.finote.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsIntent
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsRoute
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsViewModel
import io.github.toanhp123.finote.ui.settings.accountactions.AccountMenuRequest
import io.github.toanhp123.finote.ui.settings.accounts.AccountsSettingsEffect
import io.github.toanhp123.finote.ui.settings.accounts.AccountsSettingsRoute

/** The accounts page: the list, and over it the sheet, menu and questions of one account. */
internal fun EntryProviderScope<NavKey>.accountsEntry(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: PaddingValues,
    requested: RequestedAccount,
) {
    entry<AccountsSettings> {
        var menu by remember { mutableStateOf<AccountMenuRequest?>(null) }
        val actions = hiltViewModel<AccountActionsViewModel>()
        AccountsSettingsRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            onEvent = { event ->
                if (event != AccountsSettingsEffect.ReloadRequested) menu = null
                onAccountsEvent(event, backStack, actions::onIntent)
            },
            onOpenMenu = { id, source ->
                menu = AccountMenuRequest(id, source)
                actions.onIntent(AccountActionsIntent.MenuRequested(id))
            },
            onClose = { backStack.remove(AccountsSettings) },
            contentPadding = padding,
        )
        AccountActionsRoute(
            viewModel = actions,
            menu = menu,
            onMenuChange = { request -> menu = request },
            snackbarState = snackbarState,
            onOpenEditor = { id -> openPage(backStack, EditAccount(id)) },
            onOpenTransactions = { id -> openAccountTransactions(backStack, requested, id) },
        )
    }
}

/** What the accounts page does with [event]. Plain, so a test can call it. */
internal fun onAccountsEvent(
    event: AccountsSettingsEffect.PageEvent,
    backStack: MutableList<NavKey>,
    onIntent: (AccountActionsIntent) -> Unit,
) {
    when (event) {
        is AccountsSettingsEffect.ShowAccount -> {
            onIntent(AccountActionsIntent.Opened(event.id))
        }

        is AccountsSettingsEffect.ReviewMerge -> {
            onIntent(AccountActionsIntent.MergeSuggested(event.id, event.partnerId))
        }

        AccountsSettingsEffect.CreateAccount -> {
            onIntent(AccountActionsIntent.ListLeft)
            openPage(backStack, EditAccount())
        }

        AccountsSettingsEffect.ReorderStarted -> {
            onIntent(AccountActionsIntent.ListLeft)
        }

        AccountsSettingsEffect.ReloadRequested -> {
            onIntent(AccountActionsIntent.Resumed)
        }
    }
}
