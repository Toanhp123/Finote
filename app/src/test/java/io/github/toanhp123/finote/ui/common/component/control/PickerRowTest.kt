package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class PickerRowTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `picker row shows its subtitle`() {
        rule.setContent {
            FinoteTheme {
                PickerRow(title = "Cash", isSelected = false, onClick = {}, subtitle = "Wallet")
            }
        }

        rule.onNodeWithText("Cash").assertIsDisplayed()
        rule.onNodeWithText("Wallet").assertIsDisplayed()
    }
}
