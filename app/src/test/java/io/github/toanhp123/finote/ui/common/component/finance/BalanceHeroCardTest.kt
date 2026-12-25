package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.material3.Text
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
                BalanceHeroCard(label = "Spent", amount = 100, footer = { Text("Footer row") })
            }
        }

        rule.onNodeWithText("Footer row").assertIsDisplayed()
    }

    @Test
    fun `card without footer has no clickable node`() {
        rule.setContent {
            FinoteTheme { BalanceHeroCard(label = "Spent", amount = 100) }
        }

        rule.onAllNodes(hasClickAction()).assertCountEquals(0)
    }

    @Test
    fun `body sits under the figure and above the footer`() {
        rule.setContent {
            FinoteTheme {
                BalanceHeroCard(label = "Spent", amount = 777_000, body = { Text("B") }, footer = { Text("F") })
            }
        }

        val figure = rule.onNodeWithText("777", substring = true).fetchSemanticsNode().boundsInRoot
        val body = rule.onNodeWithText("B").fetchSemanticsNode().boundsInRoot
        val footer = rule.onNodeWithText("F").fetchSemanticsNode().boundsInRoot
        assertTrue(body.top >= figure.bottom)
        assertTrue(body.bottom <= footer.top)
    }

    @Test
    fun `defaults keep today's label color`() {
        var onSurface = Color.Unspecified
        rule.setContent {
            FinoteTheme {
                onSurface = FinoteTheme.scheme.onSurface
                BalanceHeroCard(label = "Spent", amount = 777_000)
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
}
