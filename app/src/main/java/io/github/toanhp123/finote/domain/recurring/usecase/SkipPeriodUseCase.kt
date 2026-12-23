package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import java.time.Clock
import javax.inject.Inject

class SkipPeriodUseCase
    @Inject
    constructor(
        private val repository: RecurringRepository,
        private val tx: TransactionRunner,
        private val clock: Clock,
        private val sync: SyncRecurringUseCase,
    ) {
        /** Closes an open period without a payment. */
        suspend operator fun invoke(periodId: String): Outcome<Unit, RecurringError> {
            val result =
                tx.write {
                    when (val found = repository.getOpenPeriod(periodId)) {
                        is Outcome.Err -> {
                            found
                        }

                        is Outcome.Ok -> {
                            val skipped = found.value.copy(status = PeriodStatus.SKIPPED, updatedAt = clock.millis())
                            repository.updatePeriod(skipped)
                            Outcome.Ok(Unit)
                        }
                    }
                }
            if (result is Outcome.Ok) sync.syncAfterCommit()
            return result
        }
    }
