package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class FinoteErrorStateTest {
    @get:Rule
    val rule = createComposeRule()

    private fun text(id: Int): String =
        ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    @Test
    fun `error state shows the message`() {
        rule.setContent { FinoteTheme { FinoteErrorState(onRetry = {}) } }

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
    }

    @Test
    fun `error state calls retry`() {
        var retries = 0
        rule.setContent { FinoteTheme { FinoteErrorState(onRetry = { retries++ }) } }

        rule.onNodeWithText(text(R.string.action_retry)).performClick()

        assertEquals(1, retries)
    }
}
