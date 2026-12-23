package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.service.reopenedByUser
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import java.time.Clock
import javax.inject.Inject

class ReopenPeriodUseCase
    @Inject
    constructor(
        private val repository: RecurringRepository,
        private val ledger: TransactionRepository,
        private val tx: TransactionRunner,
        private val clock: Clock,
        private val sync: SyncRecurringUseCase,
    ) {
        /**
         * "Not this one" on a paid period, "Reopen" on a skipped one. The row stays in the ledger and never matches
         * this period again, and the app writes and announces nothing for it. A row the app wrote is refused: the user
         * deletes that one instead.
         */
        suspend operator fun invoke(periodId: String): Outcome<Unit, RecurringError> {
            val result = tx.write { reopen(periodId) }
            if (result is Outcome.Ok) sync.syncAfterCommit()
            return result
        }

        private suspend fun reopen(periodId: String): Outcome<Unit, RecurringError> {
            val period = repository.getPeriod(periodId)
            val row = period?.transactionId?.let { ledger.getTransaction(it) }
            return when {
                period == null -> {
                    Outcome.Err(RecurringError.NotFound)
                }

                period.status == PeriodStatus.OPEN || row?.source == TransactionSource.RECURRING -> {
                    Outcome.Err(RecurringError.PeriodChanged)
                }

                else -> {
                    val rejected = period.rejectedTransactionIds + listOfNotNull(period.transactionId)
                    val open = period.reopenedByUser(clock.millis()).copy(rejectedTransactionIds = rejected)
                    repository.updatePeriod(open)
                    Outcome.Ok(Unit)
                }
            }
        }
    }
