package io.github.toanhp123.finote.ui.common.component.finance

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.RowSwipe
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `every row is as high as the others, with its amount level with the title`() {
        rule.setContent {
            FinoteTheme {
                Column {
                    Row("plain", title = "Food")
                    Row("fee", title = "Food", fee = 1_000)
                    Row("note", title = "Food", note = "Pending")
                    Row("long", title = "A very long note about a lunch with the whole project team")
                }
            }
        }

        val rows = listOf("plain", "fee", "note", "long").map { rule.onNodeWithTag(it).fetchSemanticsNode() }
        assertEquals(1, rows.map { it.size.height }.distinct().size)
        val amounts = rule.onAllNodesWithText("45,000", substring = true, useUnmergedTree = true).fetchSemanticsNodes()
        val offsets = amounts.zip(rows) { amount, row -> amount.positionInRoot.y - row.positionInRoot.y }
        assertEquals(4, offsets.size)
        assertEquals(1, offsets.distinct().size)
    }

    @Test
    fun `a screen reader hears why a row is muted`() {
        rule.setContent { FinoteTheme { Row("row", title = "Food", stateLabel = "Not counted") } }

        val config = rule.onNodeWithTag("row").fetchSemanticsNode().config
        assertEquals("Not counted", config[SemanticsProperties.StateDescription])
    }

    @Composable
    private fun Row(
        tag: String,
        title: String,
        fee: Long = 0,
        note: String? = null,
        stateLabel: String? = null,
    ) = TransactionRow(
        title = title,
        subtitle = "Cash",
        amount = 45_000,
        kind = MoneyKind.Expense,
        iconRes = R.drawable.ic_restaurant,
        colorArgb = 0,
        modifier = Modifier.testTag(tag),
        fee = fee,
        note = note,
        isMuted = stateLabel != null,
        stateLabel = stateLabel,
        onClick = {},
    )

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

    @Test
    fun `a muted row in mid-drag shows no red through it`() {
        var card = 0
        rule.setContent {
            FinoteTheme {
                card = FinoteTheme.colors.card.toArgb()
                FinoteCard(contentPadding = FinoteTheme.spacing.none) {
                    TransactionRow(
                        title = "Food",
                        subtitle = "Cash",
                        amount = 45_000,
                        kind = MoneyKind.Expense,
                        iconRes = R.drawable.ic_restaurant,
                        colorArgb = 0,
                        modifier = Modifier.testTag("row"),
                        isMuted = true,
                        onClick = {},
                        onSwipe = {},
                    )
                }
            }
        }
        val start =
            rule
                .onNodeWithTag("row")
                .fetchSemanticsNode()
                .boundsInRoot.center

        rule.onRoot().performTouchInput {
            down(start)
            moveBy(Offset(-0.2f * width, 0f))
        }
        rule.waitForIdle()

        val content = rule.activity.findViewById<View>(android.R.id.content)
        val bitmap = Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888)
        content.draw(Canvas(bitmap))
        val row = rule.onNodeWithTag("row").fetchSemanticsNode()
        assertTrue("the row moved", row.positionInRoot.x < 0f)
        // A pixel in the moving row's end padding.
        val x = (row.positionInRoot.x + row.size.width).toInt() - 4

        assertEquals(card, bitmap.getPixel(x, start.y.toInt()))
    }

    @Test
    fun `the screen reader action swipes, and is absent without onSwipe`() {
        val swipes = mutableListOf<RowSwipe>()
        rule.setContent {
            FinoteTheme {
                Column {
                    listOf("swipes", "stays").forEach { tag ->
                        TransactionRow(
                            title = "Food",
                            subtitle = "Cash",
                            amount = 45_000,
                            kind = MoneyKind.Expense,
                            iconRes = R.drawable.ic_restaurant,
                            colorArgb = 0,
                            modifier = Modifier.testTag(tag),
                            onClick = {},
                            onSwipe =
                                if (tag == "swipes") {
                                    { swipes += it }
                                } else {
                                    null
                                },
                        )
                    }
                }
            }
        }

        fun config(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().config

        assertFalse(SemanticsActions.CustomActions in config("stays"))
        val action = config("swipes")[SemanticsActions.CustomActions].single()
        assertEquals(rule.activity.getString(R.string.action_delete), action.label)
        rule.runOnUiThread { action.action() }
        rule.waitForIdle()

        assertEquals(1, swipes.size)
        assertFalse("a row that is out has no action", SemanticsActions.CustomActions in config("swipes"))
    }
}
