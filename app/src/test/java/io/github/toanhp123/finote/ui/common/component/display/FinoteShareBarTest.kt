package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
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
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class FinoteShareBarTest {
    @get:Rule
    val rule = createComposeRule()

    private fun show(vararg segments: ShareSegment) =
        rule.setContent { FinoteTheme { FinoteShareBar(segments.toList(), "Ăn uống 60%") } }

    @Test
    fun `weights drop non positive values and sum to one`() {
        val weights =
            shareWeights(listOf(ShareSegment(3, 11), ShareSegment(0, 22), ShareSegment(-2, 33), ShareSegment(1, 44)))

        assertEquals(listOf(11, 44), weights.map { it.second })
        assertEquals(0.75f, weights[0].first, 0.001f)
        assertEquals(0.25f, weights[1].first, 0.001f)
    }

    @Test
    fun `empty and all non positive give no weights`() {
        assertTrue(shareWeights(emptyList()).isEmpty())
        assertTrue(shareWeights(listOf(ShareSegment(0, 1), ShareSegment(-5, 2))).isEmpty())
    }

    @Test
    fun `values past the long range do not crash`() {
        val weights = shareWeights(List(3) { ShareSegment(Long.MAX_VALUE / 2, 0) })

        assertEquals(3, weights.size)
        weights.forEach { assertEquals(1f / 3, it.first, 0.001f) }
    }

    @Test
    fun `one node with the description`() {
        show(ShareSegment(3, 11), ShareSegment(1, 44))

        rule.onAllNodes(hasContentDescription("Ăn uống 60%")).assertCountEquals(1)
    }

    @Test
    fun `an empty bar still shows the track`() {
        show()

        rule.onAllNodes(hasContentDescription("Ăn uống 60%")).assertCountEquals(1)
    }

    @Test
    fun `height is the token`() {
        show(ShareSegment(3, 11), ShareSegment(1, 44))

        rule.onNode(hasContentDescription("Ăn uống 60%")).assertHeightIsEqualTo(12.dp)
    }

    @Test
    fun `toString hides the value`() {
        assertFalse(ShareSegment(4_200_000, 0).toString().contains("4200000"))
    }
}
