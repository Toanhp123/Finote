package io.github.toanhp123.finote.ui.analysis.logic

import io.github.toanhp123.finote.domain.report.model.IncomeReport
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.ui.common.format.PeriodChange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

class IncomeChangeTest {
    private fun report(
        income: Long,
        lastMonth: Long,
        percent: Int? = null,
        hasFutureRows: Boolean = false,
    ) = MonthReport(
        month = YearMonth.of(2026, 11),
        income = income,
        expense = 0,
        net = income,
        buckets = emptyList(),
        merchants = emptyList(),
        expenseByCategory = emptyMap(),
        pace = Pace(percent = null, thisMonth = emptyList(), lastMonth = emptyList()),
        hasFutureRows = hasFutureRows,
        incomeReport = IncomeReport(lastMonth = lastMonth, percent = percent),
    )

    @Test
    fun `change is this month minus the same days of last month`() {
        assertEquals(PeriodChange(300, 30), incomeChangeOf(report(1_300, 1_000, percent = 30)))
        assertEquals(PeriodChange(-1_000, -100), incomeChangeOf(report(0, 1_000, percent = -100)))
    }

    @Test
    fun `no change with a zero baseline or with future rows`() {
        assertNull(incomeChangeOf(report(1_300, 0)))
        assertNull(incomeChangeOf(report(1_300, 1_000, percent = 30, hasFutureRows = true)))
    }
}
