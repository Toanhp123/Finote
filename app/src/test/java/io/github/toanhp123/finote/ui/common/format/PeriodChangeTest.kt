package io.github.toanhp123.finote.ui.common.format

import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

class PeriodChangeTest {
    private fun report(
        pace: Pace,
        hasFutureRows: Boolean = false,
    ) = MonthReport(
        month = YearMonth.of(2026, 11),
        income = 0,
        expense = pace.thisMonth.lastOrNull() ?: 0,
        net = 0,
        buckets = emptyList(),
        merchants = emptyList(),
        expenseByCategory = emptyMap(),
        pace = pace,
        hasFutureRows = hasFutureRows,
    )

    @Test
    fun `change is this period minus last`() {
        val pace = Pace(percent = -25, thisMonth = listOf(100, 300), lastMonth = listOf(200, 400))

        assertEquals(PeriodChange(-100, -25), spentChangeOf(report(pace)))
    }

    @Test
    fun `no change without last month or with future rows`() {
        assertNull(spentChangeOf(report(Pace(null, listOf(300), emptyList()))))
        assertNull(spentChangeOf(report(Pace(50, listOf(300), listOf(200)), hasFutureRows = true)))
    }
}
