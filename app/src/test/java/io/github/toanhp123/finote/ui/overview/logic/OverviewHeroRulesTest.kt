package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.recurring.model.DueBill
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.ui.overview.BudgetUi
import io.github.toanhp123.finote.ui.overview.HeroUi
import io.github.toanhp123.finote.ui.overview.OverviewState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class OverviewHeroRulesTest {
    private val november = YearMonth.of(2026, 11)
    private val loaded = BudgetUi.Loaded(total = null, attention = emptyList())

    private fun state(hero: HeroUi?) = OverviewState(month = november, today = LocalDate.of(2026, 11, 15), hero = hero)

    private fun hero(
        month: YearMonth,
        budget: BudgetUi,
    ) = HeroUi(
        month = month,
        report =
            MonthReport(
                month = month,
                income = 0,
                expense = 0,
                net = 0,
                buckets = emptyList(),
                merchants = emptyList(),
                expenseByCategory = emptyMap(),
                pace = Pace(percent = null, thisMonth = emptyList(), lastMonth = emptyList()),
                hasFutureRows = false,
            ),
        budget = budget,
        dues = null,
    )

    private fun status(available: Long) =
        BudgetStatus(testBudget("t", november), spent = 0, carry = 0, available, BudgetState.NORMAL, percent = null)

    private fun dues(amount: Long) =
        MonthDues(november, listOf(DueBill(testPlan(amount = amount), listOf(LocalDate.of(2026, 11, 20)))))

    @Test
    fun `the bills take their share of what can be spent`() {
        assertEquals(0.25f, reservedShareOf(status(available = 1_000_000), dues(250_000)))
        // Over the whole amount: the bar clamps it, the share says it as it is.
        assertEquals(2f, reservedShareOf(status(available = 1_000_000), dues(2_000_000)))
    }

    @Test
    fun `no share without the bills or with nothing available`() {
        assertEquals(0f, reservedShareOf(status(available = 1_000_000), dues = null))
        assertEquals(0f, reservedShareOf(status(available = 0), dues(250_000)))
        assertEquals(0f, reservedShareOf(status(available = -1), dues(250_000)))
    }

    @Test
    fun `blocks read the budget on the hero`() {
        assertEquals(loaded, budgetForBlocks(state(hero(november, loaded))))
    }

    @Test
    fun `blocks read no budget when the budget failed or there is no hero`() {
        assertNull(budgetForBlocks(state(hero(november, BudgetUi.Failed))))
        assertNull(budgetForBlocks(state(hero = null)))
    }
}
