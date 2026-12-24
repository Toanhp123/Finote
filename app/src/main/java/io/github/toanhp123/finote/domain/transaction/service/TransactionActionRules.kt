package io.github.toanhp123.finote.domain.transaction.service

import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType

object TransactionActionRules {
    /**
     * The actions of the live row [transaction], in menu order; empty when an account it touches is not usable.
     * [original] is `RefundRules.originalOf` for a refund.
     */
    fun actionsOf(
        transaction: Transaction,
        usableAccountIds: Set<String>,
        linkedRefunds: List<Transaction>,
        original: Transaction?,
        hasPairedOriginals: Boolean,
    ): List<TransactionAction> {
        if (!transaction.isOpenable(usableAccountIds)) return emptyList()
        val type = transaction.type
        val isSpend = type == TransactionType.EXPENSE
        val isUnlinkedRefund = type == TransactionType.REFUND && original == null
        return buildList {
            if (type != TransactionType.ADJUSTMENT) add(TransactionAction.EDIT)
            if (isSpend || isUnlinkedRefund || type == TransactionType.INCOME) add(TransactionAction.CHANGE_CATEGORY)
            if (isSpend && RefundRules.roomLeft(transaction, linkedRefunds, null) > 0) {
                add(TransactionAction.RECORD_REFUND)
            }
            if (hasPairedOriginals) add(TransactionAction.UNPAIR)
            add(TransactionAction.DELETE)
        }
    }
}
