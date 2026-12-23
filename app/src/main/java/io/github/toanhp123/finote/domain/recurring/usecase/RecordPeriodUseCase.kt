package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.error.ConfirmReason
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.service.canRecord
import io.github.toanhp123.finote.domain.recurring.service.isTracked
import io.github.toanhp123.finote.domain.transaction.service.manualTimestamp
import io.github.toanhp123.finote.domain.transaction.usecase.AddTransactionUseCase
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

class RecordPeriodUseCase
    @Inject
    constructor(
        private val repository: RecurringRepository,
        private val accounts: AccountRepository,
        private val addTransaction: AddTransactionUseCase,
        private val tx: TransactionRunner,
        private val clock: Clock,
        private val sync: SyncRecurringUseCase,
    ) {
        /**
         * "Record payment": pays an open period with a row of [amount] on [date]. A row that matches the period is
         * linked instead and nothing is written. A row that only may be the payment is refused until [confirmed].
         */
        suspend operator fun invoke(
            periodId: String,
            amount: Long,
            date: LocalDate,
            confirmed: Set<ConfirmReason> = emptySet(),
        ): Outcome<Unit, RecurringError> {
            val result =
                tx.write {
                    when (val found = repository.getOpenPeriod(periodId)) {
                        is Outcome.Err -> found
                        is Outcome.Ok -> record(found.value, amount, date, confirmed)
                    }
                }
            if (result is Outcome.Ok) sync.syncAfterCommit()
            return result
        }

        private suspend fun record(
            period: RecurringPeriod,
            amount: Long,
            date: LocalDate,
            confirmed: Set<ConfirmReason>,
        ): Outcome<Unit, RecurringError> {
            val plan = checkNotNull(repository.getPlan(period.planId))
            val accountById = accounts.byId(listOf(plan))
            val refusal = refusal(plan, period, accountById, amount, date)
            val match =
                if (refusal == null) {
                    repository.findMatches(listOf(plan), listOf(period), clock.zone)[period.id]
                } else {
                    null
                }
            return when {
                refusal != null -> {
                    Outcome.Err(refusal)
                }

                match != null -> {
                    repository.pay(period, match, clock.millis())
                    Outcome.Ok(Unit)
                }

                else -> {
                    book(plan, period, accountById, amount, date, confirmed)
                }
            }
        }

        private suspend fun refusal(
            plan: RecurringPlan,
            period: RecurringPeriod,
            accountById: Map<String, Account>,
            amount: Long,
            date: LocalDate,
        ): RecurringError? {
            val today = LocalDate.now(clock)
            return when {
                amount <= 0 -> RecurringError.InvalidAmount
                date > today -> RecurringError.InvalidDate
                !canRecord(plan, period, accountById, today) -> RecurringError.TooEarly
                plan.isTracked(accountById) && repository.hasPendingNotifications() -> RecurringError.StillReading
                else -> null
            }
        }

        private suspend fun reasonsToAsk(
            plan: RecurringPlan,
            period: RecurringPeriod,
            accountById: Map<String, Account>,
            amount: Long,
            time: Long,
        ): Set<ConfirmReason> =
            buildSet {
                // Notes exist only at the plan's amount, so ask with the typed one: a card payment changes every month.
                repository
                    .candidates(plan.copy(amount = amount), period, accountById, clock.zone)
                    .filter { it.transaction.amount == amount }
                    .forEach { add(ConfirmReason.SameAmount(it.transaction.id)) }
                // A balance corrected after that time may already include the payment.
                if (repository.hasAdjustmentAfter(plan.accountIds, time)) add(ConfirmReason.AdjustedAfter)
            }

        private suspend fun book(
            plan: RecurringPlan,
            period: RecurringPeriod,
            accountById: Map<String, Account>,
            amount: Long,
            date: LocalDate,
            confirmed: Set<ConfirmReason>,
        ): Outcome<Unit, RecurringError> {
            val time = manualTimestamp(date, clock)
            val reasons = reasonsToAsk(plan, period, accountById, amount, time)
            if (!confirmed.containsAll(reasons)) return Outcome.Err(RecurringError.NeedsConfirmation(reasons))
            val row = plan.toRow(time, amount)
            return when (val added = addTransaction(row)) {
                // Err out of this block too: a failed nested write spoils the whole one (see RoomTransactionRunner).
                is Outcome.Err -> {
                    Outcome.Err(RecurringError.Ledger(added.error))
                }

                is Outcome.Ok -> {
                    repository.pay(period, row.id, clock.millis())
                    added
                }
            }
        }
    }

/** The period an answer is for. Read it inside the write of the answer: another one may have been first. */
internal suspend fun RecurringRepository.getOpenPeriod(id: String): Outcome<RecurringPeriod, RecurringError> {
    val period = getPeriod(id)
    return when {
        period == null -> Outcome.Err(RecurringError.NotFound)
        period.status != PeriodStatus.OPEN -> Outcome.Err(RecurringError.PeriodChanged)
        else -> Outcome.Ok(period)
    }
}
