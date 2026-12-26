package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextStyle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.component.textLayout
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class MoneyTextTest {
    @get:Rule
    val rule = createComposeRule()

    // TextStyle.Default has no font size; comparing it with a token size used to throw.
    @Test
    fun `a style without a font size does not crash`() {
        rule.setContent {
            FinoteTheme {
                MoneyText(amount = 45_000, kind = MoneyKind.Expense, style = TextStyle.Default, shrinkToFit = true)
            }
        }

        rule.onNodeWithText("45", substring = true).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [37], qualifiers = "vi")
    fun `moneyString matches MoneyText's text`() {
        var sentence = ""
        rule.setContent {
            FinoteTheme {
                sentence = moneyString(1_100, MoneyKind.Neutral)
                MoneyText(amount = 1_100, kind = MoneyKind.Neutral)
            }
        }

        rule.onNodeWithText(sentence).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [37], qualifiers = "vi")
    fun `an expense keeps its minus sign and takes the text color`() {
        var text = ""
        var onSurface = Color.Unspecified
        rule.setContent {
            FinoteTheme {
                onSurface = FinoteTheme.scheme.onSurface
                text = moneyString(45_000, MoneyKind.Expense)
                MoneyText(amount = 45_000, kind = MoneyKind.Expense)
            }
        }

        assertEquals('\u2212', text.first())
        assertEquals(onSurface, colorOf(text))
    }

    @Test
    @Config(sdk = [37], qualifiers = "vi")
    fun `an expense takes the color of its style`() {
        var text = ""
        rule.setContent {
            FinoteTheme {
                text = moneyString(45_000, MoneyKind.Expense)
                val style = FinoteTheme.typography.amountSmall.copy(color = Color.Blue)
                MoneyText(amount = 45_000, kind = MoneyKind.Expense, style = style)
            }
        }

        assertEquals(Color.Blue, colorOf(text))
    }

    @Test
    @Config(sdk = [37], qualifiers = "vi")
    fun `income and transfer keep their colors`() {
        var income = "" to Color.Unspecified
        var transfer = "" to Color.Unspecified
        rule.setContent {
            FinoteTheme {
                val style = FinoteTheme.typography.amountSmall.copy(color = Color.Blue)
                income = moneyString(1_000, MoneyKind.Income) to FinoteTheme.colors.income.color
                transfer = moneyString(2_000, MoneyKind.Transfer) to FinoteTheme.colors.transfer.color
                MoneyText(amount = 1_000, kind = MoneyKind.Income, style = style)
                MoneyText(amount = 2_000, kind = MoneyKind.Transfer, style = style)
            }
        }

        assertEquals(income.second, colorOf(income.first))
        assertEquals(transfer.second, colorOf(transfer.first))
    }

    private fun colorOf(text: String) =
        rule
            .textLayout(text)
            .layoutInput.style.color
}
