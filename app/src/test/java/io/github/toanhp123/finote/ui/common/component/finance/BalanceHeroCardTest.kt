package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class BalanceHeroCardTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `footer draws when given`() {
        rule.setContent {
            FinoteTheme {
                BalanceHeroCard(label = "Spent", amount = 100, income = 0, net = 0, footer = { Text("Footer row") })
            }
        }

        rule.onNodeWithText("Footer row").assertIsDisplayed()
    }

    @Test
    fun `card without footer has no clickable node`() {
        rule.setContent {
            FinoteTheme { BalanceHeroCard(label = "Spent", amount = 100, income = 0, net = 0) }
        }

        rule.onAllNodes(hasClickAction()).assertCountEquals(0)
    }

    @Test
    fun `a new amount in the same month replaces the figure without a slide`() {
        var amount by mutableLongStateOf(111_000)
        rule.setContent {
            FinoteTheme {
                BalanceHeroCard(label = "Spent", amount = amount, income = 0, net = 0, month = YearMonth.of(2026, 11))
            }
        }
        rule.mainClock.autoAdvance = false

        rule.runOnIdle { amount = 222_000 }
        advanceFrames()

        rule.onNodeWithText("222", substring = true).assertExists()
        // A slide would keep the outgoing figure on screen for a while.
        rule.onNodeWithText("111", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a new month slides and keeps the outgoing figure until the slide ends`() {
        var month by mutableStateOf(YearMonth.of(2026, 11))
        var amount by mutableLongStateOf(111_000)
        rule.setContent {
            FinoteTheme { BalanceHeroCard(label = "Spent", amount = amount, income = 0, net = 0, month = month) }
        }
        rule.mainClock.autoAdvance = false

        rule.runOnIdle {
            month = month.plusMonths(1)
            amount = 222_000
        }
        advanceFrames()

        rule.onNodeWithText("222", substring = true).assertExists()
        rule.onNodeWithText("111", substring = true).assertExists()
    }

    @Test
    fun `body sits between the figure and the income line`() {
        rule.setContent {
            FinoteTheme {
                BalanceHeroCard(label = "Spent", amount = 777_000, income = 5, net = 6, body = { Text("B") })
            }
        }

        val figureBottom =
            rule
                .onNodeWithText("777", substring = true)
                .fetchSemanticsNode()
                .boundsInRoot.bottom
        val body = rule.onNodeWithText("B").fetchSemanticsNode().boundsInRoot
        val incomeTop =
            rule
                .onNodeWithText("Thu")
                .fetchSemanticsNode()
                .boundsInRoot.top
        assertTrue(body.top >= figureBottom)
        assertTrue(body.bottom <= incomeTop)
    }

    @Test
    fun `defaults keep today's label color`() {
        var onSurface = Color.Unspecified
        rule.setContent {
            FinoteTheme {
                onSurface = FinoteTheme.scheme.onSurface
                BalanceHeroCard(label = "Spent", amount = 777_000, income = 0, net = 0)
            }
        }

        assertEquals(onSurface, rule.onNodeWithText("Spent").textColor())
        assertEquals(onSurface, rule.onNodeWithText("777", substring = true).textColor())
    }

    @Test
    fun `amountColor colors the figure and not the label`() {
        var onSurface = Color.Unspecified
        rule.setContent {
            FinoteTheme {
                onSurface = FinoteTheme.scheme.onSurface
                BalanceHeroCard(
                    label = "Spent",
                    amount = 777_000,
                    income = 0,
                    net = 0,
                    amountColor = Color.Blue,
                )
            }
        }

        assertEquals(onSurface, rule.onNodeWithText("Spent").textColor())
        assertEquals(Color.Blue, rule.onNodeWithText("777", substring = true).textColor())
    }

    private fun SemanticsNodeInteraction.textColor(): Color {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results
            .first()
            .layoutInput.style.color
    }

    private fun advanceFrames() =
        repeat(2) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
}
