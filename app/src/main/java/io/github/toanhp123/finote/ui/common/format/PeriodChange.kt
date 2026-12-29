package io.github.toanhp123.finote.ui.common.format

import io.github.toanhp123.finote.domain.report.model.MonthReport

/** A figure against the baseline of last month. [percent] is null when there is no basis for one. */
data class PeriodChange(
    val amount: Long,
    val percent: Int?,
) {
    // Money must never reach a log or crash report.
    override fun toString() = "PeriodChange"
}

/** Spending against the same days of last month. Null without a last month, and with future rows. */
fun spentChangeOf(report: MonthReport): PeriodChange? {
    val last = report.pace.lastMonth.lastOrNull()
    if (report.hasFutureRows || last == null) return null
    val spent = report.pace.thisMonth.lastOrNull() ?: 0L
    return PeriodChange(Math.subtractExact(spent, last), report.pace.percent)
}
