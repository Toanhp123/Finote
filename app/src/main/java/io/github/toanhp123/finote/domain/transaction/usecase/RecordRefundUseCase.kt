package io.github.toanhp123.finote.domain.transaction.usecase

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionFields
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.service.RefundRules
import io.github.toanhp123.finote.domain.transaction.service.TransactionRules
import io.github.toanhp123.finote.domain.transaction.service.manualTimestamp
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

/** Way A: records a refund of an existing spend. The refund takes the spend's category and analytics flag. */
class RecordRefundUseCase
    @Inject
    constructor(
        private val tx: TransactionRunner,
        private val repository: TransactionRepository,
        private val addTransaction: AddTransactionUseCase,
        private val clock: Clock,
    ) {
        /** Returns the new refund's id, or the refusing rule. The room check and the insert share one transaction. */
        @Suppress("LongParameterList") // why: one parameter per field of the refund form
        suspend operator fun invoke(
            originalId: String,
            amount: Long,
            accountId: String,
            date: LocalDate,
            note: String,
            tagIds: Set<String>,
        ): Outcome<String, TransactionError> =
            tx.write {
                // Refused here, so a bad field is an error and never an exception from Transaction.init.
                val fields = TransactionFields(amount, 0, TransactionType.REFUND, accountId, null, null, originalId)
                TransactionRules.checkFields(fields)?.let { return@write Outcome.Err(it) }
                val original =
                    repository.getTransaction(originalId)
                        ?: return@write Outcome.Err(TransactionError.InvalidRefundLink)
                val refusal =
                    try {
                        RefundRules.checkLink(
                            amount,
                            original,
                            repository.getLinkedRefunds(originalId),
                            excludingId = null,
                        )
                    } catch (_: ArithmeticException) {
                        TransactionError.AmountOverflow
                    }
                if (refusal != null) return@write Outcome.Err(refusal)
                val refund =
                    Transaction(
                        id = UUID.randomUUID().toString(),
                        amount = amount,
                        feeAmount = 0,
                        type = TransactionType.REFUND,
                        adjustmentDirection = null,
                        accountId = accountId,
                        toAccountId = null,
                        timestamp = manualTimestamp(date, clock),
                        deletedAt = null,
                        createdAt = 0,
                        updatedAt = 0,
                        categoryId = original.categoryId,
                        note = note.trim(),
                        source = TransactionSource.MANUAL,
                        isExcludedFromAnalytics = original.isExcludedFromAnalytics,
                        refundForTransactionId = originalId,
                    )
                when (val added = addTransaction(refund, tagIds)) {
                    is Outcome.Ok -> Outcome.Ok(refund.id)
                    is Outcome.Err -> added
                }
            }
    }
