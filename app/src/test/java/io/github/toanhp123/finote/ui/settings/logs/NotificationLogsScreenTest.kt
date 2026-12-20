package io.github.toanhp123.finote.ui.settings.logs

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
import io.github.toanhp123.finote.domain.notification.model.NotificationLog
import io.github.toanhp123.finote.domain.notification.model.NotificationStatus
import io.github.toanhp123.finote.domain.notification.testLog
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
class NotificationLogsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(id: Int) = context.getString(id)

    private fun show(
        state: NotificationLogsState,
        onIntent: (NotificationLogsIntent) -> Unit = {},
    ) {
        rule.setContent { FinoteTheme { NotificationLogsScreen(state = state, onIntent = onIntent) } }
    }

    private fun listed(vararg logs: NotificationLog) = NotificationLogsState(isLoading = false, logs = logs.toList())

    @Test
    fun `loading does not say there are no logs`() {
        show(NotificationLogsState(isLoading = true))

        rule.onNodeWithText(text(R.string.logs_empty)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.load_error)).assertDoesNotExist()
    }

    @Test
    fun `a load error shows the error state and not the empty one`() {
        show(NotificationLogsState(isLoading = false, hasError = true))

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.logs_empty)).assertDoesNotExist()
    }

    // D2: the list is drawn by the row list, so the divider between rows comes from it and no screen can forget one.
    @Test
    fun `two logs draw one divider between their rows`() {
        show(listed(testLog(id = "a", packageName = "pkg.a"), testLog(id = "b", packageName = "pkg.b")))

        rule.onAllNodesWithTag("finoteListDivider").assertCountEquals(1)
    }

    @Test
    fun `one log draws no divider`() {
        show(listed(testLog(id = "a", packageName = "pkg.a")))

        rule.onAllNodesWithTag("finoteListDivider").assertCountEquals(0)
    }

    @Test
    fun `a row shows the bank name, the status line, the failure reason and the text`() {
        val log =
            testLog(
                id = "a",
                packageName = "pkg.a",
                status = NotificationStatus.FAILED,
                failureReason = "synthetic reason",
                content = "synthetic content",
            )
        show(listed(log).copy(bankNames = mapOf("pkg.a" to "Test Bank")))

        rule.onNodeWithText("Test Bank").assertIsDisplayed()
        rule.onNodeWithText("FAILED", substring = true).assertIsDisplayed()
        rule.onNodeWithText("synthetic reason", substring = true).assertIsDisplayed()
        rule.onNodeWithText("synthetic content", substring = true).assertIsDisplayed()
    }

    @Test
    fun `tapping a row opens its log`() {
        val intents = mutableListOf<NotificationLogsIntent>()
        show(listed(testLog(id = "a", packageName = "pkg.a")), intents::add)

        rule.onNodeWithText("pkg.a").performClick()

        assertEquals(listOf<NotificationLogsIntent>(NotificationLogsIntent.LogClicked("a")), intents)
    }
}
