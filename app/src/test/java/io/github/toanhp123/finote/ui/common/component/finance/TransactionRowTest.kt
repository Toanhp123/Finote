package io.github.toanhp123.finote.ui.common.component.finance

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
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
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `fee label and amount are one accessibility node`() {
        rule.setContent {
            FinoteTheme {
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

    @Test
    fun `row draws no card of its own`() {
        var background = 0
        rule.setContent {
            FinoteTheme {
                background = FinoteTheme.colors.background.toArgb()
                Box(Modifier.background(FinoteTheme.colors.background)) {
                    TransactionRow(
                        title = "Food",
                        subtitle = "Cash",
                        amount = 45_000,
                        kind = MoneyKind.Expense,
                        iconRes = R.drawable.ic_restaurant,
                        colorArgb = 0,
                        modifier = Modifier.testTag("row"),
                    )
                }
            }
        }
        rule.waitForIdle()

        // captureToImage returns a flat placeholder under Robolectric, so draw the content view into a bitmap.
        val content = rule.activity.findViewById<View>(android.R.id.content)
        val bitmap = Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888)
        content.draw(Canvas(bitmap))
        val origin = IntArray(2).also(content::getLocationInWindow)
        val bounds = rule.onNodeWithTag("row").fetchSemanticsNode().boundsInWindow
        // A pixel in the row's left padding: a card would paint its fill there.
        val x = bounds.left.toInt() - origin[0] + 4
        val y = bounds.center.y.toInt() - origin[1]

        assertEquals("the row shows the surface under it", background, bitmap.getPixel(x, y))
    }
}
