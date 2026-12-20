package io.github.toanhp123.finote.ui.common.component.display

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.ceil

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class FinoteCardTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `content padding none lets a child fill the card width`() {
        rule.setContent {
            FinoteTheme {
                FinoteCard(Modifier.width(200.dp).testTag("card"), contentPadding = FinoteTheme.spacing.none) {
                    Box(Modifier.fillMaxWidth().height(10.dp).testTag("child"))
                }
            }
        }

        val card = rule.onNodeWithTag("card").getUnclippedBoundsInRoot().width
        val child = rule.onNodeWithTag("child").getUnclippedBoundsInRoot().width
        assertEquals(card, child)
    }

    @Test
    fun `default content padding insets the child`() {
        rule.setContent {
            FinoteTheme {
                FinoteCard(Modifier.width(200.dp).testTag("card")) {
                    Box(Modifier.fillMaxWidth().height(10.dp).testTag("child"))
                }
            }
        }

        val card = rule.onNodeWithTag("card").getUnclippedBoundsInRoot().width
        val child = rule.onNodeWithTag("child").getUnclippedBoundsInRoot().width
        assertEquals(card - 24.dp, child)
    }

    @Test
    fun `card draws a hairline`() {
        var card = 0
        var background = 0
        rule.setContent {
            FinoteTheme {
                card = FinoteTheme.colors.card.toArgb()
                background = FinoteTheme.colors.background.toArgb()
                FinoteCard(Modifier.width(200.dp).testTag("card")) {
                    Box(Modifier.fillMaxWidth().height(10.dp))
                }
            }
        }
        rule.waitForIdle()

        // captureToImage returns a flat placeholder under Robolectric, so draw the content view into a bitmap.
        val content = rule.activity.findViewById<View>(android.R.id.content)
        val bitmap = Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888)
        content.draw(Canvas(bitmap))
        // boundsInWindow is in window pixels; the bitmap starts at the content view.
        val origin = IntArray(2).also(content::getLocationInWindow)
        val bounds = rule.onNodeWithTag("card").fetchSemanticsNode().boundsInWindow
        val x = bounds.center.x.toInt() - origin[0]
        val top = ceil(bounds.top).toInt() - origin[1]
        val edge = bitmap.getPixel(x, top)
        val inner = bitmap.getPixel(x, top + 4)

        assertEquals("inside the card is its fill", card, inner)
        assertNotEquals("the top edge is not the card fill", inner, edge)
        assertNotEquals("the top edge is not the screen background", background, edge)
    }
}
