package io.github.toanhp123.finote.ui.common.component.layout

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.SteppedLifecycleOwner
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

    // A page is below RESUMED while it fades in or out; a tap then would be a second, unwanted leave.
    @Test
    fun `back acts only while its page is resumed`() {
        val owner = SteppedLifecycleOwner()
        owner.state = Lifecycle.State.STARTED
        var backs = 0
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                FinoteTheme { FinoteTopBar(title = "Transactions", onBack = { backs++ }) }
            }
        }
        val label = ApplicationProvider.getApplicationContext<Context>().getString(R.string.cd_back)

        rule.onNodeWithContentDescription(label).performClick()
        rule.runOnIdle { assertEquals(0, backs) }

        rule.runOnIdle { owner.state = Lifecycle.State.RESUMED }
        rule.onNodeWithContentDescription(label).performClick()
        rule.runOnIdle { assertEquals(1, backs) }
    }
}
