package io.github.toanhp123.finote.ui.common.component.overlay

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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
    }

    @Test
    fun `hidden dialog does not take back`() {
        show(dialog = false)

        pressBack()

        assertEquals(0, dialogDismissCount)
        assertEquals(1, screenBackCount)
    }
}
