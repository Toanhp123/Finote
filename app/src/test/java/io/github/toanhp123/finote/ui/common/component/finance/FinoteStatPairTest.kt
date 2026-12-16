package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.component.display.DeltaTone
import io.github.toanhp123.finote.ui.common.component.display.FinoteDeltaChip
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class FinoteStatPairTest {
    @get:Rule
    val rule = createComposeRule()

    private val monthLabel = "Tháng này"
    private val lastLabel = "Tháng trước"

    private fun show(
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                FinoteTheme { content() }
            }
        }
    }

    @Test
    fun `two columns side by side at normal font`() {
        show { FinoteStatPair(StatItem(monthLabel, 4_200_000), StatItem(lastLabel, 3_100_000)) }

        val first = rule.onNodeWithText(monthLabel, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val second = rule.onNodeWithText(lastLabel, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("second label ${second.left} should start right of first ${first.right}", second.left > first.right)
    }

    @Test
    fun `columns stack at font scale 2`() {
        show(fontScale = 2f) { FinoteStatPair(StatItem(monthLabel, 4_200_000), StatItem(lastLabel, 3_100_000)) }

        val firstAmount =
            rule.onNodeWithText("4.200.000\u00A0₫", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val second = rule.onNodeWithText(lastLabel, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val message = "second label ${second.top} should be under ${firstAmount.bottom}"
        assertTrue(message, second.top >= firstAmount.bottom)
    }

    @Test
    fun `null amount shows a dash and reads no data`() {
        show { FinoteStatPair(StatItem(monthLabel, null), StatItem(lastLabel, 3_100_000)) }

        rule
            .onNode(hasText(monthLabel) and hasText("Không có số liệu"))
            .assertExists()
    }

    @Test
    fun `badge is drawn under the amount`() {
        show {
            FinoteStatPair(
                StatItem(monthLabel, 4_200_000, badge = { Text("chip", Modifier.testTag("badge")) }),
                StatItem(lastLabel, 3_100_000),
            )
        }

        val amount = rule.onNodeWithText("4.200.000\u00A0₫", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val badge = rule.onNodeWithTag("badge", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("badge top ${badge.top} should be under amount bottom ${amount.bottom}", badge.top >= amount.bottom)
    }

    @Test
    fun `label and amount are one TalkBack stop`() {
        show {
            FinoteStatPair(
                StatItem(
                    monthLabel,
                    4_200_000,
                    badge = { FinoteDeltaChip(amount = 120_000, percent = null, tone = DeltaTone.Good) },
                ),
                StatItem(lastLabel, 3_100_000),
            )
        }

        val stop = hasText(monthLabel) and hasText("4.200.000\u00A0₫")
        rule.onNode(stop).assertExists().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        rule.onAllNodes(stop and hasAnyDescendant(hasContentDescription("Tăng", substring = true))).assertCountEquals(0)
        rule.onNode(hasContentDescription("Tăng", substring = true)).assertExists()
    }

    // The widest amount the app shows, at half of amountMedium (the floor MoneyText shrinks to), in a 320dp screen.
    private fun assertFloorFits(
        fontScale: Float,
        columnWidthOf: (Dp, Dp) -> Dp,
    ) {
        lateinit var measurer: TextMeasurer
        lateinit var style: TextStyle
        var columnWidth = 0
        show(fontScale) {
            measurer = rememberTextMeasurer()
            style = FinoteTheme.typography.amountMedium
            columnWidth = with(LocalDensity.current) { columnWidthOf(320.dp, FinoteTheme.spacing.md).roundToPx() }
        }

        rule.runOnIdle {
            val layout =
                measurer.measure(
                    text = "999.999.999.999.999\u00A0₫",
                    style = style.copy(fontSize = style.fontSize / 2),
                    maxLines = 1,
                    softWrap = false,
                    constraints = Constraints(maxWidth = columnWidth),
                )
            assertFalse("the amount overflows at the shrink floor", layout.hasVisualOverflow)
        }
    }

    @Test
    fun `huge amount fits at the shrink floor in a side by side column`() =
        assertFloorFits(fontScale = 1f) { screen, gap -> (screen - gap) / 2 }

    @Test
    fun `huge amount fits at the shrink floor when stacked at font scale 2`() =
        assertFloorFits(fontScale = 2f) { screen, _ -> screen }

    @Test
    fun `toString hides the amount`() {
        assertFalse(StatItem("Tháng này", 4_200_000).toString().contains("4200000"))
    }
}
