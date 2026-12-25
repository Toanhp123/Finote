package io.github.toanhp123.finote.ui.common.format

import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.recurring.model.DueBill
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.recurring.testPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class BudgetWordingTest {
    private val november = YearMonth.of(2026, 11)

    private fun status(
        available: Long,
        spent: Long,
        state: BudgetState,
        month: YearMonth = november,
    ) = BudgetStatus(testBudget("b", month), spent, 0, available, state, percent = null)

    // One bill of [total]; no bill at all for zero.
    private fun dues(
        total: Long,
        month: YearMonth = november,
    ): MonthDues {
        val bill = DueBill(testPlan(amount = total), listOf(month.atDay(20)))
        return MonthDues(month, listOf(bill).filter { total > 0 })
    }

    // [bills] null: the dues are unknown.
    private fun assertFigures(
        available: Long,
        spent: Long,
        bills: Long?,
        headline: SpendHeadline,
        perDay: Long?,
    ) {
        val status = status(available, spent, BudgetState.NORMAL)
        val dues = bills?.let { dues(it) }
        val row = "$available, $spent, $bills"

        assertEquals(row, headline, spendHeadlineOf(status, dues))
        assertEquals(row, perDay, perDayOf(status, dues, LocalDate.of(2026, 11, 15)))
    }

    @Test
    fun `over by 1 dong says Vuot with 1 over`() {
        val over = status(available = 1_000, spent = 1_001, state = BudgetState.OVER)

        assertEquals(R.string.budget_word_over, wordOf(over))
        assertEquals(1L, overByOf(over))
        assertNull(leftOf(over))
    }

    @Test
    fun `exactly used up says Het`() {
        val used = status(available = 1_000, spent = 1_000, state = BudgetState.OVER)

        assertEquals(R.string.budget_word_used_up, wordOf(used))
        assertNull(overByOf(used))
        assertNull(leftOf(used))
    }

    @Test
    fun `available below zero says Het even with spending and shows no amount`() {
        val below = status(available = -500, spent = 300, state = BudgetState.OVER)

        assertEquals(R.string.budget_word_used_up, wordOf(below))
        assertNull(overByOf(below))
        assertNull(leftOf(below))
    }

    @Test
    fun `warning says Sap het and still shows what is left`() {
        val warning = status(available = 1_000, spent = 850, state = BudgetState.WARNING)

        assertEquals(R.string.budget_word_near, wordOf(warning))
        assertEquals(150L, leftOf(warning))
    }

    @Test
    fun `normal has no word`() {
        assertNull(wordOf(status(available = 1_000, spent = 100, state = BudgetState.NORMAL)))
    }

    @Test
    fun `per day is left over days left including today and null when nothing is left`() {
        val fresh = status(available = 3_000_000, spent = 0, state = BudgetState.NORMAL)
        // 15 November: 16 days left including today.
        assertEquals(3_000_000L / 16, perDayOf(fresh, dues(0), LocalDate.of(2026, 11, 15)))
        assertEquals(3_000_000L, perDayOf(fresh, dues(0), LocalDate.of(2026, 11, 30)))

        val used = status(available = 1_000, spent = 1_000, state = BudgetState.OVER)
        assertNull(perDayOf(used, dues(0), LocalDate.of(2026, 11, 15)))
    }

    @Test
    fun `the headline and the per day amount follow what is left after the bills`() {
        val free = SpendCase.FREE
        val billsOver = SpendCase.BILLS_OVER
        assertFigures(12_000_000, 8_450_000, 3_480_000, SpendHeadline(free, 70_000, false), 4_375)
        assertFigures(12_000_000, 8_450_000, null, SpendHeadline(SpendCase.UNKNOWN, 3_550_000, false), null)
        assertFigures(12_000_000, 8_450_000, 0, SpendHeadline(free, 3_550_000, false), 221_875)
        assertFigures(12_000_000, 8_450_000, 3_550_000, SpendHeadline(free, 0, false), null)
        assertFigures(12_000_000, 8_450_000, 4_000_000, SpendHeadline(billsOver, -450_000, true), null)
        assertFigures(12_000_000, 12_000_000, 500_000, SpendHeadline(billsOver, -500_000, true), null)
        assertFigures(12_000_000, 12_000_000, 0, SpendHeadline(free, 0, true), null)
        assertFigures(12_000_000, 12_500_000, 500_000, SpendHeadline(SpendCase.OVER, -500_000, true), null)
        assertFigures(0, -200_000, 0, SpendHeadline(SpendCase.NOTHING_AVAILABLE, 0, true), null)
    }

    @Test
    fun `dues of another month are unknown`() {
        val status = status(available = 1_000_000, spent = 0, state = BudgetState.NORMAL)
        val october = dues(100_000, november.minusMonths(1))

        assertNull(freeOf(status, october))
        assertNull(perDayOf(status, october, LocalDate.of(2026, 11, 15)))
        assertEquals(SpendCase.UNKNOWN, spendHeadlineOf(status, october).case)
    }

    @Test
    fun `the headline string carries no amount`() {
        assertEquals("SpendHeadline(case=FREE)", SpendHeadline(SpendCase.FREE, 70_000, false).toString())
    }

    @Test
    fun `today marker only in the current month`() {
        // 7 December, 31 days: the middle of day 7 is 6.5 days in.
        assertEquals(6.5f / 31, todayMarkerOf(LocalDate.of(2026, 12, 7), isCurrentMonth = true)!!, 1e-6f)
        assertNull(todayMarkerOf(LocalDate.of(2026, 12, 7), isCurrentMonth = false))
    }

    @Test
    fun `headline is what is left until nothing is`() {
        val healthy = status(available = 1_000, spent = 100, state = BudgetState.NORMAL)
        val near = status(available = 1_000, spent = 850, state = BudgetState.WARNING)

        assertEquals(BudgetHeadline(900L, isAlert = false), headlineOf(healthy))
        assertEquals(BudgetHeadline(150L, isAlert = false), headlineOf(near))
    }

    @Test
    fun `headline of a breach is the minus amount, or zero when there is no figure to be over`() {
        val over = status(available = 1_000, spent = 1_250, state = BudgetState.OVER)
        val used = status(available = 1_000, spent = 1_000, state = BudgetState.OVER)
        val below = status(available = -500, spent = 300, state = BudgetState.OVER)

        assertEquals(BudgetHeadline(-250L, isAlert = true), headlineOf(over))
        assertEquals(BudgetHeadline(0L, isAlert = true), headlineOf(used))
        assertEquals(BudgetHeadline(0L, isAlert = true), headlineOf(below))
    }
}
