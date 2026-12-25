package io.github.toanhp123.finote.ui.analysis.component

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.YearMonth

private val NOVEMBER = YearMonth.of(2026, 11)
private const val MILLION = 1_000_000L

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class CashFlowSummaryCardTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun report(
        income: Long = 10 * MILLION,
        expense: Long = 7_500_000,
        month: YearMonth = NOVEMBER,
        hasFutureRows: Boolean = false,
    ) = MonthReport(
        month = month,
        income = income,
        expense = expense,
        net = income - expense,
        buckets = emptyList(),
        merchants = emptyList(),
        expenseByCategory = emptyMap(),
        pace = Pace(percent = null, thisMonth = emptyList(), lastMonth = emptyList()),
        hasFutureRows = hasFutureRows,
        hasRows = true,
    )

    private var shown by mutableStateOf(report())

    private fun show(report: MonthReport) {
        shown = report
        rule.setContent { FinoteTheme { CashFlowSummaryCard(report = shown, currentMonth = NOVEMBER) } }
    }

    private fun text(id: Int) = context.getString(id)

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, context.resources.configuration.locales[0])

    private fun assertShown(vararg texts: String) =
        texts.forEach { assertTrue(it, rule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty()) }

    private fun assertGone(vararg texts: String) = texts.forEach { rule.onAllNodesWithText(it).assertCountEquals(0) }

    // The fixed words of both sentences under the net.
    private fun assertNoNote() {
        rule.onAllNodesWithText("Giữ lại", substring = true).assertCountEquals(0)
        rule.onAllNodesWithText("Chi nhiều hơn thu", substring = true).assertCountEquals(0)
    }

    @Test
    fun `the current month says so far, a past month and a month with future rows do not`() {
        show(report())
        assertShown(text(R.string.analysis_net_so_far), money(2_500_000))
        assertShown(text(R.string.balance_income), money(10 * MILLION))
        assertShown(text(R.string.overview_spent), money(7_500_000))
        assertGone(text(R.string.balance_net))

        listOf(report(month = NOVEMBER.minusMonths(1)), report(hasFutureRows = true)).forEach {
            shown = it
            rule.waitForIdle()
            assertShown(text(R.string.balance_net))
            assertGone(text(R.string.analysis_net_so_far))
        }
    }

    @Test
    fun `kept share, overspent and no line`() {
        show(report())
        assertShown(context.getString(R.string.analysis_kept, 25))

        shown = report(income = 5 * MILLION, expense = 6 * MILLION)
        rule.waitForIdle()
        assertShown(context.getString(R.string.analysis_overspent, money(MILLION)))

        shown = report(income = 0, expense = 0)
        rule.waitForIdle()
        assertNoNote()
    }

    @Test
    fun `net keeps its minus sign`() {
        show(report(income = 5 * MILLION, expense = 6 * MILLION))

        rule.onNodeWithText(money(-MILLION)).assertExists()
    }

    @Test
    fun `refunds above spending read in their own words`() {
        show(report(expense = -300_000))

        assertShown(text(R.string.overview_spent_refund), money(300_000))
        assertGone(text(R.string.overview_spent))
        assertNoNote()
    }
}
