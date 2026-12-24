package io.github.toanhp123.finote.ui.transactions

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.sqlite.SQLiteException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeDriftAcknowledgementRepository
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveBalanceDriftUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveUsableAccountsUseCase
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.notification.usecase.DismissInboxBannerUseCase
import io.github.toanhp123.finote.domain.notification.usecase.FakeFailedInboxRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeInboxMarkerRepository
import io.github.toanhp123.finote.domain.notification.usecase.ObserveFailedInboxUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveInboxAlertsUseCase
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransferPairRepository
import io.github.toanhp123.finote.domain.transaction.usecase.ObserveAutoPairedIdsUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.ObserveTransactionListUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.ReconcileBalanceUseCase
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** The route half of the same-key rule: the ViewModel's LoadFailed becomes a snackbar, and its action retries. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TransactionListRouteTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = Clock.fixed(Instant.parse("2026-11-04T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    private val accounts = FakeAccountRepository()
    private val categories = FakeCategoryRepository()
    private val fakeTx = FakeTransactionRepository(activeAccounts = setOf(A))

    private val opened = mutableListOf<String>()
    private val pressed = mutableListOf<String>()

    private fun text(id: Int) = context.getString(id)

    private fun viewModel(): TransactionListViewModel {
        val acks = FakeDriftAcknowledgementRepository()
        val inbox = FakeFailedInboxRepository()
        val markers = FakeInboxMarkerRepository()
        return TransactionListViewModel(
            accountId = null,
            savedStateHandle = SavedStateHandle(),
            observeList = ObserveTransactionListUseCase(fakeTx, accounts, clock),
            observeAccounts = ObserveAccountsUseCase(accounts),
            observeCategories = ObserveCategoriesUseCase(categories),
            observeDrifts =
                ObserveBalanceDriftUseCase(
                    ObserveUsableAccountsUseCase(ObserveAccountsUseCase(accounts)),
                    fakeTx,
                    acks,
                ),
            reconcileBalance = ReconcileBalanceUseCase(fakeTx, acks, FakeTransactionRunner(), clock),
            observeAutoPairedIds = ObserveAutoPairedIdsUseCase(FakeTransferPairRepository(fakeTx)),
            observeInboxAlerts = ObserveInboxAlertsUseCase(ObserveFailedInboxUseCase(inbox), markers),
            observeInbox = ObserveFailedInboxUseCase(inbox),
            dismissInboxBanner = DismissInboxBannerUseCase(markers),
            currentDay = CurrentDay(clock),
            isDebuggable = true,
        )
    }

    private fun spend(
        id: String,
        categoryId: String,
    ) = tx(TransactionType.EXPENSE, 10_000, at = ROW_AT).copy(id = id, categoryId = categoryId)

    @Test
    fun `a reload failure shows the snackbar, its Retry action reloads and fresh rows show`() {
        accounts.stored[A] = testAccount(A)
        categories.stored["food"] = testCategory("food", name = "Food")
        fakeTx.transactionsFlow.value = listOf(spend("t1", "food"))
        val viewModel = viewModel()
        rule.setContent {
            FinoteTheme {
                val snackbarState = rememberFinoteSnackbarState()
                FinoteScaffold(snackbarState = snackbarState) {
                    TransactionListRoute(
                        viewModel = viewModel,
                        snackbarState = snackbarState,
                        onOpenSetup = {},
                        onOpenDetail = { id -> opened += id },
                        rowActions = TransactionRowActions(onOpenMenu = { id, _ -> pressed += id }),
                        onOpenInbox = {},
                        onOpenSearch = {},
                        onAddTransaction = {},
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Food").assertIsDisplayed()
        // The route passes a tap and a long press on to the host.
        rule.onNodeWithText("Food").performClick()
        rule.onNodeWithText("Food").performTouchInput { longClick() }
        rule.waitForIdle()
        assertEquals(listOf("t1"), opened)
        assertEquals(listOf("t1"), pressed)

        accounts.observeFailure = StorageException(SQLiteException("disk"))
        accounts.notifyChanged()
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.action_retry)).assertIsDisplayed()
        // The rows stay under the snackbar.
        rule.onNodeWithText("Food").assertIsDisplayed()

        accounts.observeFailure = null
        categories.stored["rent"] = testCategory("rent", name = "Rent")
        fakeTx.transactionsFlow.value = listOf(spend("t1", "food"), spend("t2", "rent"))
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Rent").assertIsDisplayed()
        rule.onNodeWithText("Food").assertIsDisplayed()
    }
}
