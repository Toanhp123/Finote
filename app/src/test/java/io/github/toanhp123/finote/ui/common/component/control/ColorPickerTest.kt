package io.github.toanhp123.finote.ui.common.component.control

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPaletteArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The swatch lays out as the circle you see (40dp), like a chip. Its 48dp touch target is Compose's own minimum touch
 * target, so the ripple is the swatch and a D3 gap is measured to the circle.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class ColorPickerTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val picked = mutableListOf<Int>()

    private fun swatch(number: Int) = context.getString(R.string.color_swatch_cd, number)

    private fun show() {
        rule.setContent {
            FinoteTheme {
                Column(Modifier.padding(FinoteTheme.spacing.lg)) {
                    ColorPicker(selected = 0, onPick = { picked += it })
                }
            }
        }
    }

    @Test
    fun `a swatch is as big as its circle, not a touch target`() {
        show()

        val bounds = rule.onNodeWithContentDescription(swatch(1)).getUnclippedBoundsInRoot()
        assertEquals("swatch width", 40f, bounds.width.value, 0.5f)
        assertEquals("swatch height", 40f, bounds.height.value, 0.5f)
    }

    @Test
    fun `swatches of one group sit sm apart, in a row and between rows`() {
        show()

        val first = rule.onNodeWithContentDescription(swatch(1)).getUnclippedBoundsInRoot()
        val second = rule.onNodeWithContentDescription(swatch(2)).getUnclippedBoundsInRoot()
        // w360 - 2 * lg leaves 328dp: seven swatches of 40 and six gaps of 8 fit, so the eighth wraps.
        val wrapped = rule.onNodeWithContentDescription(swatch(8)).getUnclippedBoundsInRoot()
        assertEquals("gap in a row", 8f, (second.left - first.right).value, 0.5f)
        assertEquals("gap between rows", 8f, (wrapped.top - first.bottom).value, 0.5f)
    }

    @Test
    fun `a tap just outside the circle, in the touch target, picks the swatch`() {
        show()

        rule.onNodeWithContentDescription(swatch(1)).performTouchInput { click(Offset(centerX, -4.dp.toPx())) }

        assertEquals(listOf(CategoryPaletteArgb[0]), picked)
    }

    @Test
    fun `a tap well outside the touch target misses the swatch`() {
        show()

        rule.onNodeWithContentDescription(swatch(1)).performTouchInput { click(Offset(centerX, -8.dp.toPx())) }

        assertTrue(picked.isEmpty())
    }
}
