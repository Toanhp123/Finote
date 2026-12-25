package io.github.toanhp123.finote.ui.overview

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.ui.common.component.textLayout
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
class OverviewHeroScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val november = YearMonth.of(2026, 11)
    private val october = november.minusMonths(1)
    private val start =
        OverviewState(
            isLoading = false,
            month = november,
            currentMonth = november,
            today = LocalDate.of(2026, 11, 15),
            hasTransactions = true,
            netWorth = NetWorthCardUi.Hidden,
        )
    private var error = Color.Unspecified
    private var warning = Color.Unspecified

    // 1.000.000 available; spent and state vary. Left over the 16 days from the 15th to the 30th, today included.
    private fun total(
        spent: Long,
        state: BudgetState = BudgetState.NORMAL,
        month: YearMonth = november,
    ) = BudgetUi.Loaded(
        total = BudgetStatus(testBudget("t", month), spent, 0, 1_000_000, state, percent = (spent / 10_000).toInt()),
        attention = emptyList(),
    )

    private fun stateOf(
        budget: BudgetUi,
        viewed: YearMonth = november,
        netWorth: NetWorthCardUi = NetWorthCardUi.Hidden,
    ): OverviewState {
        val report = report(viewed)
        return start.copy(month = viewed, report = report, hero = HeroUi(viewed, report, budget), netWorth = netWorth)
    }

    private fun show(
        state: OverviewState,
        onIntent: (OverviewIntent) -> Unit = {},
    ) = rule.setContent {
        FinoteTheme {
            error = FinoteTheme.scheme.error
            warning = FinoteTheme.colors.warning.color
            OverviewScreen(state = state, onIntent = onIntent)
        }
    }

    private fun text(id: Int) = context.getString(id)

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, context.resources.configuration.locales[0])

    private fun perDayLine(amount: Long) = context.getString(R.string.budget_per_day_line, money(amount))

    private fun assertShown(vararg texts: String) =
        texts.forEach { assertTrue(it, rule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty()) }

    private fun assertGone(vararg texts: String) = texts.forEach { rule.onAllNodesWithText(it).assertCountEquals(0) }

    private fun colorOf(text: String) =
        rule
            .textLayout(text, useUnmergedTree = true)
            .layoutInput.style.color

    @Test
    fun `budget in the current month says what is left, per day, and what is spent`() {
        show(stateOf(total(spent = 400_000)))

        assertShown(text(R.string.overview_can_spend), money(600_000), perDayLine(37_500))
        assertShown("${text(R.string.budget_spent)} ${money(400_000)} / ${money(1_000_000)}")
        assertGone(text(R.string.budget_word_over), text(R.string.overview_set_budget))
    }

    @Test
    fun `over budget says over in the error color, with the minus amount`() {
        show(stateOf(total(spent = 1_200_000, state = BudgetState.OVER)))

        assertShown(text(R.string.budget_left_label), text(R.string.budget_word_over), money(-200_000))
        assertGone(text(R.string.overview_can_spend))
        assertEquals(error, colorOf(text(R.string.budget_word_over)))
        assertEquals(error, colorOf(money(-200_000)))
    }

    @Test
    fun `almost out keeps the warning color and still shows what is left`() {
        show(stateOf(total(spent = 850_000, state = BudgetState.WARNING)))

        assertShown(text(R.string.budget_word_near), money(150_000))
        assertEquals(warning, colorOf(text(R.string.budget_word_near)))
    }

    @Test
    fun `a past month says remaining, with no per-day line`() {
        show(stateOf(total(spent = 400_000, month = october), viewed = october))

        assertShown(text(R.string.budget_left_label), money(600_000))
        assertGone(text(R.string.overview_can_spend), perDayLine(37_500), text(R.string.overview_set_budget))
    }

    @Test
    fun `no transaction yet with a total budget is the budget hero at zero spent`() {
        val zero = report(november).copy(income = 0, expense = 0, net = 0)
        show(
            start.copy(
                hasTransactions = false,
                hero = HeroUi(november, zero, total(spent = 0)),
            ),
        )

        assertShown(text(R.string.overview_can_spend), money(0), text(R.string.overview_empty))
    }

    @Test
    fun `no total budget says spent and offers to set one`() {
        val intents = mutableListOf<OverviewIntent>()
        show(stateOf(BudgetUi.Loaded(total = null, attention = emptyList())), onIntent = { intents += it })

        assertShown(text(R.string.overview_spent), money(8_450_000))
        rule.onNodeWithText(text(R.string.overview_set_budget)).performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.SetBudgetClicked), intents)
    }

    @Test
    fun `no budget action in a past month`() {
        show(stateOf(BudgetUi.Loaded(total = null, attention = emptyList()), viewed = october))

        assertShown(text(R.string.overview_spent))
        assertGone(text(R.string.overview_set_budget))
    }

    @Test
    fun `no budget action when the budget could not be read`() {
        show(stateOf(BudgetUi.Failed))

        assertShown(text(R.string.overview_spent))
        assertGone(text(R.string.overview_set_budget))
    }

    @Test
    fun `net worth footer says today, with a chip for the change and a sparkline`() {
        val netWorth = NetWorthCardUi.Shown(total = 5_000_000, change = 100_000, points = listOf(4_000_000, 5_000_000))
        show(stateOf(BudgetUi.Failed, netWorth = netWorth))

        rule.onNode(hasClickAction() and hasText(text(R.string.overview_net_worth_today))).assertIsDisplayed()
        rule.onNodeWithContentDescription(context.getString(R.string.delta_up_cd, money(100_000))).assertIsDisplayed()
        rule.onNodeWithContentDescription(text(R.string.overview_net_worth_trend_cd)).assertIsDisplayed()
    }

    // A total of billions and a chip of millions fill the second line: the sparkline stays on the first, never a third.
    @Test
    fun `a large net worth keeps the footer on two lines at 360dp`() {
        val netWorth =
            NetWorthCardUi.Shown(2_450_000_000, 12_500_000, listOf(2_000_000_000, 2_100_000_000, 2_450_000_000))
        show(stateOf(BudgetUi.Failed, netWorth = netWorth))

        fun boundsOf(node: SemanticsNodeInteraction) = node.getUnclippedBoundsInRoot()
        val title = boundsOf(rule.onNodeWithText(text(R.string.overview_net_worth_today), useUnmergedTree = true))
        val total = boundsOf(rule.onNodeWithText(money(2_450_000_000), useUnmergedTree = true))
        val chip =
            boundsOf(
                rule.onNodeWithContentDescription(
                    context.getString(R.string.delta_up_cd, money(12_500_000)),
                    useUnmergedTree = true,
                ),
            )
        val sparkline =
            boundsOf(
                rule.onNodeWithContentDescription(text(R.string.overview_net_worth_trend_cd), useUnmergedTree = true),
            )

        assertTrue("the sparkline shares the title line", sparkline.top < title.bottom && sparkline.bottom > title.top)
        assertTrue("the chip shares the total line", chip.top < total.bottom && chip.bottom > total.top)
        assertTrue("the total is under the title line", total.top >= title.bottom)
    }

    @Test
    fun `net worth footer has no chip without a change and no sparkline with one point`() {
        val netWorth = NetWorthCardUi.Shown(total = 5_000_000, change = null, points = listOf(5_000_000))
        show(stateOf(BudgetUi.Failed, netWorth = netWorth))

        rule.onNode(hasClickAction() and hasText(text(R.string.overview_net_worth_today))).assertIsDisplayed()
        rule
            .onNodeWithContentDescription(context.getString(R.string.delta_up_cd, ""), substring = true)
            .assertDoesNotExist()
        rule.onNodeWithContentDescription(text(R.string.overview_net_worth_trend_cd)).assertDoesNotExist()
    }
}

private fun report(month: YearMonth) =
    MonthReport(
        month = month,
        income = 15_000_000,
        expense = 8_450_000,
        net = 6_550_000,
        buckets = emptyList(),
        merchants = emptyList(),
        expenseByCategory = emptyMap(),
        pace = Pace(percent = null, thisMonth = emptyList(), lastMonth = emptyList()),
        hasFutureRows = false,
    )
