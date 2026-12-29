package io.github.toanhp123.finote.ui.overview.component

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
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.attentionCategory
import io.github.toanhp123.finote.ui.overview.attentionQuestion
import io.github.toanhp123.finote.ui.overview.attentionStatus
import io.github.toanhp123.finote.ui.overview.logic.attentionRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class AttentionBlockTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val names = listOf("Alpha", "Bravo", "Charlie", "Delta")
    private val categories = names.mapIndexed { i, name -> attentionCategory("c$i", name) }.associateBy { it.id }
    private val clicked = mutableListOf<String>()
    private val uncategorizedClicks = mutableListOf<ReportFilter>()
    private var captureClicks = 0
    private var recurringClicks = 0
    private var amount = ""

    private fun statuses(count: Int): List<BudgetStatus> = List(count) { attentionStatus("c$it") }

    private fun show(
        attention: List<BudgetStatus> = emptyList(),
        uncategorizedCount: Int = 0,
        incomeCount: Int = 0,
        isCaptureOff: Boolean = false,
        questions: List<PeriodItem> = emptyList(),
    ) = rule.setContent {
        FinoteTheme {
            amount = moneyString(220_000, MoneyKind.Expense)
            AttentionBlock(
                rows = attentionRows(isCaptureOff, questions, attention, uncategorizedCount, incomeCount, categories),
                onCategoryClick = { clicked += it },
                onUncategorizedClick = { uncategorizedClicks += it },
                onCaptureClick = { captureClicks++ },
                onRecurringClick = { recurringClicks++ },
            )
        }
    }

    private fun uncategorized(count: Int) =
        context.resources.getQuantityString(R.plurals.overview_uncategorized, count, count)

    @Test
    fun `shows at most 4 rows`() {
        show(statuses(4), uncategorizedCount = 5)

        names.take(3).forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.onAllNodesWithText(names[3]).assertCountEquals(0)
        rule.onNodeWithText(uncategorized(5)).assertIsDisplayed()
    }

    @Test
    fun `the capture row says what is lost and opens setup`() {
        show(isCaptureOff = true)

        rule.onNodeWithText(text(R.string.overview_capture_off_hint)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.overview_capture_off)).performClick()

        assertEquals(1, captureClicks)
    }

    @Test
    fun `one question shows its name, amount and days late`() {
        show(questions = listOf(attentionQuestion(daysLate = 3)))

        rule.onNodeWithText(late(3), useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText(amount, useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Internet").performClick()

        assertEquals(1, recurringClicks)
    }

    @Test
    fun `a question due today says so`() {
        show(questions = listOf(attentionQuestion(daysLate = 0)))

        rule.onNodeWithText(text(R.string.recurring_due_today), useUnmergedTree = true).assertIsDisplayed()
        rule.onAllNodesWithText(late(0)).assertCountEquals(0)
    }

    @Test
    fun `several questions show their count and no names`() {
        show(questions = listOf(attentionQuestion("Internet"), attentionQuestion("Music")))

        rule.onAllNodesWithText("Internet").assertCountEquals(0)
        rule.onNodeWithText(context.resources.getQuantityString(R.plurals.overview_questions, 2, 2)).performClick()

        assertEquals(1, recurringClicks)
    }

    @Test
    fun `categories come before the uncategorized row`() {
        show(statuses(2), uncategorizedCount = 5)

        val last = rule.onNodeWithText(names[1]).getUnclippedBoundsInRoot()
        val row = rule.onNodeWithText(uncategorized(5)).getUnclippedBoundsInRoot()
        assertTrue("the uncategorized row is under the categories", row.top >= last.bottom)
    }

    @Test
    fun `uncategorized alone shows its row with the count`() {
        show(emptyList(), uncategorizedCount = 7)

        rule.onNodeWithText(text(R.string.overview_attention)).assertIsDisplayed()
        rule.onNodeWithText(uncategorized(7)).assertIsDisplayed()
    }

    @Test
    fun `the header has no action`() {
        show(statuses(1))

        rule.onAllNodesWithText(text(R.string.tab_budget)).assertCountEquals(0)
    }

    @Test
    fun `a category row opens its category`() {
        show(statuses(2))

        rule.onNodeWithText(names[1]).performClick()

        assertEquals(listOf("c1"), clicked)
    }

    @Test
    fun `each uncategorized row opens its own list`() {
        show(statuses(1), uncategorizedCount = 2, incomeCount = 3)

        rule.onNodeWithText(uncategorized(2)).performClick()
        rule
            .onNodeWithText(context.resources.getQuantityString(R.plurals.overview_uncategorized_income, 3, 3))
            .performClick()

        assertEquals(listOf(ReportFilter.Uncategorized, ReportFilter.UncategorizedIncome), uncategorizedClicks)
        assertTrue(clicked.isEmpty())
    }

    @Test
    fun `hidden when empty, header included`() {
        show(emptyList(), uncategorizedCount = 0)

        rule.onAllNodesWithText(text(R.string.overview_attention)).assertCountEquals(0)
    }

    @Test
    fun `a budget whose category is unknown draws no row`() {
        show(listOf(attentionStatus("gone")))

        rule.onAllNodesWithText(text(R.string.overview_attention)).assertCountEquals(0)
    }

    private fun late(days: Int) = context.resources.getQuantityString(R.plurals.recurring_days_late, days, days)

    private fun text(id: Int) = context.getString(id)
}
