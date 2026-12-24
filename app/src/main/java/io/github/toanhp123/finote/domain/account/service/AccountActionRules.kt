package io.github.toanhp123.finote.domain.account.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountAction
import io.github.toanhp123.finote.domain.account.model.SYSTEM_CASH_ACCOUNT_ID

object AccountActionRules {
    /** What the menu of [account] lists, in its order. [all] holds every live account. */
    fun actionsOf(
        account: Account,
        all: List<Account>,
    ): List<AccountAction> =
        buildList {
            val hasBankApp = account.bankPackageName != null
            add(AccountAction.EDIT)
            if (account.isUsable && account.isInitialized) add(AccountAction.RECONCILE)
            if (account.isUsable && !account.isPrimary) add(AccountAction.SET_PRIMARY)
            // mergeCandidates matches null with null, so the bank app is checked here.
            if (hasBankApp && mergeCandidates(all, account).isNotEmpty()) add(AccountAction.MERGE)
            if (hasBankApp) add(if (account.isIgnored) AccountAction.FOLLOW_AGAIN else AccountAction.IGNORE)
            add(if (account.isArchived) AccountAction.UNARCHIVE else AccountAction.ARCHIVE)
            if (account.id != SYSTEM_CASH_ACCOUNT_ID) add(AccountAction.DELETE)
        }

    /** Live accounts [source] could merge into: the same bank app and type, not archived. */
    fun mergeCandidates(
        all: List<Account>,
        source: Account,
    ): List<Account> =
        all.filter {
            it.id != source.id &&
                it.deletedAt == null &&
                !it.isArchived &&
                it.bankPackageName == source.bankPackageName &&
                it.type == source.type
        }
}
