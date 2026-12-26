package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class FinoteDeltaChipTest {
    @get:Rule
    val rule = createComposeRule()

    private fun show(
        amount: Long?,
        percent: Int?,
        tone: DeltaTone,
    ) = rule.setContent { FinoteTheme { FinoteDeltaChip(amount, percent, tone) } }

    private fun minusCount(node: SemanticsNode): Int =
        (node.config.getOrNull(SemanticsProperties.Text)?.sumOf { text -> text.count { it == '\u2212' } } ?: 0) +
            node.children.sumOf(::minusCount)

    @Test
    fun `rise shows up arrow plus sign and the amount`() {
        show(120_000, null, DeltaTone.Good)

        rule.onNodeWithText("▲", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("+", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("120.000\u00A0₫", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `negative amount shows one minus`() {
        show(-120_000, null, DeltaTone.Bad)

        rule.onNodeWithText("▼", useUnmergedTree = true).assertExists()
        assertEquals(1, minusCount(rule.onRoot(useUnmergedTree = true).fetchSemanticsNode()))
    }

    @Test
    fun `zero shows dash and reads no change`() {
        show(0, 0, DeltaTone.Neutral)

        rule.onNodeWithText("\u2013", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Không đổi", useUnmergedTree = true).assertExists()
        rule.onAllNodes(hasText("0", substring = true), useUnmergedTree = true).assertCountEquals(0)
        rule.onAllNodes(hasText("%", substring = true), useUnmergedTree = true).assertCountEquals(0)
        rule.onNode(hasContentDescription("Không đổi", substring = false)).assertExists()
    }

    @Test
    fun `percent only shows the percent`() {
        show(null, 12, DeltaTone.Good)

        rule.onNodeWithText("12%", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("▲", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `description reads direction amount and percent`() {
        show(120_000, 12, DeltaTone.Good)

        rule.onAllNodes(hasContentDescription("Tăng 120.000\u00A0₫, 12 phần trăm")).assertCountEquals(1)
    }

    @Test
    fun `no chip while hidden`() {
        rule.setContent {
            FinoteTheme {
                CompositionLocalProvider(LocalAmountsHidden provides true) {
                    FinoteDeltaChip(120_000, 12, DeltaTone.Good)
                }
            }
        }

        assertEquals(
            0,
            rule
                .onRoot(useUnmergedTree = true)
                .fetchSemanticsNode()
                .children.size,
        )
    }

    @Test
    fun `chip is not clickable`() {
        show(120_000, 12, DeltaTone.Good)

        rule
            .onNode(hasContentDescription("Tăng", substring = true))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun `amount and percent both null throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            rule.setContent { FinoteTheme { FinoteDeltaChip(null, null, DeltaTone.Neutral) } }
        }
    }
}
