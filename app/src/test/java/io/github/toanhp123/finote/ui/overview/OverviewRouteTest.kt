package io.github.toanhp123.finote.ui.overview

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.ui.common.SteppedLifecycleOwner
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException
import java.time.Instant

private const val SETTLE_ROUNDS = 3

/** The load-error snackbar of a ViewModel that outlives its screen, as Overview's does at the bottom of the stack. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class OverviewRouteTest : OverviewViewModelTestBase() {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val owner = SteppedLifecycleOwner()
    private var isOnScreen by mutableStateOf(true)

    private fun show() {
        val viewModel = viewModel()
        owner.state = Lifecycle.State.RESUMED
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                FinoteTheme {
                    val snackbarState = rememberFinoteSnackbarState()
                    FinoteScaffold(snackbarState = snackbarState) {
                        if (isOnScreen) {
                            OverviewRoute(
                                viewModel = viewModel,
                                snackbarState = snackbarState,
                                onOpenReport = { _, _ -> },
                                onOpenNetWorth = {},
                                onAddTransaction = {},
                                onOpenSetup = {},
                                onOpenBudgetEditor = {},
                                onOpenTransaction = {},
                                rowActions = TransactionRowActions(),
                                onOpenTransactionsTab = {},
                                onOpenRecurring = {},
                                onOpenAccount = {},
                                onOpenAccounts = {},
                            )
                        }
                    }
                }
            }
        }
        settle()
    }

    // The ViewModel runs on the test Main dispatcher, the composition on the rule's clock: each feeds the other.
    private fun settle() {
        repeat(SETTLE_ROUNDS) {
            mainRule.dispatcher.scheduler.advanceUntilIdle()
            rule.waitForIdle()
        }
    }

    private fun move(to: Lifecycle.State) {
        rule.runOnUiThread { owner.state = to }
        settle()
    }

    private fun putOnScreen(value: Boolean) {
        rule.runOnIdle { isOnScreen = value }
        settle()
    }

    // The day rolls on inside the same month, so the month on screen is read again and storage fails.
    private fun failReload() {
        transactions.failObserve = StorageException(IOException("disk"))
        clock.now = Instant.parse("2026-11-16T05:00:00Z")
        currentDay.refresh()
        settle()
    }

    private fun assertSnackbars(count: Int) {
        rule.onAllNodesWithText(context.getString(R.string.load_error)).assertCountEquals(count)
    }

    @Test
    fun `a LoadFailed that waited while the screen was away is not shown after a good reload`() {
        show()
        putOnScreen(false)
        failReload()
        transactions.failObserve = null

        putOnScreen(true)

        assertSnackbars(0)
    }

    @Test
    fun `a LoadFailed read before the screen is resumed is not shown after a good reload`() {
        show()
        putOnScreen(false)
        failReload()
        transactions.failObserve = null
        move(Lifecycle.State.STARTED)

        putOnScreen(true)
        assertSnackbars(0)
        move(Lifecycle.State.RESUMED)

        assertSnackbars(0)
    }

    @Test
    fun `leaving the screen takes the snackbar away`() {
        show()
        failReload()
        assertSnackbars(1)

        move(Lifecycle.State.STARTED)

        assertSnackbars(0)
    }

    @Test
    fun `a reload that fails again on return shows one snackbar`() {
        show()
        failReload()
        move(Lifecycle.State.STARTED)

        move(Lifecycle.State.RESUMED)
        assertSnackbars(1)

        transactions.failObserve = null
        rule.onNodeWithText(context.getString(R.string.action_retry)).performClick()
        settle()

        assertSnackbars(0)
    }
}
