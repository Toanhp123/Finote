package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
class PickerPageTest {
    @get:Rule
    val rule = createComposeRule()

    // The header is a 48dp box with the title centered, so its own margin under the line is most of the `sm` the sheet
    // puts between a title and its content. An arrangement gap on top would add to it.
    @Test
    fun `the title sits sm above the content, measured to the visible title`() {
        rule.setContent {
            FinoteTheme {
                PickerPage(title = "Account", onBack = {}) {
                    Box(Modifier.fillMaxWidth().height(40.dp).testTag("content"))
                }
            }
        }

        val title = rule.onNodeWithText("Account").getUnclippedBoundsInRoot()
        val content = rule.onNodeWithTag("content").getUnclippedBoundsInRoot()
        // Within 2dp: the 28dp title line is centered in 48dp, which leaves 10dp.
        assertEquals(FinoteSpacing().sm.value, (content.top - title.bottom).value, 2f)
    }
}
