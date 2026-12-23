package io.github.toanhp123.finote.domain.recurring.service

import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

private data class MatchPair(
    val daysApart: Long,
    val plan: RecurringPlan,
    val period: RecurringPeriod,
    val row: Transaction,
)

private val nearestFirst =
    compareBy<MatchPair>(
        { it.daysApart },
        { it.period.dueDate },
        { it.plan.createdAt },
        { it.plan.id },
        { it.row.createdAt },
        { it.row.id },
    )

/**
 * Which ledger row pays which open period, as period id to row id. [plans] are the active, usable ones; [rows] are
 * not linked to any period yet. Nearest date first, over all plans together; a row pays one period.
 */
fun matchPeriods(
    plans: List<RecurringPlan>,
    open: List<RecurringPeriod>,
    rows: List<Transaction>,
    zone: ZoneId,
): Map<String, String> {
    val planById = plans.associateBy { it.id }
    val dated = rows.filter { it.deletedAt == null }.map { it to it.localDate(zone) }
    val pairs =
        open.flatMap { period ->
            val plan = planById[period.planId] ?: return@flatMap emptyList()
            dated
                .filter { (row, _) ->
                    plan.hasSameRoute(row) && row.amount == plan.amount && row.id !in period.rejectedTransactionIds
                }.map { (row, date) -> MatchPair(daysBetween(period.dueDate, date), plan, period, row) }
                .filter { it.daysApart <= plan.matchWindow }
        }
    val matches = mutableMapOf<String, String>()
    val used = mutableSetOf<String>()
    pairs.sortedWith(nearestFirst).forEach {
        if (it.period.id !in matches && used.add(it.row.id)) matches[it.period.id] = it.row.id
    }
    return matches
}

/** Same type, account and, for a transfer, destination. An adjustment never is: no plan has that type. */
internal fun RecurringPlan.hasSameRoute(row: Transaction): Boolean =
    row.type == type && row.accountId == accountId && row.toAccountId == toAccountId

internal fun Transaction.localDate(zone: ZoneId): LocalDate = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

internal fun daysBetween(
    first: LocalDate,
    second: LocalDate,
): Long = abs(ChronoUnit.DAYS.between(first, second))
