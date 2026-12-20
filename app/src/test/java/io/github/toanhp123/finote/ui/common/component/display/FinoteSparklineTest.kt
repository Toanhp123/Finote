package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class FinoteSparklineTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `ys map min to bottom and max to top`() {
        assertEquals(listOf(1f, 0f, 0.5f), sparklineYs(listOf(10, 20, 15)))
    }

    @Test
    fun `equal points sit in the middle`() {
        assertEquals(listOf(0.5f, 0.5f, 0.5f), sparklineYs(listOf(5, 5, 5)))
    }

    @Test
    fun `extreme values do not overflow`() {
        assertEquals(listOf(1f, 0f), sparklineYs(listOf(Long.MIN_VALUE, Long.MAX_VALUE)))
    }

    @Test
    fun `one point draws nothing and takes no space`() {
        rule.setContent {
            FinoteTheme {
                Box(Modifier.testTag("box")) {
                    FinoteSparkline(points = listOf(5), tone = DeltaTone.Good, contentDescription = "Trend")
                }
            }
        }

        rule.onNodeWithTag("box").assertWidthIsEqualTo(0.dp)
        rule.onAllNodes(hasContentDescription("Trend")).assertCountEquals(0)
    }

    @Test
    fun `size is the token and one node reads the description`() {
        rule.setContent {
            FinoteTheme {
                FinoteSparkline(points = listOf(1, 3, 2), tone = DeltaTone.Bad, contentDescription = "Trend")
            }
        }

        rule.onAllNodes(hasContentDescription("Trend")).assertCountEquals(1)
        rule
            .onNode(hasContentDescription("Trend"))
            .assertWidthIsEqualTo(56.dp)
            .assertHeightIsEqualTo(24.dp)
    }
}
