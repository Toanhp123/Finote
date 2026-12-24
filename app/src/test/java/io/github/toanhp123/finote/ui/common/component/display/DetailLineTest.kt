package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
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
class DetailLineTest {
    @get:Rule
    val rule = createComposeRule()

    private fun show(value: String) {
        rule.setContent { FinoteTheme { Box(Modifier.width(300.dp)) { DetailLine("Account", value) } } }
    }

    private fun bounds(text: String) = rule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    @Test
    fun `a short value sits at the end of the label's line`() {
        show("Wallet")

        assertTrue(bounds("Wallet").top < bounds("Account").bottom)
        assertEquals(300f, bounds("Wallet").right.value, 1f)
    }

    @Test
    fun `a value that does not fit goes under the label`() {
        val value = "A long note about a lunch with the whole project team"
        show(value)

        assertTrue(bounds(value).top >= bounds("Account").bottom)
        assertEquals(bounds("Account").left, bounds(value).left)
    }
}
