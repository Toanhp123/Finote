package io.github.toanhp123.finote.ui.settings.accountedit

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.SKELETON_TAG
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
class AccountEditScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(id: Int) = context.getString(id)

    private val intents = mutableListOf<AccountEditIntent>()

    private fun show(state: AccountEditState) {
        rule.setContent {
            FinoteTheme { AccountEditScreen(state = state, onIntent = { intents += it }, onBack = {}) }
        }
    }

    @Test
    fun `a load error shows the error state with the top bar, and no form or Save`() {
        show(AccountEditState(hasError = true))

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        // The top bar stays so Back works; the title is the edit one because nothing is known to be a create.
        rule.onNodeWithText(text(R.string.account_edit_title_edit)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.account_edit_name)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.cash_entry_save)).assertDoesNotExist()
    }

    @Test
    fun `Retry in the error state sends RetryClicked`() {
        show(AccountEditState(hasError = true))

        rule.onNodeWithText(text(R.string.action_retry)).performClick()

        assertEquals(listOf<AccountEditIntent>(AccountEditIntent.RetryClicked), intents)
    }

    @Test
    fun `loading shows field skeleton blocks and no footer`() {
        show(AccountEditState())

        // The top bar stays; one block stands for each field; Save and the error state are absent.
        rule.onNodeWithText(text(R.string.account_edit_title_edit)).assertIsDisplayed()
        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(FIELD_BLOCKS)
        rule.onNodeWithText(text(R.string.cash_entry_save)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.load_error)).assertDoesNotExist()
    }

    private companion object {
        const val FIELD_BLOCKS = 4
    }
}
