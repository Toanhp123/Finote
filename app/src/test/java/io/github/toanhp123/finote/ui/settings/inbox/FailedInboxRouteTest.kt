package io.github.toanhp123.finote.ui.settings.inbox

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
import io.github.toanhp123.finote.domain.notification.model.FailedInboxItem
import io.github.toanhp123.finote.domain.notification.usecase.DeleteAdKeywordUseCase
import io.github.toanhp123.finote.domain.notification.usecase.DismissInboxItemUseCase
import io.github.toanhp123.finote.domain.notification.usecase.FakeFailedInboxRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeInboxMarkerRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeNotificationCaptureRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeParserRuleRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeSettleScheduler
import io.github.toanhp123.finote.domain.notification.usecase.FakeUserKeywordRepository
import io.github.toanhp123.finote.domain.notification.usecase.LearnAdKeywordUseCase
import io.github.toanhp123.finote.domain.notification.usecase.MarkInboxSeenUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveAdKeywordsUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveFailedInboxUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveParserRulesUseCase
import io.github.toanhp123.finote.domain.notification.usecase.PreviewAdKeywordUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ReparseFailedLogsUseCase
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
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** The route half of the load states: the error state's Retry, and LoadFailed as a snackbar whose action retries. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class FailedInboxRouteTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val inbox = FakeFailedInboxRepository()
    private val keywordRepo = FakeUserKeywordRepository()

    private fun item(id: String) =
        FailedInboxItem(
            id = id,
            logIds = listOf(id),
            packageName = "com.test.bank",
            title = "Sample alert $id",
            content = "",
            postTime = 1_000L,
            receivedAt = 1_000L,
            reason = "no_rule_matched",
            parsed = null,
            isHidden = false,
            isKeywordHidden = false,
        )

    init {
        inbox.items.value = listOf(item("a"))
    }

    private fun failStorage() {
        inbox.observeFailure = StorageException(IllegalStateException("disk"))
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
            FailedInboxViewModel(
                ObserveFailedInboxUseCase(inbox),
                ObserveParserRulesUseCase(FakeParserRuleRepository()),
                ObserveAdKeywordsUseCase(keywordRepo),
                MarkInboxSeenUseCase(FakeInboxMarkerRepository()),
                DismissInboxItemUseCase(inbox),
                DeleteAdKeywordUseCase(keywordRepo, FakeTransactionRunner(), reparse),
                PreviewAdKeywordUseCase(keywordRepo),
                LearnAdKeywordUseCase(keywordRepo, FakeTransactionRunner(), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)),
                isDebuggable = true,
            )
        rule.setContent {
            val provided = if (owner == null) emptyArray() else arrayOf(LocalLifecycleOwner provides owner)
            CompositionLocalProvider(*provided) {
                FinoteTheme {
                    val snackbarState = rememberFinoteSnackbarState()
                    FinoteScaffold(snackbarState = snackbarState) {
                        FailedInboxRoute(viewModel, snackbarState, onOpenBooking = {}, onClose = {})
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

        inbox.observeFailure = null
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Sample alert a").assertIsDisplayed()
    }

    @Test
    fun `a reload failure shows the snackbar, its Retry action reloads and fresh data shows`() {
        show()
        rule.onNodeWithText("Sample alert a").assertIsDisplayed()

        failStorage()
        inbox.items.value = listOf(item("a"), item("b"))
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        // The data stays under the snackbar.
        rule.onNodeWithText("Sample alert a").assertIsDisplayed()
        rule.onNodeWithText("Sample alert b").assertDoesNotExist()

        inbox.observeFailure = null
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Sample alert b").assertIsDisplayed()
        rule.onNodeWithText("Sample alert a").assertIsDisplayed()
    }

    @Test
    fun `coming back to the screen after an unused LoadFailed reloads the list`() {
        val owner = SteppedLifecycleOwner()
        owner.state = Lifecycle.State.RESUMED
        show(owner)
        rule.onNodeWithText("Sample alert a").assertIsDisplayed()

        failStorage()
        inbox.items.value = listOf(item("a"), item("b"))
        rule.waitForIdle()
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()

        // A page over the screen: the user presses no Retry, and the data changes while the screen is away.
        rule.runOnUiThread { owner.state = Lifecycle.State.STARTED }
        inbox.observeFailure = null
        rule.waitForIdle()
        rule.onNodeWithText("Sample alert b").assertDoesNotExist()
        rule.runOnUiThread { owner.state = Lifecycle.State.RESUMED }
        rule.waitForIdle()

        rule.onNodeWithText("Sample alert b").assertIsDisplayed()
    }
}
