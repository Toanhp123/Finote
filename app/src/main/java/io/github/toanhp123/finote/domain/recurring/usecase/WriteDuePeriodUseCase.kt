package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.common.commit
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.service.matchPeriods
import io.github.toanhp123.finote.domain.recurring.service.matchWindow
import io.github.toanhp123.finote.domain.recurring.service.willWrite
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.service.manualTimestamp
import io.github.toanhp123.finote.domain.transaction.usecase.AddTransactionUseCase
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

class WriteDuePeriodUseCase
    @Inject
    constructor(
        private val repository: RecurringRepository,
        private val accounts: AccountRepository,
        private val addTransaction: AddTransactionUseCase,
        private val tx: TransactionRunner,
        private val clock: Clock,
    ) {
        /**
         * Writes the row of one period in its own write transaction, when the period is still open, due, the app's to
         * write and not in the ledger yet. A row found there is linked instead. A period the app must not or cannot
         * write is blocked, so it becomes a question.
         */
        suspend operator fun invoke(
            periodId: String,
            today: LocalDate,
        ) {
            val result = tx.write { write(periodId, today) }
            // A transaction of its own: a failed nested write spoils the whole outer one (see RoomTransactionRunner).
            if (result is Outcome.Err) tx.commit { block(periodId) }
        }

        // Everything is read again here: the ledger and the plan may have changed since the caller looked.
        private suspend fun write(
            periodId: String,
            today: LocalDate,
        ): Outcome<Unit, TransactionError> {
            val period =
                repository.getPeriod(periodId)?.takeIf { it.status == PeriodStatus.OPEN && it.dueDate <= today }
            val plan = period?.let { repository.getPlan(it.planId) }
            if (plan == null || !willWrite(plan, period, accounts.byId(listOf(plan)))) return Outcome.Ok(Unit)
            val match = repository.findMatches(listOf(plan), listOf(period), clock.zone)[period.id]
            val time = manualTimestamp(period.dueDate, clock)
            return when {
                match != null -> {
                    repository.pay(period, match, clock.millis())
                    Outcome.Ok(Unit)
                }

                // Nothing is written ahead of the clock, which may stand before the day the caller took as today.
                time > clock.millis() -> {
                    Outcome.Ok(Unit)
                }

                // A balance corrected after that time may already include the payment.
                repository.hasAdjustmentAfter(plan.accountIds, time) -> {
                    block(period.id)
                    Outcome.Ok(Unit)
                }

                else -> {
                    val row = plan.toRow(time)
                    addTransaction(row).also { if (it is Outcome.Ok) repository.pay(period, row.id, clock.millis()) }
                }
            }
        }

        private suspend fun block(periodId: String) {
            val period = repository.getPeriod(periodId)?.takeIf { it.status == PeriodStatus.OPEN } ?: return
            repository.updatePeriod(period.copy(isWriteBlocked = true, updatedAt = clock.millis()))
        }
    }

/** The row a plan books, for an automatic write and for "Record payment". */
internal fun RecurringPlan.toRow(
    time: Long,
    amount: Long = this.amount,
) = Transaction(
    id = UUID.randomUUID().toString(),
    amount = amount,
    feeAmount = 0,
    type = type,
    adjustmentDirection = null,
    accountId = accountId,
    toAccountId = toAccountId,
    categoryId = categoryId,
    merchantName = merchantName,
    note = name,
    source = TransactionSource.RECURRING,
    timestamp = time,
    deletedAt = null,
    createdAt = time,
    updatedAt = time,
)

/** The accounts of [plans] by id, soft-deleted ones included. */
internal suspend fun AccountRepository.byId(plans: List<RecurringPlan>): Map<String, Account> =
    plans.flatMapTo(HashSet()) { it.accountIds }.mapNotNull { getAccount(it) }.associateBy { it.id }

/**
 * Which unlinked ledger row pays which of [periods], as period id to row id. [periods] must be open; a period of a plan
 * not in [plans] is left out. The sync passes active, usable plans; an answer passes its own, paused or not.
 */
internal suspend fun RecurringRepository.findMatches(
    plans: List<RecurringPlan>,
    periods: List<RecurringPeriod>,
    zone: ZoneId,
): Map<String, String> {
    val planIds = plans.mapTo(HashSet()) { it.id }
    val open = periods.filter { it.planId in planIds }
    if (open.isEmpty()) return emptyMap()
    val margin = plans.maxOf { it.matchWindow }.toLong()
    val from = open.minOf { it.dueDate }.minusDays(margin)
    val until = open.maxOf { it.dueDate }.plusDays(margin + 1)
    val rows =
        getUnlinkedRows(
            accountIds = plans.flatMapTo(HashSet()) { it.accountIds },
            from = from.startMillis(zone),
            until = until.startMillis(zone),
        )
    return matchPeriods(plans, open, rows, zone)
}

internal fun LocalDate.startMillis(zone: ZoneId): Long = atStartOfDay(zone).toInstant().toEpochMilli()

internal suspend fun RecurringRepository.pay(
    period: RecurringPeriod,
    transactionId: String,
    now: Long,
) = updatePeriod(period.copy(status = PeriodStatus.PAID, transactionId = transactionId, updatedAt = now))
