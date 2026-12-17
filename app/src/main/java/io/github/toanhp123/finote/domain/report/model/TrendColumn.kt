package io.github.toanhp123.finote.domain.report.model

import java.time.YearMonth

/** One month of the trend chart. Money is VND. [hasRows] is false for a month with nothing in it. */
data class TrendColumn(
    val month: YearMonth,
    val income: Long,
    val expense: Long,
    val hasRows: Boolean,
) {
    val net get() = Math.subtractExact(income, expense)

    // Amounts must never reach a log or crash report.
    override fun toString() = "TrendColumn(month=$month)"
}
