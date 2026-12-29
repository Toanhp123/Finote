package io.github.toanhp123.finote.ui.common.component.finance

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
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
import io.github.toanhp123.finote.domain.report.model.MonthAmount
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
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
private val EARLIER = YearMonth.of(2026, 10)
private const val BLOCK = "block"
private const val TITLE = "Title"
private const val MINUS = "\u2212"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class MonthAmountBlockTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val locale = context.resources.configuration.locales[0]

    private var months by mutableStateOf<List<MonthAmount>?>(months(400_000, 600_000))
    private var viewed by mutableStateOf(VIEWED)
    private var picked by mutableStateOf<YearMonth?>(null)
    private var isIncome by mutableStateOf(false)

    private fun months(
        earlier: Long,
        current: Long,
    ) = listOf(MonthAmount(EARLIER, earlier, hasRows = true), MonthAmount(VIEWED, current, hasRows = true))

    private fun show(isHidden: Boolean = false) =
        rule.setContent {
            FinoteTheme {
                CompositionLocalProvider(LocalAmountsHidden provides isHidden) {
                    MonthAmountBlock(
                        title = TITLE,
                        chartDescription = "Chart",
                        months = months,
                        viewedMonth = viewed,
                        selectedMonth = picked,
                        isIncome = isIncome,
                        onSelect = { picked = it },
                        modifier = Modifier.testTag(BLOCK),
                    )
                }
            }
        }

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, locale)

    // The reading line and a column's description are the same sentence.
    private fun line(
        month: YearMonth,
        figure: String,
    ) = context.getString(R.string.months_reading, formatMonthYear(month, locale), figure)

    private fun average(figure: String) = context.getString(R.string.months_average, figure)

    @Test
    fun `the reading follows the picked month and falls back to the viewed one`() {
        show()
        val current = line(VIEWED, MINUS + money(600_000))
        val earlier = line(EARLIER, MINUS + money(400_000))

        rule.onNodeWithText(current).assertIsDisplayed()

        rule.onNodeWithContentDescription(earlier).performClick()
        assertEquals(EARLIER, picked)
        rule.onNodeWithText(earlier).assertIsDisplayed()
        rule.onAllNodesWithText(current).assertCountEquals(0)

        picked = YearMonth.of(2025, 1)
        rule.onNodeWithText(current).assertIsDisplayed()
    }

    @Test
    fun `spending reads with a minus, a net refund and income with a plus`() {
        show()

        rule.onNodeWithText(average(MINUS + money(400_000))).assertIsDisplayed()
        rule.onNodeWithText(line(VIEWED, MINUS + money(600_000))).assertIsDisplayed()
        rule.onNodeWithContentDescription(line(VIEWED, MINUS + money(600_000))).assertIsDisplayed()

        months = months(-20_000, -50_000)
        rule.onNodeWithText(average("+" + money(20_000))).assertIsDisplayed()
        rule.onNodeWithText(line(VIEWED, "+" + money(50_000))).assertIsDisplayed()
        rule.onNodeWithContentDescription(line(VIEWED, "+" + money(50_000))).assertIsDisplayed()

        months = months(400_000, 600_000)
        isIncome = true
        rule.onNodeWithText(average("+" + money(400_000))).assertIsDisplayed()
        rule.onNodeWithText(line(VIEWED, "+" + money(600_000))).assertIsDisplayed()
        rule.onNodeWithContentDescription(line(VIEWED, "+" + money(600_000))).assertIsDisplayed()

        months = months(400_000, 0)
        rule.onNodeWithText(line(VIEWED, money(0))).assertIsDisplayed()
    }

    @Test
    fun `no average line without an earlier month`() {
        viewed = EARLIER
        show()

        rule.onNodeWithText(TITLE).assertIsDisplayed()
        rule.onAllNodesWithText(average(""), substring = true).assertCountEquals(0)
    }

    @Test
    fun `a null answer holds the place of the block`() {
        val loaded = months
        months = null
        show()
        rule.onNodeWithText(TITLE).assertIsDisplayed()
        val placeholder = height()

        months = loaded

        assertEquals(height(), placeholder, ROUNDING_PX)
    }

    @Test
    fun `hidden amounts show no digit and are spoken as hidden`() {
        show(isHidden = true)
        val hidden = context.getString(R.string.amount_hidden_cd)

        rule.onNodeWithText(average(hidden)).assertIsDisplayed()
        rule.onNodeWithText(line(VIEWED, hidden)).assertIsDisplayed()
        rule.onNodeWithContentDescription(line(VIEWED, hidden)).assertIsDisplayed()
        listOf("400", "600", "₫").forEach { part ->
            val showsIt = hasText(part, substring = true) or hasContentDescription(part, substring = true)
            rule.onAllNodes(showsIt, useUnmergedTree = true).assertCountEquals(0)
        }
    }

    private fun height(): Float =
        rule
            .onNodeWithTag(BLOCK)
            .fetchSemanticsNode()
            .boundsInRoot
            .height

    private companion object {
        // Text and a skeleton of the same line height may round apart by a pixel.
        const val ROUNDING_PX = 2f
    }
}
