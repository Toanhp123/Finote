package io.github.toanhp123.finote.domain.account.service

import io.github.toanhp123.finote.domain.account.error.AccountError
import io.github.toanhp123.finote.domain.account.error.MergeRejection
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType

/** Days of month a card may close or fall due on. */
private val CARD_DAYS = 1..31

/** Pure account rules. `null` means allowed. */
object AccountRules {
    fun checkNew(account: Account): AccountError? =
        when {
            account.name.isBlank() -> AccountError.BlankName
            account.currency != "VND" -> AccountError.UnsupportedCurrency
            account.type == AccountType.CREDIT_CARD && account.bankPackageName == null -> AccountError.NoBankApp
            else -> checkCardFields(account)
        }

    /** Currency is not editable, so only the name and the card fields are checked. */
    fun checkUpdate(account: Account): AccountError? =
        if (account.name.isBlank()) AccountError.BlankName else checkCardFields(account)

    /** The card fields of an edit from [old] to [new]. */
    fun checkCardUpdate(
        old: Account,
        new: Account,
    ): AccountError? =
        checkCardFields(new)
            ?: AccountError.CreditLimitCleared.takeIf { old.creditLimit != null && new.creditLimit == null }

    /** Both count the account as source or destination: [liveTransactions] live rows, [recurringPlans] any plan. */
    fun checkDelete(
        liveTransactions: Int,
        recurringPlans: Int,
    ): AccountError? =
        when {
            liveTransactions > 0 -> AccountError.HasTransactions
            recurringPlans > 0 -> AccountError.HasRecurringPlans
            else -> null
        }

    /**
     * [source] and [target] are the stored rows found by id, null when missing. [transfersBetween] counts transfers in
     * either direction, deleted ones included; [plansBetween] the transfer plans, paused ones included. Both rows are
     * one real bank account, so bank key and type must match.
     */
    fun checkMerge(
        sourceId: String,
        targetId: String,
        source: Account?,
        target: Account?,
        transfersBetween: Int,
        plansBetween: Int,
    ): MergeRejection? =
        when {
            sourceId == targetId -> {
                MergeRejection.SAME_ACCOUNT
            }

            source == null || target == null || source.deletedAt != null || target.deletedAt != null -> {
                MergeRejection.ACCOUNT_GONE
            }

            source.bankPackageName == null || source.bankPackageName != target.bankPackageName -> {
                MergeRejection.DIFFERENT_BANK
            }

            source.type != target.type -> {
                MergeRejection.DIFFERENT_TYPE
            }

            transfersBetween > 0 -> {
                MergeRejection.HAS_TRANSFER
            }

            plansBetween > 0 -> {
                MergeRejection.HAS_RECURRING_PLAN
            }

            else -> {
                null
            }
        }

    private fun checkCardFields(account: Account): AccountError? {
        val days = listOfNotNull(account.statementDay, account.dueDay)
        val hasCardField = account.creditLimit != null || days.isNotEmpty()
        return when {
            account.type != AccountType.CREDIT_CARD && hasCardField -> AccountError.CardFieldOnNonCard
            account.creditLimit != null && account.creditLimit <= 0 -> AccountError.InvalidCreditLimit
            days.any { it !in CARD_DAYS } -> AccountError.InvalidCardDay
            else -> null
        }
    }
}
