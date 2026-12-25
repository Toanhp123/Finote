package io.github.toanhp123.finote.ui.analysis.logic

import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

class CashFlowNoteTest {
    private fun noteOf(
        income: Long,
        expense: Long,
    ) = cashFlowNoteOf(
        MonthReport(
            month = YearMonth.of(2026, 11),
            income = income,
            expense = expense,
            net = Math.subtractExact(income, expense),
            buckets = emptyList(),
            merchants = emptyList(),
            expenseByCategory = emptyMap(),
            pace = Pace(null, emptyList(), emptyList()),
            hasFutureRows = false,
        ),
    )

    @Test
    fun `the kept share floors`() {
        assertEquals(CashFlowNote.Kept(66), noteOf(3_000_000, 1_000_000))
    }

    @Test
    fun `net zero keeps 0 percent`() {
        assertEquals(CashFlowNote.Kept(0), noteOf(1_000_000, 1_000_000))
    }

    @Test
    fun `spending above income says by how much, also with no income`() {
        assertEquals(CashFlowNote.Overspent(500_000), noteOf(1_000_000, 1_500_000))
        assertEquals(CashFlowNote.Overspent(70_000), noteOf(0, 70_000))
    }

    @Test
    fun `no note without income, or when refunds pass spending`() {
        assertNull(noteOf(0, 0))
        assertNull(noteOf(0, -20_000))
        assertNull(noteOf(1_000_000, -20_000))
    }

    @Test
    fun `a large net does not overflow`() {
        assertEquals(CashFlowNote.Kept(100), noteOf(Long.MAX_VALUE / 2, 0))
    }
}
