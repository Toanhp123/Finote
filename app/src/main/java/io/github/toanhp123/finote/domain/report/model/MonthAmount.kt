package io.github.toanhp123.finote.domain.report.model

import java.time.YearMonth

/** One month's amount in VND, negative for a net refund. [hasRows] is false for a month with no row at all. */
data class MonthAmount(
    val month: YearMonth,
    val amount: Long,
    val hasRows: Boolean,
) {
    // Amounts must never reach a log or crash report.
    override fun toString() = "MonthAmount(month=$month)"
}
