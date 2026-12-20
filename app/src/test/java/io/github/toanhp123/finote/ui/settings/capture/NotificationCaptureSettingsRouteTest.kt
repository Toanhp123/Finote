package io.github.toanhp123.finote.ui.settings.capture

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
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.notification.testRule
import io.github.toanhp123.finote.domain.notification.usecase.CheckRulesNowUseCase
import io.github.toanhp123.finote.domain.notification.usecase.DeleteAdKeywordUseCase
import io.github.toanhp123.finote.domain.notification.usecase.FakeNotificationCaptureRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeParserRuleRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeRuleUpdateScheduler
import io.github.toanhp123.finote.domain.notification.usecase.FakeRuleUpdateSettingsRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeSettleScheduler
import io.github.toanhp123.finote.domain.notification.usecase.FakeUserKeywordRepository
import io.github.toanhp123.finote.domain.notification.usecase.ObserveAdKeywordsUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveParserRulesUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveRuleCheckingUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveRuleUpdateStatusUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ReparseFailedLogsUseCase
import io.github.toanhp123.finote.domain.notification.usecase.SetRuleAutoUpdateUseCase
import io.github.toanhp123.finote.ui.common.SteppedLifecycleOwner
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The route half of the load states: the error state's Retry, and LoadFailed as a snackbar whose action retries. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class NotificationCaptureSettingsRouteTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val settings = FakeRuleUpdateSettingsRepository()
    private val rules = FakeParserRuleRepository()
    private val scheduler = FakeRuleUpdateScheduler()
    private val keywordRepo = FakeUserKeywordRepository()

    private fun rule(bankName: String) = testRule(id = bankName, packageName = bankName, bankName = bankName)

    init {
        rules.stored.value = listOf(rule("Bank A"))
    }

    private fun failStorage() {
        rules.observeFailure = StorageException(IllegalStateException("disk"))
    }

    private fun text(id: Int) = context.getString(id)

    private fun show(owner: LifecycleOwner? = null) {
        val reparse =
            ReparseFailedLogsUseCase(
                FakeNotificationCaptureRepository(),
                UnconfinedTestDispatcher(),
                FakeSettleScheduler(),
            )
        val viewModel =
            NotificationCaptureSettingsViewModel(
                ObserveRuleUpdateStatusUseCase(settings),
                ObserveParserRulesUseCase(rules),
                ObserveRuleCheckingUseCase(scheduler),
                ObserveAdKeywordsUseCase(keywordRepo),
                CheckRulesNowUseCase(scheduler),
                SetRuleAutoUpdateUseCase(settings, scheduler),
                DeleteAdKeywordUseCase(keywordRepo, FakeTransactionRunner(), reparse),
                isDebuggable = true,
            )
        rule.setContent {
            val provided = if (owner == null) emptyArray() else arrayOf(LocalLifecycleOwner provides owner)
            CompositionLocalProvider(*provided) {
                FinoteTheme {
                    val snackbarState = rememberFinoteSnackbarState()
                    FinoteScaffold(snackbarState = snackbarState) {
                        NotificationCaptureSettingsRoute(viewModel, snackbarState, onClose = {})
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `a first-load failure shows the error state and its Retry shows the settings`() {
        failStorage()
        show()
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()

        rules.observeFailure = null
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Bank A").assertIsDisplayed()
    }

    @Test
    fun `a reload failure shows the snackbar, its Retry action reloads and fresh data shows`() {
        show()
        rule.onNodeWithText("Bank A").assertIsDisplayed()

        failStorage()
        rules.stored.value = listOf(rule("Bank A"), rule("Bank B"))
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        // The data stays under the snackbar.
        rule.onNodeWithText("Bank A").assertIsDisplayed()
        rule.onNodeWithText("Bank B").assertDoesNotExist()

        rules.observeFailure = null
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Bank B").assertIsDisplayed()
        rule.onNodeWithText("Bank A").assertIsDisplayed()
    }

    @Test
    fun `coming back to the screen after an unused LoadFailed reloads the settings`() {
        val owner = SteppedLifecycleOwner()
        owner.state = Lifecycle.State.RESUMED
        show(owner)
        rule.onNodeWithText("Bank A").assertIsDisplayed()

        failStorage()
        rules.stored.value = listOf(rule("Bank A"), rule("Bank B"))
        rule.waitForIdle()
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()

        // A page over the screen: the user presses no Retry, and the data changes while the screen is away.
        rule.runOnUiThread { owner.state = Lifecycle.State.STARTED }
        rules.observeFailure = null
        rule.waitForIdle()
        rule.onNodeWithText("Bank B").assertDoesNotExist()
        rule.runOnUiThread { owner.state = Lifecycle.State.RESUMED }
        rule.waitForIdle()

        rule.onNodeWithText("Bank B").assertIsDisplayed()
    }
}
