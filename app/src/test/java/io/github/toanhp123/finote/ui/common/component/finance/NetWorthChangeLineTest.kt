package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
@Config(sdk = [37], qualifiers = "vi")
class NetWorthChangeLineTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `a fall stays red with its minus sign`() {
        var text = ""
        var red = Color.Unspecified
        rule.setContent {
            FinoteTheme {
                red = FinoteTheme.colors.expense.color
                text = moneyString(-4_200_000, MoneyKind.Expense)
                NetWorthChangeLine(change = -4_200_000)
            }
        }

        assertEquals('\u2212', text.first())
        assertEquals(
            red,
            rule
                .textLayout(text)
                .layoutInput.style.color,
        )
    }
}
