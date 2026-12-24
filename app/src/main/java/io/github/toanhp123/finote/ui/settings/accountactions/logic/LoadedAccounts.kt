package io.github.toanhp123.finote.ui.settings.accountactions.logic

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsState
import io.github.toanhp123.finote.ui.settings.accountactions.AccountQuestion

/** [goneIds] are the accounts the sheet or the question was about and the new list no longer holds. */
data class LoadedAccounts(
    val state: AccountActionsState,
    val goneIds: Set<String>,
)

/** [state] with [accounts], minus the sheet and the question of an account that is gone. */
fun withAccounts(
    state: AccountActionsState,
    accounts: List<Account>,
): LoadedAccounts {
    val ids = accounts.mapTo(mutableSetOf()) { it.id }
    val question = state.question
    val asked =
        listOfNotNull(question?.accountId, (question as? AccountQuestion.Merge)?.question?.target?.id)
    val gone = (listOfNotNull(state.openedId) + asked).filterTo(mutableSetOf()) { it !in ids }
    val next =
        state.copy(
            accounts = accounts,
            openedId = state.openedId?.takeIf { it in ids },
            question = question?.takeIf { ids.containsAll(asked) },
        )
    return LoadedAccounts(next, gone)
}
