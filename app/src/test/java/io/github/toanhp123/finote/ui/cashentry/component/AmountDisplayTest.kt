package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.cashentry.logic.AmountExpression
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class AmountDisplayTest {
    @get:Rule
    val rule = createComposeRule()

    private var lineHeight = 0f

    private fun height(tag: String) =
        rule
            .onNodeWithTag(tag)
            .getUnclippedBoundsInRoot()
            .height.value

    // Cash entry types onto this display and keeps the default: the empty line stays, so its keypad does not jump
    // on the first key. Reconcile has a field label above and drops the empty line, so the label stays by the amount.
    @Test
    fun `an empty expression keeps its line by default and drops it when asked`() {
        rule.setContent {
            FinoteTheme {
                lineHeight =
                    with(LocalDensity.current) {
                        FinoteTheme.typography.body.lineHeight
                            .toDp()
                            .value
                    }
                Column {
                    for ((tag, reserve) in listOf("kept" to true, "dropped" to false)) {
                        AmountDisplay(
                            expression = "",
                            result = AmountExpression.evaluate(""),
                            kind = MoneyKind.Neutral,
                            modifier = Modifier.testTag(tag),
                            reserveExpressionLine = reserve,
                        )
                    }
                }
            }
        }

        assertEquals(height("kept") - lineHeight, height("dropped"), 0.01f)
    }

    @Test
    fun `a typed expression shows its line either way`() {
        rule.setContent {
            FinoteTheme {
                Column {
                    for ((tag, reserve) in listOf("kept" to true, "dropped" to false)) {
                        AmountDisplay(
                            expression = "5",
                            result = AmountExpression.evaluate("5"),
                            kind = MoneyKind.Neutral,
                            modifier = Modifier.testTag(tag),
                            reserveExpressionLine = reserve,
                        )
                    }
                }
            }
        }

        assertEquals(height("kept"), height("dropped"), 0.01f)
    }
}
