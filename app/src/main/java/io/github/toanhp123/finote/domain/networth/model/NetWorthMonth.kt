package io.github.toanhp123.finote.domain.networth.model

import java.time.YearMonth

/** Net worth at the close of [month], VND. [change] is the move from the month before; null for the first month. */
data class NetWorthMonth(
    val month: YearMonth,
    val total: Long,
    val change: Long?,
) {
    // Totals must never reach a log or crash report.
    override fun toString() = "NetWorthMonth"
}
