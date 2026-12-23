package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.common.commit
import io.github.toanhp123.finote.domain.recurring.model.LostPeriod
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.model.RecurringReminder
import io.github.toanhp123.finote.domain.recurring.model.ReminderKind
import io.github.toanhp123.finote.domain.recurring.port.RecurringNotifier
import io.github.toanhp123.finote.domain.recurring.port.RecurringScheduler
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.service.dueDatesBetween
import io.github.toanhp123.finote.domain.recurring.service.firstDueFrom
import io.github.toanhp123.finote.domain.recurring.service.isUsable
import io.github.toanhp123.finote.domain.recurring.service.matchWindow
import io.github.toanhp123.finote.domain.recurring.service.questionDate
import io.github.toanhp123.finote.domain.recurring.service.reopenedByUser
import io.github.toanhp123.finote.domain.recurring.service.willWrite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.DateTimeException
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

class SyncRecurringUseCase
    @Suppress("LongParameterList") // why: each collaborator is one step of the pass
    @Inject
    constructor(
        private val repository: RecurringRepository,
        private val accounts: AccountRepository,
        private val writeDuePeriod: WriteDuePeriodUseCase,
        private val notifier: RecurringNotifier,
        private val scheduler: RecurringScheduler,
        private val tx: TransactionRunner,
        private val clock: Clock,
    ) {
        /**
         * Brings the periods up to today: opens them, reopens the ones that lost their row, links the ledger rows that
         * pay them, writes the automatic ones and sends the reminders. A second run changes nothing. Runs one at a time
         * in the whole process; never call it inside a write transaction.
         *
         * [canAsk] allows the "needs an answer" reminder, which only the background pass sends.
         */
        suspend operator fun invoke(canAsk: Boolean = false) = lock.withLock { sync(canAsk) }

        private suspend fun sync(canAsk: Boolean) {
            val today = LocalDate.now(clock)
            val due = tx.commit { openAndMatch(today) }
            // shortcut: each insert rebuilds its account, so a daily plan after a year away is slow once (N8, step 30).
            due.forEach { writeDuePeriod(it, today) }
            remind(today, canAsk)
            if (repository.getPlans().any { it.isActive }) scheduler.enable() else scheduler.disable()
        }

        /** Phase 1, inside one write transaction. Returns the ids of the periods to write, oldest first. */
        private suspend fun openAndMatch(today: LocalDate): List<String> {
            val plans = repository.getPlans().filter { it.isActive }
            val accountById = accounts.byId(plans)
            plans.forEach { open(it, accountById, today) }
            repository.getLostPeriods().forEach { reopen(it) }
            val usable = plans.filter { it.isUsable(accountById) }
            val periods = repository.getOpenPeriods()
            val matches = repository.findMatches(usable, periods, clock.zone)
            periods.forEach { period -> matches[period.id]?.let { repository.pay(period, it, clock.millis()) } }
            val planById = plans.associateBy { it.id }
            return periods
                .filter { period ->
                    val plan = planById[period.planId]
                    period.id !in matches &&
                        period.dueDate <= today &&
                        plan != null &&
                        willWrite(plan, period, accountById)
                }.map { it.id }
        }

        // All date math runs before the first write of a plan, so a failure leaves nothing half done.
        private suspend fun open(
            plan: RecurringPlan,
            accountById: Map<String, Account>,
            today: LocalDate,
        ) {
            try {
                if (plan.isUsable(accountById)) openUpTo(plan, today) else moveOn(plan, today)
            } catch (_: ArithmeticException) {
                // A plan with impossible dates is skipped; the others go on.
            } catch (_: DateTimeException) {
                // Same.
            }
        }

        private suspend fun openUpTo(
            plan: RecurringPlan,
            today: LocalDate,
        ) {
            val ahead = maxOf(plan.remindDaysBefore, plan.matchWindow).toLong()
            val dates = plan.dueDatesBetween(plan.nextDueDate, today.plusDays(ahead))
            if (dates.isEmpty()) return
            val next = plan.firstDueFrom(dates.last().plusDays(1))
            val now = clock.millis()
            // A resume after the clock went back can start before a date that already has its period.
            val taken = repository.getPeriods(plan.id).mapTo(HashSet()) { it.dueDate }
            repository.insertPeriods(dates.filterNot { it in taken }.map { newPeriod(plan.id, it, now) })
            repository.updatePlan(plan.copy(nextDueDate = next, updatedAt = now))
        }

        /**
         * An unusable account opens nothing and the dates it misses are not made up. A period opened before stays, and
         * becomes a question once the account is usable. Neither date ever moves back.
         */
        private suspend fun moveOn(
            plan: RecurringPlan,
            today: LocalDate,
        ) {
            val next = maxOf(plan.nextDueDate, plan.firstDueFrom(today))
            val from = maxOf(plan.autoWriteFrom, today)
            if (next == plan.nextDueDate && from == plan.autoWriteFrom) return
            repository.updatePlan(plan.copy(nextDueDate = next, autoWriteFrom = from, updatedAt = clock.millis()))
        }

        private fun newPeriod(
            planId: String,
            dueDate: LocalDate,
            now: Long,
        ) = RecurringPeriod(
            id = UUID.randomUUID().toString(),
            planId = planId,
            dueDate = dueDate,
            status = PeriodStatus.OPEN,
            transactionId = null,
            isWriteBlocked = false,
            rejectedTransactionIds = emptySet(),
            remindedAt = null,
            askedAt = null,
            createdAt = now,
            updatedAt = now,
        )

        /** One hidden by pairing was not deleted by the user. */
        private suspend fun reopen(lost: LostPeriod) {
            val now = clock.millis()
            val open = lost.period.copy(status = PeriodStatus.OPEN, transactionId = null, updatedAt = now)
            repository.updatePeriod(if (lost.isHiddenByPairing) open else lost.period.reopenedByUser(now))
        }

        // Not cancellable: a mark without its notification would silence that reminder for good.
        private suspend fun remind(
            today: LocalDate,
            canAsk: Boolean,
        ) = withContext(NonCancellable) {
            cancelSettled()
            if (notifier.isEnabled()) tx.commit { markReminders(today, canAsk) }.forEach(notifier::notify)
        }

        /**
         * Cancels where the announced period is no longer open. It is read back from the marks: one run marks with one
         * time and sends a question before an upcoming, then the newest due date. Stored state, not what this pass
         * changed, so a pass that failed before this point is made up by the next one.
         */
        private suspend fun cancelSettled() {
            repository.getPlans().forEach { plan ->
                val announced =
                    repository
                        .getPeriods(plan.id)
                        .filter { it.markedAt > 0 }
                        .maxWithOrNull(
                            compareBy<RecurringPeriod> { it.markedAt }
                                .thenBy { it.askedAt == it.markedAt }
                                .thenBy { it.dueDate },
                        )
                if (announced != null && announced.status != PeriodStatus.OPEN) notifier.cancel(plan.id)
            }
        }

        private val RecurringPeriod.markedAt get() = maxOf(remindedAt ?: 0, askedAt ?: 0)

        private suspend fun markReminders(
            today: LocalDate,
            canAsk: Boolean,
        ): List<RecurringReminder> {
            val plans = repository.getPlans().filter { it.isActive }
            val accountById = accounts.byId(plans)
            val open = repository.getOpenPeriods().groupBy { it.planId }
            val isAsking = canAsk && !repository.hasPendingNotifications()
            val now = clock.millis()
            return plans.mapNotNull { plan ->
                val reminders =
                    open[plan.id].orEmpty().mapNotNull { period ->
                        val isQuestion =
                            isAsking &&
                                period.askedAt == null &&
                                questionDate(plan, period, accountById)?.let { today >= it } == true
                        mark(plan, period, today, isQuestion, now)
                    }
                reminders.maxWithOrNull(compareBy<RecurringReminder> { it.kind }.thenBy { it.dueDate })
            }
        }

        /** Marks what is due for this period, sent or not, and returns the reminder that stands for it. */
        private suspend fun mark(
            plan: RecurringPlan,
            period: RecurringPeriod,
            today: LocalDate,
            isQuestion: Boolean,
            now: Long,
        ): RecurringReminder? {
            val isEveryDay = plan.frequency == RecurrenceFrequency.DAILY && plan.intervalCount == 1
            val isUpcoming =
                !isEveryDay &&
                    period.remindedAt == null &&
                    today <= period.dueDate &&
                    today >= period.dueDate.minusDays(plan.remindDaysBefore.toLong())
            if (!isUpcoming && !isQuestion) return null
            repository.updatePeriod(
                period.copy(
                    remindedAt = if (isUpcoming) now else period.remindedAt,
                    askedAt = if (isQuestion) now else period.askedAt,
                    updatedAt = now,
                ),
            )
            val kind = if (isQuestion) ReminderKind.NEEDS_ANSWER else ReminderKind.UPCOMING
            return RecurringReminder(plan.id, plan.name, period.dueDate, kind)
        }

        private companion object {
            val lock = Mutex()
        }
    }

/** The sync after a change that is committed by now: what a failure leaves undone, the next trigger does. */
internal suspend fun SyncRecurringUseCase.syncAfterCommit() {
    try {
        invoke()
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        // The change is stored. It must not look failed: saving a new plan again would make a second one.
    }
}
