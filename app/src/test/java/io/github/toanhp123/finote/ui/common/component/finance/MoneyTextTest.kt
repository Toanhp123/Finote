package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextStyle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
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
}
