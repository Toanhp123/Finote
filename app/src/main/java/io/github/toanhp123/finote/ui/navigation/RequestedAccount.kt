package io.github.toanhp123.finote.ui.navigation

import androidx.navigation3.runtime.NavKey

/** The account the Transactions tab should open on, once. Kept in plain `remember`, never saved. */
class RequestedAccount {
    private var accountId: String? = null

    fun ask(accountId: String) {
        this.accountId = accountId
    }

    /** The asked id, or null. The second call returns null. */
    fun take(): String? = accountId.also { accountId = null }
}

/** Shows the Transactions tab filtered to [accountId]. Does nothing when that tab is already current. */
fun openAccountTransactions(
    backStack: MutableList<NavKey>,
    requested: RequestedAccount,
    accountId: String,
) {
    // A second tap during the page fade must not leave an id behind for the next visit.
    if (currentTab(backStack) == Transactions) return
    requested.ask(accountId)
    selectTab(backStack, Transactions)
}
