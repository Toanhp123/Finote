package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.port.RecurringNotifier
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import javax.inject.Inject

class DeleteRecurringPlanUseCase
    @Inject
    constructor(
        private val repository: RecurringRepository,
        private val notifier: RecurringNotifier,
        private val tx: TransactionRunner,
        private val sync: SyncRecurringUseCase,
    ) {
        /** Hard-deletes a plan and its periods. The rows they paid stay in the ledger. */
        suspend operator fun invoke(id: String): Outcome<Unit, RecurringError> {
            val result = tx.write { delete(id) }
            if (result is Outcome.Ok) {
                try {
                    sync.syncAfterCommit()
                } finally {
                    // After the sync, which waits for the lock: a reminder a running pass was about to post goes too.
                    // Also when the caller left the screen: no later sync cancels it.
                    notifier.cancel(id)
                }
            }
            return result
        }

        private suspend fun delete(id: String): Outcome<Unit, RecurringError> {
            if (repository.getPlan(id) == null) return Outcome.Err(RecurringError.NotFound)
            repository.deletePlan(id)
            return Outcome.Ok(Unit)
        }
    }
