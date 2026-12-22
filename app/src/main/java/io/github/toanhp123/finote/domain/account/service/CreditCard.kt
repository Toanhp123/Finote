package io.github.toanhp123.finote.domain.account.service

import io.github.toanhp123.finote.domain.account.model.Account
import java.time.LocalDate
import java.time.YearMonth

/**
 * The balance of a card as one notification reports it: [availableCredit] − [creditLimit], so a debt is negative.
 * Null without a limit, or without a positive available amount.
 */
fun cardReading(
    creditLimit: Long?,
    availableCredit: Long?,
): Long? =
    if (creditLimit != null && availableCredit != null && availableCredit > 0) {
        Math.subtractExact(availableCredit, creditLimit)
    } else {
        null
    }

/**
 * What the user sees of a card. [available] may be below 0 and [usedPercent] above 100. A field is null when its
 * input is not set; [usedPercent] also when the math overflows.
 */
data class CardSummary(
    val debt: Long,
    val available: Long?,
    val usedPercent: Int?,
    val nextStatement: LocalDate?,
    val nextDue: LocalDate?,
) {
    // Money must never reach a log or crash report.
    override fun toString() = "CardSummary(nextStatement=$nextStatement, nextDue=$nextDue)"
}

fun cardSummary(
    account: Account,
    today: LocalDate,
): CardSummary {
    val debt = maxOf(0L, Math.subtractExact(0L, account.currentBalance))
    val limit = account.creditLimit
    return CardSummary(
        debt = debt,
        available = limit?.let { Math.subtractExact(it, debt) },
        usedPercent = limit?.let { usedPercent(debt, it) },
        nextStatement = account.statementDay?.let { nextDayOfMonth(it, today) },
        nextDue = account.dueDay?.let { nextDayOfMonth(it, today) },
    )
}

/** First date on or after [today] with day of month [day], clamped to the month's last day. */
fun nextDayOfMonth(
    day: Int,
    today: LocalDate,
): LocalDate {
    fun YearMonth.clamped() = atDay(minOf(day, lengthOfMonth()))
    val month = YearMonth.from(today)
    val thisMonth = month.clamped()
    return if (thisMonth.isBefore(today)) month.plusMonths(1).clamped() else thisMonth
}

/** [debt] × 100 / [limit], rounded half up. */
private fun usedPercent(
    debt: Long,
    limit: Long,
): Int? =
    try {
        val scaled = Math.multiplyExact(debt, 100L)
        val remainder = scaled % limit
        val roundUp = if (remainder >= limit - remainder) 1 else 0
        Math.toIntExact(scaled / limit + roundUp)
    } catch (_: ArithmeticException) {
        null
    }
