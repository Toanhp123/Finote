package io.github.toanhp123.finote.ui.overview

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class OverviewAttentionScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val november = YearMonth.of(2026, 11)
    private val october = november.minusMonths(1)
    private val categories = listOf(attentionCategory("c1", "Alpha"), attentionCategory("c2", "Bravo"))
    private val start =
        OverviewState(
            isLoading = false,
            month = november,
            currentMonth = november,
            today = LocalDate.of(2026, 11, 15),
            hasTransactions = true,
            netWorth = NetWorthCardUi.Hidden,
            categoriesById = categories.associateBy { it.id },
        )
    private val intents = mutableListOf<OverviewIntent>()

    private fun report(
        month: YearMonth,
        uncategorizedCount: Int,
    ) = MonthReport(
        month = month,
        income = 0,
        expense = 1_000_000,
        net = -1_000_000,
        buckets = emptyList(),
        merchants = emptyList(),
        expenseByCategory = emptyMap(),
        pace = Pace(percent = null, thisMonth = emptyList(), lastMonth = emptyList()),
        hasFutureRows = false,
        uncategorizedCount = uncategorizedCount,
    )

    private fun attentionOf(month: YearMonth) =
        BudgetUi.Loaded(
            total = null,
            attention = listOf(attentionStatus("c1", month), attentionStatus("c2", month, BudgetState.OVER, 1_200_000)),
        )

    // The hero belongs to [heroMonth]; the report and the screen to [viewed].
    private fun stateOf(
        budget: BudgetUi,
        uncategorizedCount: Int = 4,
        viewed: YearMonth = november,
        heroMonth: YearMonth = viewed,
    ): OverviewState {
        val shown = report(viewed, uncategorizedCount)
        return start.copy(
            month = viewed,
            report = shown,
            hero = HeroUi(heroMonth, report(heroMonth, uncategorizedCount), budget),
        )
    }

    private fun show(state: OverviewState) =
        rule.setContent { FinoteTheme { OverviewScreen(state = state, onIntent = { intents += it }) } }

    private fun text(id: Int) = context.getString(id)

    private fun uncategorized(count: Int) =
        context.resources.getQuantityString(R.plurals.overview_uncategorized, count, count)

    @Test
    fun `the block shows the budgets that need attention and the uncategorized count`() {
        show(stateOf(attentionOf(november)))

        rule.onNodeWithText(text(R.string.overview_attention)).assertIsDisplayed()
        rule.onNodeWithText("Alpha").assertIsDisplayed()
        rule.onNodeWithText("Bravo").assertIsDisplayed()
        rule.onNodeWithText(uncategorized(4)).assertIsDisplayed()
    }

    @Test
    fun `a category row sends BucketClicked with its category`() {
        show(stateOf(attentionOf(november)))

        rule.onNodeWithText("Bravo").performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.BucketClicked(ReportFilter.ByCategory("c2"))), intents)
    }

    @Test
    fun `the uncategorized row sends BucketClicked for uncategorized`() {
        show(stateOf(attentionOf(november)))

        rule.onNodeWithText(uncategorized(4)).performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.BucketClicked(ReportFilter.Uncategorized)), intents)
    }

    @Test
    fun `the header action sends BudgetLinkClicked`() {
        show(stateOf(attentionOf(november)))

        rule.onNodeWithText(text(R.string.tab_budget)).performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.BudgetLinkClicked), intents)
    }

    @Test
    fun `no rows while the hero is stale`() {
        // The report of October is in; the hero, and so the budget, is still November's.
        show(stateOf(attentionOf(november), viewed = october, heroMonth = november))

        rule.onAllNodesWithText(text(R.string.overview_attention)).assertCountEquals(0)
        rule.onAllNodesWithText("Alpha").assertCountEquals(0)
        rule.onAllNodesWithText(uncategorized(4)).assertCountEquals(0)
    }

    @Test
    fun `a failed budget still shows the uncategorized row`() {
        show(stateOf(BudgetUi.Failed))

        rule.onAllNodesWithText("Alpha").assertCountEquals(0)
        rule.onNodeWithText(uncategorized(4)).assertIsDisplayed()
    }

    @Test
    fun `nothing to flag hides the block`() {
        show(stateOf(BudgetUi.Loaded(total = null, attention = emptyList()), uncategorizedCount = 0))

        rule.onAllNodesWithText(text(R.string.overview_attention)).assertCountEquals(0)
    }

    @Test
    fun `the block shows without a total budget and with one`() {
        val total = attentionStatus("c1").copy(budget = attentionStatus("t").budget.copy(categoryId = null))

        show(stateOf(attentionOf(november).copy(total = total)))

        rule.onNodeWithText(text(R.string.overview_attention)).assertIsDisplayed()
    }
}
