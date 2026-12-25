package io.github.toanhp123.finote.domain.recurring.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.recurring.model.DueBill
import io.github.toanhp123.finote.domain.recurring.model.LedgerSnapshot
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringMonth
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private const val MAX_EARLY_DAYS = 31L

// An asked period starts at most 4 days after its due date, so the earliest date that can still count is 3 days
// before the month, and its payment window starts 31 days before that.
private const val DAYS_READ_BEFORE_MONTH = 34L

private data class DueDate(
    val plan: RecurringPlan,
    val date: LocalDate,
)

private val earliestDueFirst = compareBy<DueDate>({ it.date }, { it.plan.createdAt }, { it.plan.id })

private val earliestRowFirst = compareBy<Transaction>({ it.timestamp }, { it.createdAt }, { it.id })

/** The first day whose rows [monthDues] of [today] needs. There is no last one: a later-dated payment counts. */
fun monthDuesReadFrom(today: LocalDate): LocalDate = today.withDayOfMonth(1).minusDays(DAYS_READ_BEFORE_MONTH)

/** The questions of [today] and the bills still due in its month, from the same periods. */
fun recurringMonth(
    plans: List<RecurringPlan>,
    ledger: LedgerSnapshot,
    accounts: Map<String, Account>,
    today: LocalDate,
    zone: ZoneId,
): RecurringMonth =
    RecurringMonth(
        questions =
            recurringQuestions(plans, ledger.periods.filter { it.status == PeriodStatus.OPEN }, accounts, today),
        dues = monthDues(plans, ledger.periods, ledger.rows, accounts, today, zone),
    )

/**
 * The expense bills of the month of [today] that the ledger does not hold a payment for yet. [periods] are those of
 * every status: a paid or skipped one takes its date, and a row that one links to pays nothing else. A paid one whose
 * row is not live in [rows] counts as open, so [rows] must reach back to the start of the earliest payment window.
 */
fun monthDues(
    plans: List<RecurringPlan>,
    periods: List<RecurringPeriod>,
    rows: List<Transaction>,
    accounts: Map<String, Account>,
    today: LocalDate,
    zone: ZoneId,
): MonthDues {
    val live = rows.filter { it.deletedAt == null }
    val liveIds = live.mapTo(HashSet()) { it.id }
    // A deleted payment leaves "spent" at once but its period reopens at the next sync, so it counts as open already.
    val current =
        periods.map {
            val isLost = it.status == PeriodStatus.PAID && it.transactionId !in liveIds
            if (isLost) it.copy(status = PeriodStatus.OPEN, transactionId = null) else it
        }
    val periodsByPlan = current.groupBy { it.planId }
    val dueDates =
        plans
            .filter { it.isActive && it.type == TransactionType.EXPENSE && it.isUsable(accounts) }
            .flatMap { plan ->
                plan.waitingDates(periodsByPlan[plan.id].orEmpty(), accounts, today).map { DueDate(plan, it) }
            }
    val bills =
        dueDates
            .withoutPaid(current, live, zone)
            .groupBy({ it.plan }, { it.date })
            .map { (plan, dates) -> DueBill(plan, dates) }
            .sortedWith(compareBy({ it.dates.first() }, { it.plan.name }))
    return MonthDues(YearMonth.from(today), bills)
}

// The dates that wait for a payment as far as the plan and its periods know; the ledger is looked at afterwards.
private fun RecurringPlan.waitingDates(
    periods: List<RecurringPeriod>,
    accounts: Map<String, Account>,
    today: LocalDate,
): List<LocalDate> {
    val month = YearMonth.from(today)
    val first = month.atDay(1)
    // An older period counts only until it is asked about; from then on it is a question, not a bill to come.
    val open =
        periods
            .filter { it.status == PeriodStatus.OPEN }
            .filter {
                YearMonth.from(it.dueDate) == month ||
                    (it.dueDate < first && questionDate(this, it, accounts)?.isAfter(today) == true)
            }.map { it.dueDate }
    // nextDueDate can be stale until a sync runs: start no earlier than this month and skip the dates with a period.
    val taken = periods.mapTo(HashSet()) { it.dueDate }
    val scheduled = dueDatesBetween(maxOf(nextDueDate, first), month.atEndOfMonth()).filterNot { it in taken }
    return open + scheduled
}

// Earliest date first, each takes the earliest free [rows] entry that pays it; the result is in that date order.
private fun List<DueDate>.withoutPaid(
    periods: List<RecurringPeriod>,
    rows: List<Transaction>,
    zone: ZoneId,
): List<DueDate> {
    val linked = periods.mapNotNullTo(HashSet()) { it.transactionId }
    val free =
        rows
            .filter { it.id !in linked }
            .sortedWith(earliestRowFirst)
            .toMutableList()
    val rejected = periods.associate { (it.planId to it.dueDate) to it.rejectedTransactionIds }
    return sortedWith(earliestDueFirst).filter { (plan, date) ->
        // From half an interval before, so a late payment of last month counts, to the day before the next date.
        val next = plan.firstDueFrom(date.plusDays(1))
        val from = date.minusDays(minOf(MAX_EARLY_DAYS, daysBetween(date, next) / 2))
        val refused = rejected[plan.id to date].orEmpty()
        // The cheap tests first: dating a row needs the time zone rules.
        val payment =
            free.indexOfFirst {
                plan.hasSameRoute(it) && it.amount == plan.amount && it.id !in refused &&
                    it.localDate(zone).let { paidOn -> paidOn >= from && paidOn < next }
            }
        if (payment >= 0) free.removeAt(payment)
        payment < 0
    }
}
