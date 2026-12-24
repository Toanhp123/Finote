package io.github.toanhp123.finote.domain.trash.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.common.endOfDayExclusive
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.service.daysBetween
import io.github.toanhp123.finote.domain.recurring.service.hasSameRoute
import io.github.toanhp123.finote.domain.recurring.service.isUsable
import io.github.toanhp123.finote.domain.recurring.service.localDate
import io.github.toanhp123.finote.domain.recurring.service.matchPeriods
import io.github.toanhp123.finote.domain.recurring.service.matchWindow
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning
import java.time.Instant
import java.time.ZoneId

/**
 * Why restoring the [picked] rows may leave a wrong balance. [adjustments] are the live ones and the picked ones;
 * [merged] are the accounts that were merged into another.
 */
fun correctionWarnings(
    picked: List<Transaction>,
    adjustments: List<Transaction>,
    merged: List<Account>,
    zone: ZoneId,
): Set<RestoreWarning> {
    var corrected = 0
    var mergedInto = 0
    for (row in picked) {
        val deletedAt = checkNotNull(row.deletedAt)
        // A deleted row touches nothing, so ask about the row as it will be.
        val restored = row.copy(deletedAt = null)
        val isCorrectedAfter =
            adjustments.any {
                it.id != row.id &&
                    it.createdAt >= deletedAt &&
                    restored.touches(it.accountId) &&
                    row.timestamp < endOfDayExclusive(it.createdDate(zone), zone)
            }
        if (isCorrectedAfter) corrected++
        val isMergedAfter =
            merged.any { source ->
                val mergedAt = source.deletedAt
                val target = source.mergedIntoId
                mergedAt != null && mergedAt >= deletedAt && target != null && restored.touches(target)
            }
        if (isMergedAfter) mergedInto++
    }
    val corrections = picked.count { it.type == TransactionType.ADJUSTMENT }
    return setOfNotNull(
        RestoreWarning.CorrectedAfter(corrected).takeIf { corrected > 0 },
        RestoreWarning.MergedAfter(mergedInto).takeIf { mergedInto > 0 },
        RestoreWarning.IsCorrection(corrections).takeIf { corrections > 0 },
    )
}

/**
 * Whether a picked row may pay a period that is already paid. [accountById] holds the plans' accounts as they are after
 * the restore, and [liveAfter] the ids of the rows that are live then.
 */
fun periodWarning(
    picked: List<Transaction>,
    plans: List<RecurringPlan>,
    periods: List<RecurringPeriod>,
    accountById: Map<String, Account>,
    liveAfter: Set<String>,
    zone: ZoneId,
): RestoreWarning? {
    val paid = periods.filter { it.status == PeriodStatus.PAID && it.transactionId in liveAfter }
    // A period whose payer stays deleted counts as open: the next sync reopens it.
    val open =
        periods.filter {
            it.status == PeriodStatus.OPEN || (it.status == PeriodStatus.PAID && it.transactionId !in liveAfter)
        }
    val payers = paid.mapTo(HashSet()) { it.transactionId }
    val rows = picked.filter { it.id !in payers }.map { it.copy(deletedAt = null) }
    val matches = matchPeriods(plans.filter { it.isActive && it.isUsable(accountById) }, open, rows, zone)
    val matched = matches.values.toSet()
    val taken = paid + open.filter { it.id in matches }
    val planById = plans.associateBy { it.id }
    val count =
        rows.count { row ->
            row.id !in matched &&
                taken.any { period ->
                    val plan = planById[period.planId]
                    plan != null &&
                        plan.hasSameRoute(row) &&
                        plan.amount == row.amount &&
                        daysBetween(period.dueDate, row.localDate(zone)) <= plan.matchWindow
                }
        }
    return RestoreWarning.PeriodAnswered(count).takeIf { count > 0 }
}

/**
 * Whether one of [periods] that [row] could have paid was paid by another row at or after [deletedAt], that is, while
 * [row] was missing.
 */
fun isPaidInsteadOf(
    row: Transaction,
    plans: List<RecurringPlan>,
    periods: List<RecurringPeriod>,
    deletedAt: Long,
    zone: ZoneId,
): Boolean {
    val planById = plans.associateBy { it.id }
    val date = row.localDate(zone)
    return periods.any { period ->
        val plan = planById[period.planId]
        plan != null &&
            plan.hasSameRoute(row) &&
            plan.amount == row.amount &&
            daysBetween(period.dueDate, date) <= plan.matchWindow &&
            period.status == PeriodStatus.PAID &&
            period.transactionId != row.id &&
            period.updatedAt >= deletedAt &&
            row.id !in period.rejectedTransactionIds
    }
}

/** The pairs that may be one real bank account: each [returning] one with a [live] or another returning one. */
fun sameBankWarnings(
    returning: List<Account>,
    live: List<Account>,
): Set<RestoreWarning> {
    val returningIds = returning.mapTo(HashSet()) { it.id }
    val liveAfter = live + returning
    return returning
        .filter { it.bankPackageName != null }
        .flatMap { account ->
            liveAfter
                .filter {
                    it.id != account.id && it.bankPackageName == account.bankPackageName && it.type == account.type
                }.map { other ->
                    // Both coming back: one order for the pair, so it is asked once.
                    if (other.id in returningIds && other.id < account.id) {
                        RestoreWarning.SameBankAccount(other.id, account.id)
                    } else {
                        RestoreWarning.SameBankAccount(account.id, other.id)
                    }
                }
        }.toSet()
}

private fun Transaction.createdDate(zone: ZoneId) = Instant.ofEpochMilli(createdAt).atZone(zone).toLocalDate()
