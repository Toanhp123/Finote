package io.github.toanhp123.finote.domain.transaction.usecase

import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.service.RefundRules
import java.time.Duration
import javax.inject.Inject

private val WINDOW_MILLIS = Duration.ofDays(180).toMillis()

class GetRefundCandidatesUseCase
    @Inject
    constructor(
        private val repository: TransactionRepository,
    ) {
        /**
         * The spends the refund [refundId] of [amount] at [refundTimestamp] may be linked to: live, within 180 days
         * before it and with enough room left; rows of [merchantName] first, then newest first. Nothing is picked.
         */
        suspend operator fun invoke(
            refundId: String,
            amount: Long,
            refundTimestamp: Long,
            merchantName: String?,
        ): List<Transaction> =
            RefundRules.orderCandidates(
                repository.getRefundCandidates(
                    refundId,
                    amount,
                    from = refundTimestamp - WINDOW_MILLIS,
                    to = refundTimestamp,
                ),
                merchantName,
            )
    }
