package io.github.toanhp123.finote.ui.overview

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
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
class OverviewAttentionScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val november = YearMonth.of(2026, 11)
    private val categories = listOf(attentionCategory("c1", "Alpha"), attentionCategory("c2", "Bravo"))
    private val start =
        OverviewState(
            isLoading = false,
            month = november,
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

    private fun stateOf(
        budget: BudgetUi,
        uncategorizedCount: Int = 4,
    ): OverviewState {
        val shown = report(november, uncategorizedCount)
        return start.copy(report = shown, hero = HeroUi(november, shown, budget, dues = null))
    }

    private var openSetupCount = 0

    private fun show(
        state: OverviewState,
        isListenerOff: Boolean = false,
    ) = rule.setContent {
        FinoteTheme {
            OverviewScreen(
                state = state,
                onIntent = { intents += it },
                isListenerOff = isListenerOff,
                onOpenSetup = { openSetupCount++ },
            )
        }
    }

    private val bankAccounts = listOf(testAccount().copy(bankPackageName = "com.example.bank"))
    private val question = attentionQuestion()

    // No transaction ever: the hero at zero and the empty text.
    private val empty: OverviewState
        get() = stateOf(attentionOf(november)).copy(hasTransactions = false)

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
    fun `the capture row opens setup`() {
        show(stateOf(BudgetUi.Failed).copy(accounts = bankAccounts), isListenerOff = true)

        rule.onNodeWithText(text(R.string.overview_capture_off)).performClick()

        assertEquals(1, openSetupCount)
        assertTrue(intents.isEmpty())
    }

    @Test
    fun `no capture row for a cash-only user`() {
        show(stateOf(BudgetUi.Failed).copy(accounts = listOf(testAccount())), isListenerOff = true)

        rule.onAllNodesWithText(text(R.string.overview_capture_off)).assertCountEquals(0)
    }

    @Test
    fun `a question row sends RecurringClicked`() {
        show(stateOf(BudgetUi.Failed).copy(questions = listOf(question)))

        rule.onNodeWithText("Internet").performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.RecurringClicked), intents)
    }

    @Test
    fun `a late bill shows in the empty state, above the empty text`() {
        show(empty.copy(questions = listOf(question), accounts = bankAccounts), isListenerOff = true)

        val bill = rule.onNodeWithText("Internet").assertIsDisplayed().getUnclippedBoundsInRoot()
        val emptyText = rule.onNodeWithText(text(R.string.overview_empty)).getUnclippedBoundsInRoot()
        assertTrue("the bill is above the empty text", bill.bottom <= emptyText.top)
        // The empty state has its own button for capture, and nothing else to flag.
        rule.onAllNodesWithText(text(R.string.overview_capture_off)).assertCountEquals(0)
        rule.onAllNodesWithText("Alpha").assertCountEquals(0)
        rule.onAllNodesWithText(uncategorized(4)).assertCountEquals(0)
    }

    @Test
    fun `no row in the empty state before the hero is there`() {
        show(empty.copy(hero = null, questions = listOf(question)))

        rule.onAllNodesWithText(text(R.string.overview_attention)).assertCountEquals(0)
    }

    @Test
    fun `a failed budget still shows the uncategorized row`() {
        show(stateOf(BudgetUi.Failed))

        rule.onAllNodesWithText("Alpha").assertCountEquals(0)
        rule.onNodeWithText(uncategorized(4)).assertIsDisplayed()
    }

    // The budget has not answered: the block waits for it, so no row moves when the budget rows arrive.
    @Test
    fun `no uncategorized row before the hero is there`() {
        val report = report(november, uncategorizedCount = 4)

        show(start.copy(report = report, questions = listOf(question), accounts = bankAccounts), isListenerOff = true)

        rule.onAllNodesWithText(text(R.string.overview_attention)).assertCountEquals(0)
        rule.onAllNodesWithText(uncategorized(4)).assertCountEquals(0)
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
