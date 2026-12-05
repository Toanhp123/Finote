package io.github.toanhp123.finote.ui.common.component.control

import android.app.Application
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class FinoteButtonTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `a loading button announces loading and no progress value`() {
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                FinoteButton(text = "Save", onClick = {}, isLoading = true)
            }
        }

        rule
            .onNode(hasClickAction())
            .assertContentDescriptionEquals(
                ApplicationProvider.getApplicationContext<Application>().getString(R.string.cd_loading),
            ).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ProgressBarRangeInfo))
        // The arc itself must not expose a progress value in any tree.
        rule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo), useUnmergedTree = true)
            .assertCountEquals(0)
    }
}
