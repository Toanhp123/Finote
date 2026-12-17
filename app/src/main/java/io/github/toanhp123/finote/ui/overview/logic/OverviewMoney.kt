package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import java.math.BigDecimal
import java.math.RoundingMode

private const val PERCENT = 100L
private const val MIN_TREND_MONTHS = 2

/** The rows a list on Overview shows before its "view all" row, and the buckets the share caption sums. */
const val TOP_ROWS = 3

/** Sum of the buckets above zero: the base of every share, so no share passes 100%. */
fun positiveTotal(buckets: List<BucketTotal>): Long = buckets.sumOf { it.amount.coerceAtLeast(0) }

/** Whole percent of [amount] in [positiveTotal], rounded half up. Null for a zero or negative amount or base. */
fun share(
    amount: Long,
    positiveTotal: Long,
): Int? =
    if (amount <= 0 || positiveTotal <= 0) {
        null
    } else {
        BigDecimal(amount)
            .multiply(BigDecimal(PERCENT))
            .divide(BigDecimal(positiveTotal), 0, RoundingMode.HALF_UP)
            .toInt()
    }

/**
 * Whole percent of the positive total that the [TOP_ROWS] largest buckets take, rounded down. Null without a
 * positive bucket. It sums as `BigDecimal`, so a total near the `Long` range cannot overflow the `* 100`.
 */
fun topShareOf(buckets: List<BucketTotal>): Int? {
    val positive = buckets.map { it.amount }.filter { it > 0 }.sortedDescending()
    val total = positive.sumOf { BigDecimal(it) }
    return if (total.signum() == 0) {
        null
    } else {
        positive
            .take(TOP_ROWS)
            .sumOf { BigDecimal(it) }
            .multiply(BigDecimal(PERCENT))
            .divide(total, 0, RoundingMode.DOWN)
            .toInt()
    }
}

/** The trend block shows when at least two of its months hold a row: one column says nothing. */
fun isTrendShown(trend: List<TrendColumn>): Boolean = trend.count { it.hasRows } >= MIN_TREND_MONTHS
