package io.github.toanhp123.finote.ui.cashentry.logic

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionFields
import io.github.toanhp123.finote.domain.transaction.usecase.GetRefundCandidatesUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.RecordRefundUseCase
import io.github.toanhp123.finote.ui.cashentry.CashEntryState
import java.time.Clock
import javax.inject.Inject

/** The reads and writes of the refund features. The ViewModel applies what they return. */
class RefundActions
    @Inject
    constructor(
        private val getRefundCandidates: GetRefundCandidatesUseCase,
        private val recordRefund: RecordRefundUseCase,
        private val clock: Clock,
    ) {
        /**
         * The spends the stored refund [row] may link to, as the form stands: its amount and date, else the row's.
         * Merchant first, then newest first.
         */
        internal suspend fun getCandidates(
            form: CashEntryState,
            row: Transaction,
        ): List<Transaction> {
            val amount = (form.result as? AmountResult.Ok)?.amount ?: row.amount
            return getRefundCandidates(row.id, amount, form.refundTimeOf(row, clock), row.merchantName)
        }

        /** Way A: records the form, as [fields], as a refund of [originalId]. The use case checks the room. */
        internal suspend fun record(
            originalId: String,
            form: CashEntryState,
            fields: TransactionFields,
        ): Outcome<String, TransactionError> =
            recordRefund(originalId, fields.amount, fields.accountId, form.date, form.note, form.selectedTagIds)
    }
