package io.github.toanhp123.finote.ui.common.component.overlay

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class FinoteDialogTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var isDialogVisible by mutableStateOf(true)
    private var isSheetVisible by mutableStateOf(false)
    private var dialogDismissCount by mutableIntStateOf(0)
    private var sheetDismissCount by mutableIntStateOf(0)
    private var screenBackCount by mutableIntStateOf(0)

    private fun show(
        dialog: Boolean,
        sheet: Boolean = false,
    ) {
        isDialogVisible = dialog
        isSheetVisible = sheet
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    Box {
                        BackHandler(enabled = true) { screenBackCount++ }
                        // The sheet comes first: the dialog opens over it and must win Back.
                        FinoteBottomSheet(
                            isVisible = isSheetVisible,
                            onDismiss = {
                                sheetDismissCount++
                                isSheetVisible = false
                            },
                        ) { Text("Sheet") }
                        FinoteDialog(
                            isVisible = isDialogVisible,
                            title = "Dialog",
                            confirmText = "OK",
                            onConfirm = {},
                            onDismiss = {
                                dialogDismissCount++
                                isDialogVisible = false
                            },
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    // Predictive back reaches the app through the dispatcher, not as a key event, so the test calls it directly.
    private fun pressBack() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    // Stops the clock a few frames into the exit animation. The paused clock needs the snapshot applied by hand.
    private fun pauseMidExit(hide: () -> Unit) {
        rule.mainClock.autoAdvance = false
        hide()
        Snapshot.sendApplyNotifications()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
    }

    // No waitForIdle: the clock stays paused mid-exit.
    private fun pressBackNow() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    private fun advanceFrames(count: Int) {
        Snapshot.sendApplyNotifications()
        repeat(count) { rule.mainClock.advanceTimeByFrame() }
    }

    @Test
    fun `back closes the dialog`() {
        show(dialog = true)

        pressBack()

        assertEquals(1, dialogDismissCount)
        assertEquals(0, screenBackCount)
    }

    @Test
    fun `back over a sheet closes only the dialog`() {
        show(dialog = true, sheet = true)

        pressBack()

        assertEquals(1, dialogDismissCount)
        assertEquals(0, sheetDismissCount)
        assertEquals(0, screenBackCount)
    }

    @Test
    fun `back with only a sheet closes the sheet`() {
        show(dialog = false, sheet = true)

        pressBack()

        assertEquals(1, sheetDismissCount)
        assertEquals(0, dialogDismissCount)
        assertEquals(0, screenBackCount)
    }

    @Test
    fun `hidden dialog does not take back`() {
        show(dialog = false)

        pressBack()

        assertEquals(0, dialogDismissCount)
        assertEquals(1, screenBackCount)
    }

    @Test
    fun `back reaches the screen once the dialog has closed`() {
        show(dialog = true)
        pressBack()
        assertEquals(1, dialogDismissCount)

        pressBack()

        assertEquals(1, dialogDismissCount)
        assertEquals(1, screenBackCount)
    }

    // The exit keeps the dialog composed for a moment; Back then must not fall through to the screen.
    @Test
    fun `back during the close animation is swallowed`() {
        show(dialog = true)
        pauseMidExit { isDialogVisible = false }
        rule.onNodeWithText("Dialog").assertExists()

        pressBackNow()

        assertEquals(0, screenBackCount)
        assertEquals(0, dialogDismissCount)
    }

    @Test
    fun `a sheet opened during the dialog exit takes back`() {
        show(dialog = true)
        rule.mainClock.autoAdvance = false
        isDialogVisible = false
        isSheetVisible = true
        // The sheet is on screen from the 4th frame, as the dialog's exit ends; the two never share a frame.
        advanceFrames(4)
        rule.onNodeWithText("Sheet").assertExists()

        pressBackNow()

        assertEquals(1, sheetDismissCount)
        assertEquals(0, dialogDismissCount)
        assertEquals(0, screenBackCount)
    }

    @Test
    fun `a dialog opened during the sheet exit takes back`() {
        show(dialog = false, sheet = true)
        rule.mainClock.autoAdvance = false
        isSheetVisible = false
        isDialogVisible = true
        // The sheet's slow exit is still on screen when the dialog appears (6th frame).
        advanceFrames(8)
        rule.onNodeWithText("Sheet").assertExists()
        rule.onNodeWithText("Dialog").assertExists()

        pressBackNow()

        assertEquals(1, dialogDismissCount)
        assertEquals(0, sheetDismissCount)
        assertEquals(0, screenBackCount)
    }

    @Test
    fun `scrim tap closes the dialog`() {
        show(dialog = true)

        rule.onRoot().performTouchInput { click(Offset(2f, 2f)) }
        rule.waitForIdle()

        assertEquals(1, dialogDismissCount)
    }

    @Test
    fun `scrim tap during the close animation does not dismiss again`() {
        show(dialog = true)
        pauseMidExit { isDialogVisible = false }
        rule.onNodeWithText("Dialog").assertExists()

        rule.onRoot().performTouchInput { click(Offset(2f, 2f)) }

        assertEquals(0, dialogDismissCount)
    }
}
