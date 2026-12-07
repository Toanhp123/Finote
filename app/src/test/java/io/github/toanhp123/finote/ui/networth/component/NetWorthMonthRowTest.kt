package io.github.toanhp123.finote.ui.networth.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.format.formatMonthYear
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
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
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class NetWorthMonthRowTest {
    @get:Rule
    val rule = createComposeRule()

    private val month = NetWorthMonth(YearMonth.of(2026, 12), total = 12_450_000, change = 450_000)

    private class Bounds(
        val month: DpRect,
        val total: DpRect,
        val change: DpRect,
    )

    private fun show(
        width: Dp,
        fontScale: Float,
    ): Bounds {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
                FinoteTheme { Box(Modifier.width(width)) { NetWorthMonthRow(month) } }
            }
        }

        fun boundsOf(text: String) = rule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()
        return Bounds(
            month = boundsOf(formatMonthYear(month.month, Locale.US)),
            total = boundsOf(formatMoney(month.total, MoneyKind.Neutral, Locale.US)),
            change = boundsOf(formatMoney(450_000, MoneyKind.Income, Locale.US)),
        )
    }

    @Test
    fun `month and total on one line put the change line under the total at the end`() {
        val b = show(width = 340.dp, fontScale = 1f)

        assertTrue("month and total must share a line", b.total.top < b.month.bottom)
        assertTrue("total must be right of the month", b.total.left >= b.month.right)
        assertTrue("change must be under the total", b.change.top >= b.total.bottom)
        assertEquals(b.total.right.value, b.change.right.value, 0.5f)
    }

    @Test
    fun `a wrapped total and the change line start at the month's start edge`() {
        val b = show(width = 160.dp, fontScale = 2f)

        assertTrue("total must be under the month", b.total.top >= b.month.bottom)
        assertTrue("change must be under the total", b.change.top >= b.total.bottom)
        assertEquals(b.month.left.value, b.total.left.value, 0.5f)
        assertEquals(b.month.left.value, b.change.left.value, 0.5f)
    }

    @Test
    fun `month and total are one merged semantics node`() {
        show(width = 340.dp, fontScale = 1f)

        // One merged node reads the month and the total together.
        rule
            .onAllNodes(
                hasText(formatMonthYear(month.month, Locale.US)) and
                    hasText(formatMoney(month.total, MoneyKind.Neutral, Locale.US)),
            ).assertCountEquals(1)
    }
}
