package io.github.toanhp123.finote.ui.overview.component

import android.content.Context
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.format.formatMonthYear
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth

private val VIEWED = YearMonth.of(2026, 11)
private const val MILLION = 1_000_000L

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class TrendBlockTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val locale = context.resources.configuration.locales[0]
    private val selected = mutableListOf<YearMonth>()
    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    // June to November: spending passes income in June, September and October.
    private val trend =
        listOf(
            column(6, income = 9 * MILLION, expense = 10_200_000),
            column(7, income = 10 * MILLION, expense = 8 * MILLION),
            column(8, income = 10 * MILLION, expense = 9 * MILLION),
            column(9, income = 10 * MILLION, expense = 12 * MILLION),
            column(10, income = 9 * MILLION, expense = 10_200_000),
            column(11, income = 12 * MILLION, expense = 5 * MILLION),
        )

    private fun column(
        month: Int,
        income: Long,
        expense: Long,
        hasRows: Boolean = true,
    ) = TrendColumn(YearMonth.of(2026, month), income, expense, hasRows)

    private fun show(
        trend: List<TrendColumn> = this.trend,
        selectedMonth: YearMonth? = null,
    ) = rule.setContent {
        FinoteTheme {
            TrendBlock(
                trend = trend,
                viewedMonth = VIEWED,
                selectedMonth = selectedMonth,
                onSelect = { selected += it },
            )
        }
    }

    private fun text(id: Int) = context.getString(id)

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, locale)

    private fun monthYear(month: Int) = formatMonthYear(YearMonth.of(2026, month), locale)

    private fun reading(column: TrendColumn) =
        context.getString(
            R.string.overview_trend_reading,
            formatMonthYear(column.month, locale),
            money(column.net),
            money(column.income),
            money(column.expense),
        )

    @Test
    fun `fewer than two months with rows hide the block`() {
        show(listOf(column(9, 0, 0, hasRows = false), column(10, 0, 0, hasRows = false), column(11, MILLION, 0)))

        rule.onAllNodesWithText(text(R.string.overview_trend_title)).assertCountEquals(0)
    }

    @Test
    fun `no column hides the block`() {
        show(emptyList())

        rule.onAllNodesWithText(text(R.string.overview_trend_title)).assertCountEquals(0)
    }

    @Test
    fun `the sentence counts the months that spent more than they earned`() {
        show()

        rule.onNodeWithText("3 trong 6 tháng chi nhiều hơn thu").assertIsDisplayed()
    }

    @Test
    fun `no such month says so, and a net of zero is not one`() {
        show(listOf(column(10, 5 * MILLION, 5 * MILLION), column(11, 5 * MILLION, MILLION)))

        rule.onNodeWithText(text(R.string.overview_trend_none)).assertIsDisplayed()
    }

    @Test
    fun `the reading line starts on the viewed month`() {
        show()

        rule.onNodeWithText(reading(trend.last())).assertIsDisplayed()
    }

    @Test
    fun `the reading line follows the selected column`() {
        show(selectedMonth = YearMonth.of(2026, 10))

        rule.onNodeWithText(reading(trend[4])).assertIsDisplayed()
        rule.onAllNodesWithText(reading(trend.last())).assertCountEquals(0)
    }

    @Test
    fun `a selected month outside the trend falls back to the viewed month`() {
        show(selectedMonth = YearMonth.of(2025, 1))

        rule.onNodeWithText(reading(trend.last())).assertIsDisplayed()
    }

    @Test
    fun `a tap on a column selects its month`() {
        show()

        val july = context.getString(R.string.overview_trend_column_cd, monthYear(7), money(2 * MILLION))
        rule.onNode(hasContentDescription(july)).performClick()

        assertEquals(listOf(YearMonth.of(2026, 7)), selected)
    }

    @Test
    fun `a column reads its month and net, a negative net by its absolute value`() {
        show()

        val up = context.getString(R.string.overview_trend_column_cd, monthYear(7), money(2 * MILLION))
        val down = context.getString(R.string.overview_trend_column_negative_cd, monthYear(10), money(1_200_000))
        rule.onNode(hasContentDescription(up)).assertIsDisplayed()
        rule.onNode(hasContentDescription(down)).assertIsDisplayed()
    }

    @Test
    fun `columns are buttons and the shown one is selected`() {
        show(selectedMonth = YearMonth.of(2026, 10))

        rule.onAllNodes(button).assertCountEquals(trend.size)
        val october = context.getString(R.string.overview_trend_column_negative_cd, monthYear(10), money(1_200_000))
        val november = context.getString(R.string.overview_trend_column_cd, monthYear(11), money(7 * MILLION))
        rule.onNode(hasContentDescription(october)).assertIsSelected()
        rule.onNode(hasContentDescription(november)).assertIsNotSelected()
    }

    @Test
    fun `the chart draws no amount`() {
        show()

        val inChart = hasAnyAncestor(hasContentDescription(text(R.string.overview_trend_chart_cd)))
        rule.onAllNodes(inChart and hasText("₫", substring = true)).assertCountEquals(0)
    }
}
