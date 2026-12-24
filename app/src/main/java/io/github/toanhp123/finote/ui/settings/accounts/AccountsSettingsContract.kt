package io.github.toanhp123.finote.ui.settings.accounts

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.ui.settings.accounts.logic.AccountListItem
import java.time.LocalDate

/**
 * [items] are the live accounts as rows and [archived] the archived ones. [suggestions] maps an account id to the id
 * of the account it may duplicate. [nextDue] maps a card id to its next due date. [expanded] holds the packages of the
 * open groups. [reorder] is the draft order of the top-level rows while the reorder mode is on, and null otherwise.
 * [isLoading] is true until the first result; [hasError] is a first load that failed (a reload that fails with the list
 * on screen keeps it).
 */
data class AccountsSettingsState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val items: List<AccountListItem> = emptyList(),
    val archived: List<Account> = emptyList(),
    val suggestions: Map<String, String> = emptyMap(),
    val nextDue: Map<String, LocalDate> = emptyMap(),
    val expanded: Set<String> = emptySet(),
    val isArchivedExpanded: Boolean = false,
    val reorder: List<AccountListItem>? = null,
)

sealed interface AccountsSettingsIntent {
    data class AccountClicked(
        val id: String,
    ) : AccountsSettingsIntent

    data object AddClicked : AccountsSettingsIntent

    data class GroupToggled(
        val packageName: String,
    ) : AccountsSettingsIntent

    data object ArchivedToggled : AccountsSettingsIntent

    /** The user opened the merge of [id] with its suggested partner. */
    data class SuggestionClicked(
        val id: String,
    ) : AccountsSettingsIntent

    /** The user said [id] and its suggested partner are not the same account. */
    data class SuggestionDismissed(
        val id: String,
    ) : AccountsSettingsIntent

    data object ReorderClicked : AccountsSettingsIntent

    /** The draft row at index [from] was dropped at index [to]. */
    data class ReorderMoved(
        val from: Int,
        val to: Int,
    ) : AccountsSettingsIntent

    data object ReorderDone : AccountsSettingsIntent

    data object ReorderCancelled : AccountsSettingsIntent

    /** The user asked to load the list again after a storage error. */
    data object RetryClicked : AccountsSettingsIntent

    /** The screen came to the front; a reload failure the snackbar lost is retried. */
    data object Resumed : AccountsSettingsIntent
}

sealed interface AccountsSettingsEffect {
    /** What the page handles: the list only reports what was pressed. */
    sealed interface PageEvent : AccountsSettingsEffect

    data class ShowAccount(
        val id: String,
    ) : PageEvent

    data object CreateAccount : PageEvent

    /** The user asked to see the merge of [id] with its suggested [partnerId]. */
    data class ReviewMerge(
        val id: String,
        val partnerId: String,
    ) : PageEvent

    data object ReorderStarted : PageEvent

    /** The user asked to load the list again: the actions read the same accounts, so they restart too. */
    data object ReloadRequested : PageEvent

    /** A write failed; the route shows a snackbar. */
    data object ActionFailed : AccountsSettingsEffect

    /** A reload failed while the list on screen kept its data: the route offers a Retry in a snackbar. */
    data object LoadFailed : AccountsSettingsEffect
}
