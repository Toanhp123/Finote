package io.github.toanhp123.finote.ui.common.format

import io.github.toanhp123.finote.domain.report.model.MonthReport

/** Spending against the same days of last month. [percent] is null when there is no basis for one. */
data class SpentChange(
    val amount: Long,
    val percent: Int?,
) {
    // Money must never reach a log or crash report.
    override fun toString() = "SpentChange"
}

/** Null without a last month, and with future rows: the two periods are then unequal. */
fun spentChangeOf(report: MonthReport): SpentChange? {
    val last = report.pace.lastMonth.lastOrNull()
    if (report.hasFutureRows || last == null) return null
    val spent = report.pace.thisMonth.lastOrNull() ?: 0L
    return SpentChange(Math.subtractExact(spent, last), report.pace.percent)
}
