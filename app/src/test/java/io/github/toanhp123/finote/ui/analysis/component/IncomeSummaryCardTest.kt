package io.github.toanhp123.finote.ui.analysis.component

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.IncomeReport
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth

private const val MILLION = 1_000_000L

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class IncomeSummaryCardTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var shown by mutableStateOf(report(income = 12 * MILLION, lastMonth = 10 * MILLION))
    private lateinit var view: View
    private var good = 0
    private var bad = 0

    private fun report(
        income: Long,
        lastMonth: Long,
    ) = MonthReport(
        month = YearMonth.of(2026, 11),
        income = income,
        expense = 0,
        net = income,
        buckets = emptyList(),
        merchants = emptyList(),
        expenseByCategory = emptyMap(),
        pace = Pace(percent = null, thisMonth = emptyList(), lastMonth = emptyList()),
        hasFutureRows = false,
        incomeReport = IncomeReport(lastMonth = lastMonth),
    )

    private fun show() =
        rule.setContent {
            view = LocalView.current
            FinoteTheme {
                good =
                    FinoteTheme.colors.income.container
                        .toArgb()
                bad =
                    FinoteTheme.colors.expense.container
                        .toArgb()
                IncomeSummaryCard(shown)
            }
        }

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, context.resources.configuration.locales[0])

    private fun chips(id: Int) =
        rule.onAllNodes(hasContentDescription(context.getString(id, "").trim(), substring = true))

    // captureToImage returns a flat placeholder under Robolectric, so draw the compose view into a bitmap.
    private fun chipColors(id: Int): Set<Int> {
        rule.waitForIdle()
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val bounds =
            rule
                .onNode(hasContentDescription(context.getString(id, "").trim(), substring = true))
                .fetchSemanticsNode()
                .boundsInRoot
        val y = bounds.center.y.toInt()
        return (bounds.left.toInt() until bounds.right.toInt()).map { bitmap.getPixel(it, y) }.toSet()
    }

    @Test
    fun `a rise is good and a fall is bad`() {
        show()

        rule.onNodeWithText(context.getString(R.string.analysis_received)).assertIsDisplayed()
        rule.onNodeWithText(money(12 * MILLION)).assertIsDisplayed()
        val rise = chipColors(R.string.delta_up_cd)
        assertTrue(good in rise)
        assertFalse(bad in rise)

        shown = report(income = 8 * MILLION, lastMonth = 10 * MILLION)

        val fall = chipColors(R.string.delta_down_cd)
        assertTrue(bad in fall)
        assertFalse(good in fall)
    }

    @Test
    fun `future rows trade the chip for a note`() {
        show()
        val note = context.getString(R.string.analysis_income_future_note)
        rule.onAllNodesWithText(note).assertCountEquals(0)

        shown = shown.copy(hasFutureRows = true)

        rule.onNodeWithText(note).assertIsDisplayed()
        chips(R.string.delta_up_cd).assertCountEquals(0)
    }

    @Test
    fun `a month without income shows zero and no chip`() {
        shown = report(income = 0, lastMonth = 0)
        show()

        rule.onNodeWithText(money(0)).assertIsDisplayed()
        chips(R.string.delta_up_cd).assertCountEquals(0)
        chips(R.string.delta_down_cd).assertCountEquals(0)
        rule.onAllNodes(hasContentDescription(context.getString(R.string.delta_unchanged))).assertCountEquals(0)
    }
}
