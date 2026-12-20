package io.github.toanhp123.finote.ui.settings.capture

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.SKELETON_TAG
import io.github.toanhp123.finote.ui.common.theme.FinoteSizes
import io.github.toanhp123.finote.ui.common.theme.FinoteSpacing
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.logic.BankSummary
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
class NotificationCaptureSettingsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(id: Int) = context.getString(id)

    private fun show(state: NotificationCaptureSettingsState) {
        rule.setContent {
            FinoteTheme { NotificationCaptureSettingsScreen(state = state, isAccessEnabled = true, onIntent = {}) }
        }
    }

    @Test
    fun `loading keeps the access row and the patterns and holds back the banks`() {
        show(NotificationCaptureSettingsState(isStatusLoaded = true, isLoading = true))

        rule.onNodeWithText(text(R.string.capture_access_row)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.capture_auto_update)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.load_error)).assertDoesNotExist()
    }

    @Test
    fun `a load error keeps the access row and the patterns and shows the error state`() {
        show(NotificationCaptureSettingsState(isStatusLoaded = true, isLoading = false, hasError = true))

        rule.onNodeWithText(text(R.string.capture_access_row)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.capture_auto_update)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
    }

    @Test
    fun `the switch is not drawn before its first value`() {
        show(NotificationCaptureSettingsState(isStatusLoaded = false, isLoading = false))

        rule.onNodeWithText(text(R.string.capture_auto_update)).assertDoesNotExist()
    }

    // D3: elements stacked in a card are `sm` apart. The switch row's 48dp switch is the element above the description.
    @Test
    fun `the description sits sm under the switch`() {
        show(NotificationCaptureSettingsState(isStatusLoaded = true, isLoading = false))

        val title = rule.onNodeWithText(text(R.string.capture_auto_update), useUnmergedTree = true)
        val switchBottom =
            title.getUnclippedBoundsInRoot().let { (it.top + it.bottom) / 2 } + FinoteSizes().touchTarget / 2
        val description = rule.onNodeWithText(text(R.string.capture_privacy), useUnmergedTree = true)
        assertEquals(
            "switch to description",
            FinoteSpacing().sm.value,
            (description.getUnclippedBoundsInRoot().top - switchBottom).value,
            0.5f,
        )
    }

    // The row owns the tap, so the row, not the switch, is the touch target.
    @Test
    fun `the switch row is a touch target`() {
        show(NotificationCaptureSettingsState(isStatusLoaded = true, isLoading = false))

        val row = rule.onNodeWithText(text(R.string.capture_auto_update)).getBoundsInRoot()
        assertTrue("row height ${row.height}", row.height >= FinoteSizes().touchTarget)
    }

    @Test
    fun `loading draws a label block and three bank rows`() {
        show(NotificationCaptureSettingsState(isStatusLoaded = true, isLoading = true))

        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(4)
        // The label block is a placeholder: the title it holds the place of is not read out.
        rule.onNodeWithText(text(R.string.capture_group_banks)).assertDoesNotExist()
    }

    // The label block stands in for "Supported banks", so the first loaded row lands where the first skeleton row was.
    @Test
    fun `the first skeleton row sits where the first bank row lands`() {
        var state by mutableStateOf(NotificationCaptureSettingsState(isStatusLoaded = true, isLoading = true))
        rule.setContent {
            FinoteTheme { NotificationCaptureSettingsScreen(state = state, isAccessEnabled = true, onIntent = {}) }
        }
        val skeletonRowTop = rule.onAllNodesWithTag(SKELETON_TAG)[1].getUnclippedBoundsInRoot().top

        state =
            NotificationCaptureSettingsState(
                isStatusLoaded = true,
                isLoading = false,
                banks =
                    listOf(
                        BankSummary("a", "Test Bank", activeRuleCount = 1, highestVersion = 1, hasUserEdits = false),
                    ),
            )
        rule.waitForIdle()
        val rowTop = rule.onNodeWithText("Test Bank", useUnmergedTree = true).getUnclippedBoundsInRoot().top
        // The row pads itself `md` above its title; the card starts there.
        assertEquals("first row top", skeletonRowTop.value, (rowTop - FinoteSpacing().md).value, 0.5f)
    }
}
