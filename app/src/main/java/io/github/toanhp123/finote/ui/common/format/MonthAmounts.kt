package io.github.toanhp123.finote.ui.common.format

import io.github.toanhp123.finote.domain.report.model.MonthAmount
import java.time.YearMonth

private const val MIN_MONTHS = 2

/** Mean of the months with rows before [viewed], floored; null without one. */
fun earlierAverageOf(
    months: List<MonthAmount>,
    viewed: YearMonth,
): Long? {
    val earlier = months.filter { it.hasRows && it.month < viewed }
    if (earlier.isEmpty()) return null
    val sum = earlier.fold(0L) { total, month -> Math.addExact(total, month.amount) }
    return Math.floorDiv(sum, earlier.size.toLong())
}

/** A chart of months says something: two months with rows, and one amount that is not 0. */
fun isMonthsShown(months: List<MonthAmount>): Boolean =
    months.count { it.hasRows } >= MIN_MONTHS && months.any { it.amount != 0L }
