package io.github.toanhp123.finote.ui.analysis.component

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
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
class NetWorthFooterTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `net worth loading keeps a footer placeholder`() {
        var netWorth by mutableStateOf<NetWorthCardUi>(NetWorthCardUi.Loading)
        rule.setContent { FinoteTheme { NetWorthFooter(netWorth, onClick = {}) } }
        val placeholder = rule.onNodeWithTag(NET_WORTH_PLACEHOLDER_TAG).getUnclippedBoundsInRoot().height

        // The longest row: a chip and a sparkline next to the total, in the longer Vietnamese title.
        netWorth = NetWorthCardUi.Shown(total = 5_000_000, change = 100_000, points = listOf(4_000_000, 5_000_000))
        rule.waitForIdle()
        val title = context.getString(R.string.overview_net_worth_today)
        val footer = rule.onNode(hasClickAction() and hasText(title)).getUnclippedBoundsInRoot().height

        // Same height: nothing under the card jumps when the total arrives.
        assertEquals(footer.value, placeholder.value, 1f)
    }

    private fun show(netWorth: NetWorthCardUi) =
        rule.setContent { FinoteTheme { NetWorthFooter(netWorth, onClick = {}) } }

    private fun text(id: Int) = context.getString(id)

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, context.resources.configuration.locales[0])

    private fun chip(change: Long) = context.getString(R.string.delta_up_cd, money(change))

    @Test
    fun `net worth footer says today, with a chip for the change and a sparkline`() {
        show(NetWorthCardUi.Shown(total = 5_000_000, change = 100_000, points = listOf(4_000_000, 5_000_000)))

        rule.onNode(hasClickAction() and hasText(text(R.string.overview_net_worth_today))).assertIsDisplayed()
        rule.onNodeWithContentDescription(chip(100_000)).assertIsDisplayed()
        rule.onNodeWithContentDescription(text(R.string.overview_net_worth_trend_cd)).assertIsDisplayed()
    }

    // A total of billions and a chip of millions fill the second line: the sparkline stays on the first, never a third.
    @Test
    fun `a large net worth keeps the footer on two lines at 360dp`() {
        show(NetWorthCardUi.Shown(2_450_000_000, 12_500_000, listOf(2_000_000_000, 2_100_000_000, 2_450_000_000)))

        fun boundsOf(node: SemanticsNodeInteraction) = node.getUnclippedBoundsInRoot()
        val title = boundsOf(rule.onNodeWithText(text(R.string.overview_net_worth_today), useUnmergedTree = true))
        val total = boundsOf(rule.onNodeWithText(money(2_450_000_000), useUnmergedTree = true))
        val chip = boundsOf(rule.onNodeWithContentDescription(chip(12_500_000), useUnmergedTree = true))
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
        show(NetWorthCardUi.Shown(total = 5_000_000, change = null, points = listOf(5_000_000)))

        rule.onNode(hasClickAction() and hasText(text(R.string.overview_net_worth_today))).assertIsDisplayed()
        rule
            .onNodeWithContentDescription(context.getString(R.string.delta_up_cd, ""), substring = true)
            .assertDoesNotExist()
        rule.onNodeWithContentDescription(text(R.string.overview_net_worth_trend_cd)).assertDoesNotExist()
    }
}
