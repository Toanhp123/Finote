package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FinoteTopBarTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `divider flag follows isDividerShown`() {
        var isShown by mutableStateOf(false)
        rule.setContent { FinoteTheme { FinoteTopBar(title = "Transactions", isDividerShown = isShown) } }

        rule.onNode(SemanticsMatcher.expectValue(TopBarDividerShown, false)).assertExists()

        rule.runOnIdle { isShown = true }

        rule.onNode(SemanticsMatcher.expectValue(TopBarDividerShown, true)).assertExists()
    }

    @Test
    fun `the divider is under the pinned slot`() {
        rule.setContent {
            FinoteTheme {
                FinoteTopBar(title = "Transactions", pinned = { Text("tabs", Modifier.testTag("pinned")) })
            }
        }

        val bar = rule.onNode(SemanticsMatcher.keyIsDefined(TopBarDividerShown)).fetchSemanticsNode()
        val pinned = rule.onNodeWithTag("pinned").fetchSemanticsNode()
        assertEquals(pinned.boundsInRoot.bottom, bar.boundsInRoot.bottom)
    }

    @Test
    fun `divider takes no height`() {
        var isShown by mutableStateOf(false)
        rule.setContent {
            FinoteTheme {
                FinoteTopBar(title = "Transactions", modifier = Modifier.testTag("bar"), isDividerShown = isShown)
            }
        }
        val hiddenHeight =
            rule
                .onNodeWithTag("bar")
                .fetchSemanticsNode()
                .size.height

        rule.runOnIdle { isShown = true }
        rule.waitForIdle()

        assertEquals(
            hiddenHeight,
            rule
                .onNodeWithTag("bar")
                .fetchSemanticsNode()
                .size.height,
        )
    }
}
