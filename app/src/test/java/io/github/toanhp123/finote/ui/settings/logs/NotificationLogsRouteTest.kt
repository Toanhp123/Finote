package io.github.toanhp123.finote.ui.settings.logs

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.notification.testLog
import io.github.toanhp123.finote.domain.notification.usecase.FakeNotificationCaptureRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeParserRuleRepository
import io.github.toanhp123.finote.domain.notification.usecase.ObserveNotificationLogsUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveParserRulesUseCase
import io.github.toanhp123.finote.ui.common.SteppedLifecycleOwner
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The route half of the load states: the error state's Retry, and LoadFailed as a snackbar whose action retries. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class NotificationLogsRouteTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val captureRepo = FakeNotificationCaptureRepository()

    init {
        captureRepo.recentLogs.value = listOf(testLog(id = "a", packageName = "pkg.a"))
    }

    private fun failStorage() {
        captureRepo.observeFailure = StorageException(IllegalStateException("disk"))
    }

    private fun text(id: Int) = context.getString(id)

    private fun show(owner: LifecycleOwner? = null) {
        val viewModel =
            NotificationLogsViewModel(
                ObserveNotificationLogsUseCase(captureRepo),
                ObserveParserRulesUseCase(FakeParserRuleRepository()),
                isDebuggable = true,
            )
        rule.setContent {
            val provided = if (owner == null) emptyArray() else arrayOf(LocalLifecycleOwner provides owner)
            CompositionLocalProvider(*provided) {
                FinoteTheme {
                    val snackbarState = rememberFinoteSnackbarState()
                    FinoteScaffold(snackbarState = snackbarState) {
                        NotificationLogsRoute(viewModel, snackbarState, onClose = {})
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `a first-load failure shows the error state and its Retry shows the list`() {
        failStorage()
        show()
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()

        captureRepo.observeFailure = null
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("pkg.a").assertIsDisplayed()
    }

    @Test
    fun `a reload failure shows the snackbar, its Retry action reloads and fresh data shows`() {
        show()
        rule.onNodeWithText("pkg.a").assertIsDisplayed()

        failStorage()
        captureRepo.recentLogs.value =
            listOf(testLog(id = "a", packageName = "pkg.a"), testLog(id = "b", packageName = "pkg.b"))
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        // The data stays under the snackbar.
        rule.onNodeWithText("pkg.a").assertIsDisplayed()
        rule.onNodeWithText("pkg.b").assertDoesNotExist()

        captureRepo.observeFailure = null
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("pkg.b").assertIsDisplayed()
        rule.onNodeWithText("pkg.a").assertIsDisplayed()
    }

    @Test
    fun `coming back to the screen after an unused LoadFailed reloads the list`() {
        val owner = SteppedLifecycleOwner()
        owner.state = Lifecycle.State.RESUMED
        show(owner)
        rule.onNodeWithText("pkg.a").assertIsDisplayed()

        failStorage()
        captureRepo.recentLogs.value =
            listOf(testLog(id = "a", packageName = "pkg.a"), testLog(id = "b", packageName = "pkg.b"))
        rule.waitForIdle()
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()

        // A page over the screen: the user presses no Retry, and the data changes while the screen is away.
        rule.runOnUiThread { owner.state = Lifecycle.State.STARTED }
        captureRepo.observeFailure = null
        rule.waitForIdle()
        rule.onNodeWithText("pkg.b").assertDoesNotExist()
        rule.runOnUiThread { owner.state = Lifecycle.State.RESUMED }
        rule.waitForIdle()

        rule.onNodeWithText("pkg.b").assertIsDisplayed()
    }
}
