package io.github.toanhp123.finote.domain.recurring.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction
import io.github.toanhp123.finote.domain.recurring.model.PeriodCandidate
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import java.time.ZoneId
import kotlin.math.abs

private const val CANDIDATE_DAYS = 31

/** Days around the due date that [periodCandidates] needs: the two halves of a transfer can be a few days apart. */
const val CANDIDATE_MARGIN_DAYS = CANDIDATE_DAYS + 3L

/**
 * Rows that may be the payment of this open [period], nearest amount first, then nearest date. [periods] are all
 * periods of the plan, plus the period of each linked row, of any plan. [rows] are all live rows of the plan's accounts
 * from [CANDIDATE_MARGIN_DAYS] days before to as many after the due date. A linked row is not on offer, and neither is
 * one more than [CANDIDATE_DAYS] days away, but both still count as the other half of a transfer.
 */
@Suppress("LongParameterList") // why: a pure function of everything one answer sheet reads
fun periodCandidates(
    plan: RecurringPlan,
    period: RecurringPeriod,
    periods: List<RecurringPeriod>,
    rows: List<Transaction>,
    accounts: Map<String, Account>,
    zone: ZoneId,
): List<PeriodCandidate> {
    fun daysAway(row: Transaction) = daysBetween(period.dueDate, row.localDate(zone))

    val live = rows.filter { it.deletedAt == null && daysAway(it) <= CANDIDATE_MARGIN_DAYS }
    val linked = periods.mapNotNullTo(mutableSetOf()) { it.transactionId }
    val next = periods.filter { it.planId == plan.id && it.dueDate > period.dueDate }.minByOrNull { it.dueDate }

    // The one linked row on offer: paid for this period, but matched to the next one.
    fun isEarlyMatch(row: Transaction): Boolean {
        if (next == null || next.transactionId != row.id) return false
        val date = row.localDate(zone)
        return date > period.dueDate && date < next.dueDate
    }

    return live
        .filter { daysAway(it) <= CANDIDATE_DAYS && (it.id !in linked || isEarlyMatch(it)) }
        .mapNotNull { row ->
            val action = plan.actionFor(row, live, accounts) ?: return@mapNotNull null
            PeriodCandidate(row, action, movedFrom = next?.takeIf { it.transactionId == row.id })
        }.sortedWith(compareBy({ abs(it.transaction.amount - plan.amount) }, { daysAway(it.transaction) }))
}

// Null: the row is not offered at all.
private fun RecurringPlan.actionFor(
    row: Transaction,
    live: List<Transaction>,
    accounts: Map<String, Account>,
): CandidateAction? =
    when {
        hasSameRoute(row) -> {
            CandidateAction.LINK
        }

        type != TransactionType.TRANSFER -> {
            CandidateAction.NOTE.takeIf { isPairedPayment(row) }
        }

        // Half of the transfer. Converting is safe only while the ledger cannot hold the other half.
        row.type == TransactionType.EXPENSE && row.accountId == accountId -> {
            when {
                // Its notification brings the other half, so only the plan's own amount is worth a note.
                accounts[toAccountId]?.bankPackageName != null -> CandidateAction.NOTE.takeIf { row.amount == amount }

                live.none { isIncomeHalf(it, row.amount) } -> CandidateAction.CONVERT

                else -> CandidateAction.NOTE
            }
        }

        isIncomeHalf(row, row.amount) -> {
            CandidateAction.NOTE
        }

        else -> {
            null
        }
    }

// Auto-pairing may have turned the payment of an expense or income plan into a transfer.
private fun RecurringPlan.isPairedPayment(row: Transaction): Boolean =
    row.type == TransactionType.TRANSFER &&
        row.amount == amount &&
        accountId == if (type == TransactionType.EXPENSE) row.accountId else row.toAccountId

private fun RecurringPlan.isIncomeHalf(
    row: Transaction,
    amount: Long,
): Boolean = row.type == TransactionType.INCOME && row.accountId == toAccountId && row.amount == amount
