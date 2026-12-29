package io.github.toanhp123.finote.ui.analysis.logic

import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.ui.common.format.PeriodChange

/** Income against the baseline of `IncomeReport.lastMonth`. Null with a baseline of 0 or with future rows. */
fun incomeChangeOf(report: MonthReport): PeriodChange? {
    val last = report.incomeReport.lastMonth
    if (report.hasFutureRows || last == 0L) return null
    return PeriodChange(Math.subtractExact(report.income, last), report.incomeReport.percent)
}
