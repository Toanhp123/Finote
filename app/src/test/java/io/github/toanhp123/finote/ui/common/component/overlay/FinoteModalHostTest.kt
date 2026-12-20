package io.github.toanhp123.finote.ui.common.component.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class FinoteModalHostTest {
    @get:Rule
    val rule = createComposeRule()

    private var isDialogVisible by mutableStateOf(false)
    private var isSheetVisible by mutableStateOf(false)

    private fun show(
        dialog: Boolean = false,
        sheet: Boolean = false,
    ) {
        isDialogVisible = dialog
        isSheetVisible = sheet
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    Box {
                        Text("Behind")
                        FinoteDialog(
                            isVisible = isDialogVisible,
                            title = "Dialog",
                            confirmText = "OK",
                            onConfirm = {},
                            onDismiss = { isDialogVisible = false },
                        )
                        FinoteBottomSheet(isVisible = isSheetVisible, onDismiss = { isSheetVisible = false }) {
                            Text("Sheet")
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private val hidden = SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility)
    private val notHidden = SemanticsMatcher.keyNotDefined(SemanticsProperties.HideFromAccessibility)

    private fun assertContentHidden(isHidden: Boolean) =
        rule
            .onNodeWithTag(MODAL_HOST_CONTENT_TAG, useUnmergedTree = true)
            .assert(if (isHidden) hidden else notHidden)

    @Test
    fun `dialog draws in the main window`() {
        show(dialog = true)

        rule.onNode(isDialog()).assertExists()
        assertEquals(1, rule.onAllNodes(isRoot()).fetchSemanticsNodes().size)
    }

    @Test
    fun `sheet draws in the main window`() {
        show(sheet = true)

        rule.onNode(isDialog()).assertExists()
        assertEquals(1, rule.onAllNodes(isRoot()).fetchSemanticsNodes().size)
    }

    @Test
    fun `content behind an open dialog is hidden from accessibility`() {
        show(dialog = true)

        assertContentHidden(true)
    }

    @Test
    fun `content stays hidden until the exit ends`() {
        show(dialog = true)
        rule.mainClock.autoAdvance = false

        isDialogVisible = false
        rule.mainClock.advanceTimeByFrame()
        assertContentHidden(true)

        rule.mainClock.advanceTimeBy(1000)
        assertContentHidden(false)
    }

    @Test
    fun `closing a dialog over a sheet keeps content hidden`() {
        show(dialog = true, sheet = true)

        isDialogVisible = false
        rule.waitForIdle()
        assertContentHidden(true)

        isSheetVisible = false
        rule.waitForIdle()
        assertContentHidden(false)
    }

    @Test
    fun `a sheet opened during the dialog exit keeps content hidden until both are gone`() {
        show(dialog = true)
        rule.mainClock.autoAdvance = false
        isDialogVisible = false
        Snapshot.sendApplyNotifications()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        isSheetVisible = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(1000)
        assertContentHidden(true)
        rule.onNodeWithText("Sheet").assertExists()
        rule.onNodeWithText("Dialog").assertDoesNotExist()

        rule.mainClock.autoAdvance = true
        isSheetVisible = false
        rule.waitForIdle()

        assertContentHidden(false)
        rule.onNodeWithText("Sheet").assertDoesNotExist()
    }

    @Test
    fun `content is readable again after a dismiss during enter`() {
        show()

        isDialogVisible = true
        isDialogVisible = false
        rule.waitForIdle()

        assertContentHidden(false)
        rule.onNode(isDialog()).assertDoesNotExist()
    }
}
