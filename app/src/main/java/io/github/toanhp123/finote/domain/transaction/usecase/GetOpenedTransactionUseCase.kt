package io.github.toanhp123.finote.domain.transaction.usecase

import io.github.toanhp123.finote.domain.transaction.model.OpenedTransaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.repository.TransferPairRepository
import io.github.toanhp123.finote.domain.transaction.service.RefundRules
import io.github.toanhp123.finote.domain.transaction.service.TransactionActionRules
import javax.inject.Inject

class GetOpenedTransactionUseCase
    @Inject
    constructor(
        private val repository: TransactionRepository,
        private val pairs: TransferPairRepository,
    ) {
        /** Null when the row is missing or deleted. */
        suspend operator fun invoke(id: String): OpenedTransaction? {
            val row = repository.getTransaction(id)?.takeIf { it.deletedAt == null } ?: return null
            val refunds =
                if (row.type == TransactionType.EXPENSE) repository.getLinkedRefunds(id) else emptyList()
            val original =
                row.refundForTransactionId?.let { RefundRules.originalOf(row, repository.getTransaction(it)) }
            val isPaired = pairs.getPairedOriginals(id).isNotEmpty()
            val actions =
                TransactionActionRules.actionsOf(
                    transaction = row,
                    usableAccountIds = repository.getUsableAccountIds(setOfNotNull(row.accountId, row.toAccountId)),
                    linkedRefunds = refunds,
                    original = original,
                    hasPairedOriginals = isPaired,
                )
            val refundedTotal = row.amount - RefundRules.roomLeft(row, refunds, null)
            return OpenedTransaction(row, actions, refundedTotal, original, isPaired)
        }
    }
