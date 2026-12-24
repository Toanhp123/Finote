package io.github.toanhp123.finote.ui.transactions.logic

import android.content.res.Resources
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.displayName

/** The types that have a name of their own. The others are named by their type. */
private val NamedTypes = setOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.REFUND)

/** An adjustment reads as income or expense by its direction, so it gets a sign and a color. */
fun moneyKindOf(transaction: Transaction): MoneyKind =
    when (transaction.type) {
        TransactionType.INCOME, TransactionType.REFUND -> {
            MoneyKind.Income
        }

        TransactionType.EXPENSE -> {
            MoneyKind.Expense
        }

        TransactionType.TRANSFER -> {
            MoneyKind.Transfer
        }

        TransactionType.ADJUSTMENT -> {
            if (transaction.adjustmentDirection == AdjustmentDirection.IN) MoneyKind.Income else MoneyKind.Expense
        }
    }

/** What the user calls the row: who the money went to or came from, else the note. Null for a row with neither. */
fun Transaction.ownName(): String? {
    if (type !in NamedTypes) return null
    return merchantName?.trim()?.ifEmpty { null } ?: note.trim().ifEmpty { null }
}

/** The name of the row everywhere in the app: its own name, else the category, else the type. */
fun Resources.transactionTitle(
    transaction: Transaction,
    category: Category?,
): String =
    transaction.ownName()
        ?: category?.takeIf { transaction.type in NamedTypes }?.let { displayName(it.name, it.nameKey) }
        ?: getString(transaction.type.fallbackTitle())

/** The line under the title: the category of a row with its own name, else the account, or both of a transfer. */
fun Resources.transactionSubtitle(
    transaction: Transaction,
    category: Category?,
    accountName: (String) -> String?,
): String {
    fun name(id: String) = accountName(id) ?: getString(R.string.transactions_deleted_account)

    return when {
        transaction.type == TransactionType.TRANSFER -> {
            "${name(transaction.accountId)} → ${name(checkNotNull(transaction.toAccountId))}"
        }

        transaction.ownName() == null -> {
            name(transaction.accountId)
        }

        else -> {
            category?.let { displayName(it.name, it.nameKey) } ?: getString(transaction.type.fallbackTitle())
        }
    }
}

/** The fee as seen from [accountId], or from all accounts when null: the destination of a transfer pays none. */
fun Transaction.feeSeenFrom(accountId: String?): Long =
    if (accountId == null || accountId == this.accountId) feeAmount else 0

/** The one small word under the amount, or null. */
fun Resources.transactionNote(
    transaction: Transaction,
    isAutoPaired: Boolean = false,
): String? =
    when {
        transaction.reimbursementStatus == ReimbursementStatus.PENDING -> getString(R.string.reimbursement_pending)
        transaction.type == TransactionType.REFUND -> getString(R.string.refund_label)
        isAutoPaired -> getString(R.string.transactions_auto_paired)
        else -> null
    }

/** Why the row is muted, for a screen reader. A pending row already says it under the amount. */
fun Resources.transactionState(transaction: Transaction): String? =
    when {
        transaction.reimbursementStatus == ReimbursementStatus.SETTLED -> getString(R.string.reimbursement_settled)
        transaction.reimbursementStatus == ReimbursementStatus.PENDING -> null
        transaction.isExcludedFromAnalytics -> getString(R.string.transactions_not_in_reports)
        else -> null
    }
