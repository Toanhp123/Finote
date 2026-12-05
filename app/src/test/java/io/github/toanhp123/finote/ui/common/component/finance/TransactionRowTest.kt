package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.format.MoneyKind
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
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TransactionRowTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `fee label and amount are one accessibility node`() {
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                TransactionRow(
                    title = "Food",
                    subtitle = "Cash",
                    amount = 45_000,
                    kind = MoneyKind.Expense,
                    iconRes = R.drawable.ic_restaurant,
                    colorArgb = 0,
                    fee = 1_000,
                )
            }
        }

        val nodes = rule.onAllNodesWithText("Fee", substring = true, useUnmergedTree = false).fetchSemanticsNodes()
        assertEquals(1, nodes.size)
        val spoken = nodes.single().config[SemanticsProperties.Text].joinToString(" ") { it.text }
        assertTrue("fee node reads \"$spoken\", it must hold the fee amount", spoken.contains("1,000"))
    }
}
