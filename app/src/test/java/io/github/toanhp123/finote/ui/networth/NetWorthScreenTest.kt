package io.github.toanhp123.finote.ui.networth

import android.content.Context
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.format.formatMonthYear
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h900dp")
class NetWorthScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    // The test tags set in NetWorthScreen; Konsist keeps constants out of screen files.
    private val summaryCard = "net_worth_summary_card"
    private val monthsCard = "net_worth_months_card"
    private val last = YearMonth.of(2026, 11)

    // 24 months: the range switch shows, and the chart and the list hold the last twelve.
    private val months =
        List(24) { i ->
            NetWorthMonth(
                last.minusMonths((23 - i).toLong()),
                total = 10_000_000L + i * 1_000_000L,
                change = 1_000_000L,
            )
        }

    private fun show() =
        rule.setContent {
            FinoteTheme {
                NetWorthScreen(state = NetWorthState(isLoading = false, months = months), onIntent = {})
            }
        }

    private fun assertInside(
        inner: SemanticsNodeInteraction,
        card: String,
    ) {
        val outer = rule.onNodeWithTag(card).getUnclippedBoundsInRoot()
        val box = inner.getUnclippedBoundsInRoot()
        assertTrue(
            "$box must sit inside $card $outer",
            box.left >= outer.left && box.right <= outer.right && box.top >= outer.top && box.bottom <= outer.bottom,
        )
    }

    @Test
    fun `total, range switch and chart share one card`() {
        show()

        val total = formatMoney(months.last().total, MoneyKind.Neutral, Locale.US)
        val chart =
            context.getString(
                R.string.net_worth_chart_cd,
                formatMonthYear(last.minusMonths(11), Locale.US),
                formatMonthYear(last, Locale.US),
            )
        assertInside(rule.onAllNodesWithText(total).onFirst(), summaryCard)
        assertInside(rule.onNodeWithText(context.getString(R.string.net_worth_range_12)), summaryCard)
        assertInside(rule.onNodeWithContentDescription(chart), summaryCard)
    }

    @Test
    fun `month rows share one card`() {
        show()

        rule.onAllNodesWithTag(monthsCard).assertCountEquals(1)
        // The list is newest first: both ends of the twelve shown months sit in the same card.
        assertInside(rule.onAllNodesWithText(formatMonthYear(last, Locale.US)).onFirst(), monthsCard)
        assertInside(
            rule.onAllNodesWithText(formatMonthYear(last.minusMonths(11), Locale.US)).onFirst(),
            monthsCard,
        )
    }
}
