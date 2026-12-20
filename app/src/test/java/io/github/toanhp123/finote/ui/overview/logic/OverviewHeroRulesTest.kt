package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.ui.overview.BudgetUi
import io.github.toanhp123.finote.ui.overview.HeroUi
import io.github.toanhp123.finote.ui.overview.OverviewState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class OverviewHeroRulesTest {
    private val november = YearMonth.of(2026, 11)
    private val october = november.minusMonths(1)
    private val loaded = BudgetUi.Loaded(total = null, attention = emptyList())

    private fun state(
        month: YearMonth,
        hero: HeroUi?,
    ) = OverviewState(month = month, currentMonth = november, today = LocalDate.of(2026, 11, 15), hero = hero)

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
    )

    @Test
    fun `hero is stale only when its month is not the month on screen`() {
        assertFalse(isHeroStale(state(november, hero = null)))
        assertFalse(isHeroStale(state(november, hero(november, loaded))))
        assertTrue(isHeroStale(state(october, hero(november, loaded))))
    }

    @Test
    fun `blocks read the budget of the month on screen`() {
        assertEquals(loaded, budgetForBlocks(state(november, hero(november, loaded))))
    }

    @Test
    fun `blocks read no budget while the hero is stale`() {
        assertNull(budgetForBlocks(state(october, hero(november, loaded))))
    }

    @Test
    fun `blocks read no budget when the budget failed or there is no hero`() {
        assertNull(budgetForBlocks(state(november, hero(november, BudgetUi.Failed))))
        assertNull(budgetForBlocks(state(november, hero = null)))
    }
}
