package io.github.toanhp123.finote.ui.overview

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.recurring.model.DueBill
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.ui.common.component.textLayout
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.component.HERO_ITEM_TAG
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
    private val start =
        OverviewState(
            isLoading = false,
            month = november,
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
    ) = BudgetUi.Loaded(
        total = BudgetStatus(testBudget("t", november), spent, 0, 1_000_000, state, percent = (spent / 10_000).toInt()),
        attention = emptyList(),
    )

    // One plan per amount, each due once on the 20th.
    private fun dues(vararg amounts: Long) =
        MonthDues(
            november,
            amounts.mapIndexed { index, amount ->
                DueBill(testPlan(id = "p$index", amount = amount), listOf(LocalDate.of(2026, 11, 20)))
            },
        )

    private fun stateOf(
        budget: BudgetUi,
        netWorth: NetWorthCardUi = NetWorthCardUi.Hidden,
        dues: MonthDues? = dues(),
        report: MonthReport = report(november),
    ): OverviewState = start.copy(report = report, hero = HeroUi(november, report, budget, dues), netWorth = netWorth)

    private val noBudget = BudgetUi.Loaded(total = null, attention = emptyList())

    private fun canSpend() = context.getString(R.string.overview_can_spend_until, "tháng 11")

    private fun spentIn() = context.getString(R.string.overview_spent_in, "tháng 11")

    private fun perDay(amount: Long) =
        context.resources.getQuantityString(R.plurals.overview_per_day_days_left, DAYS_LEFT, DAYS_LEFT, money(amount))

    private fun billsLine(count: Int) = context.resources.getQuantityString(R.plurals.overview_dues, count, count)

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

    private fun assertShown(vararg texts: String) =
        texts.forEach { assertTrue(it, rule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty()) }

    private fun assertGone(vararg texts: String) = texts.forEach { rule.onAllNodesWithText(it).assertCountEquals(0) }

    private fun colorOf(text: String) =
        rule
            .textLayout(text, useUnmergedTree = true)
            .layoutInput.style.color

    // Without a total budget the card is shorter than the skeleton's sample; the blocks below must not jump.
    @Test
    fun `the hero height moves from the skeleton to a shorter card`() {
        val loaded = stateOf(noBudget)
        var state by mutableStateOf(loaded)
        rule.mainClock.autoAdvance = false
        rule.setContent { FinoteTheme { OverviewScreen(state = state, onIntent = {}) } }

        fun height() = rule.onNodeWithTag(HERO_ITEM_TAG).getUnclippedBoundsInRoot().run { bottom - top }

        fun settle() = rule.mainClock.advanceTimeBy(SETTLE_MILLIS)

        val card = height()
        // A retry after a report error keeps the last hero; it still loads as a skeleton.
        state = loaded.copy(isLoading = true, report = null)
        settle()
        val skeleton = height()
        assertTrue("skeleton $skeleton, card $card", skeleton > card)

        state = loaded
        repeat(4) { rule.mainClock.advanceTimeByFrame() }
        val moving = height()
        assertTrue("moving $moving, between $card and $skeleton", moving > card && moving < skeleton)

        settle()
        assertEquals(card, height())
    }

    @Test
    fun `budget in the current month says what is left, per day, and what is spent`() {
        show(stateOf(total(spent = 400_000)))

        assertShown(canSpend(), money(600_000), perDay(37_500), money(400_000), money(1_000_000))
        assertShown(text(R.string.budget_spent), text(R.string.overview_budget_month))
        assertGone(text(R.string.budget_word_over), text(R.string.overview_set_budget))
    }

    @Test
    fun `row 1, unread bills keep what is left, with no per day and no bills line`() {
        show(stateOf(total(spent = 400_000), dues = null))

        assertShown(text(R.string.budget_left_label), money(600_000))
        assertGone(canSpend(), perDay(37_500), billsLine(1))
    }

    @Test
    fun `row 3, over budget says over in the error color, with the minus amount and the bills`() {
        show(stateOf(total(spent = 1_200_000, state = BudgetState.OVER), dues = dues(300_000)))

        assertShown(text(R.string.overview_over), text(R.string.budget_word_over), money(-200_000), billsLine(1))
        assertGone(canSpend(), perDay(0))
        assertEquals(error, colorOf(text(R.string.budget_word_over)))
        assertEquals(error, colorOf(money(-200_000)))
    }

    @Test
    fun `row 4, bills that do not fit say heading over budget, with the minus amount`() {
        show(stateOf(total(spent = 900_000, state = BudgetState.WARNING), dues = dues(300_000)))

        assertShown(text(R.string.overview_bills_over), money(-200_000), billsLine(1))
        assertGone(canSpend())
        assertEquals(error, colorOf(money(-200_000)))
    }

    @Test
    fun `row 5, nothing left and no bill is the alert color`() {
        show(stateOf(total(spent = 1_000_000, state = BudgetState.OVER)))

        assertShown(canSpend(), money(0), text(R.string.budget_word_used_up))
        assertEquals(error, colorOf(money(0)))
        assertGone(perDay(0))
    }

    @Test
    fun `the mock figures`() {
        val status =
            BudgetStatus(
                testBudget("t", november, limit = 12_000_000),
                spent = 8_450_000,
                carry = 0,
                available = 12_000_000,
                state = BudgetState.NORMAL,
                percent = 70,
            )
        val budget = BudgetUi.Loaded(total = status, attention = emptyList())
        show(stateOf(budget, dues = dues(3_000_000, 260_000, 220_000)))

        assertShown("Còn tiêu được đến hết tháng 11", money(70_000), perDay(4_375), billsLine(3), money(3_480_000))
        assertEquals("Khoảng ${money(4_375)} mỗi ngày, còn 16 ngày", perDay(4_375))
    }

    @Test
    fun `the bills line is hidden with none and opens the sheet`() {
        val intents = mutableListOf<OverviewIntent>()
        var state by mutableStateOf(stateOf(total(spent = 400_000)))
        rule.setContent { FinoteTheme { OverviewScreen(state = state, onIntent = { intents += it }) } }
        assertGone(billsLine(0), billsLine(1))

        state = stateOf(total(spent = 400_000), dues = dues(100_000))
        rule.onNodeWithText(billsLine(1)).performClick()
        assertEquals(listOf<OverviewIntent>(OverviewIntent.DuesClicked), intents)
        assertGone(text(R.string.overview_dues_title))

        state = state.copy(isDuesOpen = true)
        assertShown(text(R.string.overview_dues_title))
    }

    @Test
    fun `the sheet's link asks for the recurring page`() {
        val intents = mutableListOf<OverviewIntent>()
        show(stateOf(total(spent = 400_000), dues = dues(100_000)).copy(isDuesOpen = true)) { intents += it }

        rule.onNodeWithText(text(R.string.overview_open_recurring)).performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.RecurringClicked), intents)
    }

    @Test
    fun `the amounts of all lines end at the same place`() {
        show(stateOf(total(spent = 400_000), dues = dues(100_000)))

        fun right(amount: Long) =
            rule
                .onNodeWithText(money(amount), useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
                .right.value

        assertEquals(right(400_000), right(100_000), 0.5f)
        assertEquals(right(400_000), right(1_000_000), 0.5f)
    }

    @Test
    fun `nothing available with a bill due draws, and says what is left`() {
        val status =
            BudgetStatus(
                testBudget("t", november, limit = 2_000_000, isRollover = true),
                spent = 0,
                carry = -2_000_000,
                available = 0,
                state = BudgetState.OVER,
                percent = null,
            )
        show(stateOf(BudgetUi.Loaded(total = status, attention = emptyList()), dues = dues(300_000)))

        assertShown(text(R.string.budget_left_label), money(0), billsLine(1), text(R.string.budget_word_used_up))
        assertGone(canSpend())
    }

    @Test
    fun `a rolling budget keeps its carry line`() {
        val status =
            BudgetStatus(
                testBudget("t", november, isRollover = true),
                spent = 400_000,
                carry = 200_000,
                available = 1_200_000,
                state = BudgetState.NORMAL,
                percent = 33,
            )
        show(stateOf(BudgetUi.Loaded(total = status, attention = emptyList())))

        val carried = formatMoney(200_000, MoneyKind.Income, context.resources.configuration.locales[0])
        assertShown(text(R.string.budget_carry), carried, money(1_200_000))
    }

    @Test
    fun `almost out keeps the warning color and still shows what is left`() {
        show(stateOf(total(spent = 850_000, state = BudgetState.WARNING)))

        assertShown(text(R.string.budget_word_near), money(150_000))
        assertEquals(warning, colorOf(text(R.string.budget_word_near)))
    }

    @Test
    fun `no transaction yet with a total budget is the budget hero at zero spent`() {
        val zero = report(november).copy(income = 0, expense = 0, net = 0)
        show(
            start.copy(
                hasTransactions = false,
                hero = HeroUi(november, zero, total(spent = 0), dues()),
            ),
        )

        assertShown(canSpend(), money(1_000_000), text(R.string.overview_empty))
    }

    @Test
    fun `no budget shows spent, the change, the bills and the action`() {
        val intents = mutableListOf<OverviewIntent>()
        val pace = Pace(percent = null, thisMonth = listOf(8_450_000), lastMonth = listOf(8_000_000))
        val state = stateOf(noBudget, dues = dues(100_000, 200_000), report = report(november).copy(pace = pace))
        show(state, onIntent = { intents += it })

        assertShown(spentIn(), money(8_450_000), billsLine(2), money(300_000))
        rule.onNodeWithContentDescription(context.getString(R.string.delta_up_cd, money(450_000))).assertIsDisplayed()
        rule.onNodeWithText(billsLine(2)).performClick()
        rule.onNodeWithText(text(R.string.overview_set_budget)).performClick()

        assertEquals(listOf(OverviewIntent.DuesClicked, OverviewIntent.SetBudgetClicked), intents)
    }

    @Test
    fun `a month refunded past its spending keeps the refund label`() {
        show(stateOf(noBudget, report = report(november).copy(expense = -120_000)))

        assertShown(text(R.string.overview_spent_refund), money(120_000))
        assertGone(spentIn())
    }

    @Test
    fun `no budget action when the budget could not be read`() {
        show(stateOf(BudgetUi.Failed))

        assertShown(spentIn())
        assertGone(text(R.string.overview_set_budget))
    }

    @Test
    fun `income and net are not on Overview`() {
        var state by mutableStateOf(stateOf(total(spent = 400_000)))
        rule.setContent { FinoteTheme { OverviewScreen(state = state, onIntent = {}) } }
        val gone = arrayOf(text(R.string.balance_income), text(R.string.balance_net), money(15_000_000))
        assertGone(*gone, money(6_550_000))

        state = stateOf(noBudget)
        assertShown(spentIn())
        assertGone(*gone, money(6_550_000))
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

private const val DAYS_LEFT = 16
private const val SETTLE_MILLIS = 2_000L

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
