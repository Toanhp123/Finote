package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class DayHeaderTest {
    @get:Rule
    val rule = createComposeRule()

    private val today = LocalDate.of(2026, 11, 5)

    private fun heightsWith(hasNet: Boolean): Pair<Dp, Dp> {
        var gap = Dp.Unspecified
        rule.setContent {
            FinoteTheme {
                gap = FinoteTheme.spacing.md
                Column {
                    DayHeader(today, today, net = if (hasNet) -85_000 else null, modifier = Modifier.testTag(HEADER))
                    DayHeaderSpacer(hasNet = hasNet, modifier = Modifier.testTag(SPACER))
                }
            }
        }
        val header = rule.onNodeWithTag(HEADER).getUnclippedBoundsInRoot().height
        val spacer = rule.onNodeWithTag(SPACER).getUnclippedBoundsInRoot().height
        return header + gap to spacer
    }

    // The skeleton below a list's chips holds this space, so the first loaded card lands where its first block was.
    @Test
    fun `the spacer is as tall as a header with a net and its gap`() {
        val (header, spacer) = heightsWith(hasNet = true)

        assertEquals(header.value, spacer.value, 0.5f)
    }

    @Test
    fun `the spacer is as tall as a header without a net and its gap`() {
        val (header, spacer) = heightsWith(hasNet = false)

        assertEquals(header.value, spacer.value, 0.5f)
    }
}

private const val HEADER = "header"
private const val SPACER = "spacer"
