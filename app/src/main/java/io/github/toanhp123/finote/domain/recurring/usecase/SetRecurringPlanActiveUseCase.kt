package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.port.RecurringNotifier
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.service.restartDate
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

class SetRecurringPlanActiveUseCase
    @Inject
    constructor(
        private val repository: RecurringRepository,
        private val notifier: RecurringNotifier,
        private val tx: TransactionRunner,
        private val clock: Clock,
        private val sync: SyncRecurringUseCase,
    ) {
        /**
         * Pauses or resumes a plan; a plan already in that state is left as it is. A pause keeps late and
         * write-blocked periods. A resume makes up nothing for the dates that passed, and writes nothing late.
         */
        suspend operator fun invoke(
            id: String,
            isActive: Boolean,
        ): Outcome<Unit, RecurringError> {
            val result = tx.write { change(id, isActive) }
            if (result is Outcome.Ok) {
                try {
                    sync.syncAfterCommit()
                } finally {
                    // After the sync, which waits for the lock: a reminder a running pass was about to post goes too.
                    // Also when the caller left the screen: no later sync cancels it.
                    if (!isActive) notifier.cancel(id)
                }
            }
            return result
        }

        private suspend fun change(
            id: String,
            isActive: Boolean,
        ): Outcome<Unit, RecurringError> {
            val plan = repository.getPlan(id) ?: return Outcome.Err(RecurringError.NotFound)
            if (plan.isActive != isActive) {
                if (isActive) resume(plan) else pause(plan)
            }
            return Outcome.Ok(Unit)
        }

        private suspend fun pause(plan: RecurringPlan) {
            val today = LocalDate.now(clock)
            val future =
                repository.getPeriods(plan.id).filter {
                    it.status == PeriodStatus.OPEN && !it.isWriteBlocked && it.dueDate > today
                }
            repository.deletePeriods(future.mapTo(HashSet()) { it.id })
            repository.updatePlan(plan.copy(isActive = false, updatedAt = clock.millis()))
        }

        private suspend fun resume(plan: RecurringPlan) {
            val today = LocalDate.now(clock)
            repository.updatePlan(
                plan.copy(
                    isActive = true,
                    nextDueDate = plan.restartDate(today, repository.getPeriods(plan.id)),
                    autoWriteFrom = today,
                    updatedAt = clock.millis(),
                ),
            )
        }
    }
