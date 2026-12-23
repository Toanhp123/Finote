package io.github.toanhp123.finote.ui.settings.accounts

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
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.DismissMergeSuggestionUseCase
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountMergeRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeMergeDismissalRepository
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveBankAppsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveMergeSuggestionsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ReorderAccountsUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.notification.usecase.FakeParserRuleRepository
import io.github.toanhp123.finote.ui.common.SteppedLifecycleOwner
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** The route half of the load states: the error state's Retry, and LoadFailed as a snackbar whose action retries. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class AccountsSettingsRouteTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val accounts = FakeAccountRepository()

    private fun text(id: Int) = context.getString(id)

    private fun wallet(id: String): Account = testAccount(id = id, name = "Wallet $id").copy(bankPackageName = null)

    private fun show(owner: LifecycleOwner? = null) {
        val dismissals = FakeMergeDismissalRepository()
        val viewModel =
            AccountsSettingsViewModel(
                ObserveAccountsUseCase(accounts),
                ObserveBankAppsUseCase(FakeParserRuleRepository()),
                ObserveMergeSuggestionsUseCase(accounts, FakeAccountMergeRepository(), dismissals),
                DismissMergeSuggestionUseCase(dismissals),
                ReorderAccountsUseCase(accounts, FakeTransactionRunner(), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)),
                CurrentDay(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)),
                isDebuggable = true,
            )
        rule.setContent {
            val provided = if (owner == null) emptyArray() else arrayOf(LocalLifecycleOwner provides owner)
            CompositionLocalProvider(*provided) {
                FinoteTheme {
                    val snackbarState = rememberFinoteSnackbarState()
                    FinoteScaffold(snackbarState = snackbarState) {
                        AccountsSettingsRoute(viewModel, snackbarState, onOpenAccount = {}, onClose = {})
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `a first-load failure shows the error state and its Retry shows the accounts`() {
        accounts.stored["a"] = wallet("a")
        accounts.observeFailure = StorageException(IllegalStateException("disk"))
        show()
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()

        accounts.observeFailure = null
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Wallet a").assertIsDisplayed()
    }

    @Test
    fun `a reload failure shows the snackbar, its Retry action reloads and fresh accounts show`() {
        accounts.stored["a"] = wallet("a")
        show()
        rule.onNodeWithText("Wallet a").assertIsDisplayed()

        accounts.observeFailure = StorageException(IllegalStateException("disk"))
        accounts.notifyChanged()
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        // The list stays under the snackbar.
        rule.onNodeWithText("Wallet a").assertIsDisplayed()

        accounts.observeFailure = null
        accounts.stored["b"] = wallet("b")
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Wallet b").assertIsDisplayed()
        rule.onNodeWithText("Wallet a").assertIsDisplayed()
    }

    @Test
    fun `coming back to the screen after an unused LoadFailed reloads the accounts`() {
        accounts.stored["a"] = wallet("a")
        val owner = SteppedLifecycleOwner()
        owner.state = Lifecycle.State.RESUMED
        show(owner)
        rule.onNodeWithText("Wallet a").assertIsDisplayed()

        accounts.observeFailure = StorageException(IllegalStateException("disk"))
        accounts.notifyChanged()
        rule.waitForIdle()
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()

        // A page over the screen: the user presses no Retry, and the data changes while the screen is away.
        rule.runOnUiThread { owner.state = Lifecycle.State.STARTED }
        accounts.observeFailure = null
        accounts.stored["b"] = wallet("b")
        rule.waitForIdle()
        rule.onNodeWithText("Wallet b").assertDoesNotExist()
        rule.runOnUiThread { owner.state = Lifecycle.State.RESUMED }
        rule.waitForIdle()

        rule.onNodeWithText("Wallet b").assertIsDisplayed()
    }
}
