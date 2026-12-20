package io.github.toanhp123.finote.ui.budgetedit.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteSpacing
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
class ThresholdChipsTest {
    @get:Rule
    val rule = createComposeRule()

    // A chip is as tall as its pill now, so a wrapped row sits `sm` under the one above, the same as the gap between
    // chips on a line. Before, the invisible 48dp box made it 12 by accident.
    @Test
    fun `wrapped chip rows are sm apart, like the chips on one line`() {
        rule.setContent {
            FinoteTheme {
                Box(Modifier.width(150.dp)) { ThresholdChips(selected = 80, onPick = {}) }
            }
        }

        val first = rule.onNodeWithText("50%").getUnclippedBoundsInRoot()
        val wrapped = rule.onNodeWithText("90%").getUnclippedBoundsInRoot()
        assertEquals("row gap", FinoteSpacing().sm.value, (wrapped.top - first.bottom).value, 0.5f)
    }
}
