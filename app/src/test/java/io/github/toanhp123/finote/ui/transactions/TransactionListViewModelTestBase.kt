package io.github.toanhp123.finote.ui.transactions

import androidx.lifecycle.SavedStateHandle
import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.B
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
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.notification.model.FailedInboxItem
import io.github.toanhp123.finote.domain.notification.usecase.DismissInboxBannerUseCase
import io.github.toanhp123.finote.domain.notification.usecase.FakeFailedInboxRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeInboxMarkerRepository
import io.github.toanhp123.finote.domain.notification.usecase.ObserveFailedInboxUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveInboxAlertsUseCase
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.DeleteTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransferPairRepository
import io.github.toanhp123.finote.domain.transaction.usecase.ObserveAutoPairedIdsUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.ObserveTransactionListUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.ReconcileBalanceUseCase
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import org.junit.Rule
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

internal const val ROW_AT = 1_793_000_000_000L // 2026-10-26, inside the validator's range for the test clock

/** The setup the Transactions ViewModel tests share: a clock the test moves, the fake stores and a seed. */
@OptIn(ExperimentalCoroutinesApi::class)
open class TransactionListViewModelTestBase {
    @get:Rule
    val mainRule = MainDispatcherRule()

    protected val clock = MutableClock(Instant.parse("2026-11-04T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    protected val accounts = FakeAccountRepository()
    protected val categories = FakeCategoryRepository()
    protected val fakeTx = FakeTransactionRepository(activeAccounts = setOf(A))
    protected val inbox = FakeFailedInboxRepository()
    private val acks = FakeDriftAcknowledgementRepository()
    private val markers = FakeInboxMarkerRepository()

    protected fun seed() {
        accounts.stored[A] = testAccount(A)
        accounts.stored[B] = testAccount(B).copy(isArchived = true)
        categories.stored["cat-1"] = testCategory("cat-1")
    }

    protected fun viewModel(handle: SavedStateHandle = SavedStateHandle()) =
        TransactionListViewModel(
            savedStateHandle = handle,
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
            deleteTransaction = DeleteTransactionUseCase(fakeTx, FakeTransactionRunner(), clock),
            observeAutoPairedIds = ObserveAutoPairedIdsUseCase(FakeTransferPairRepository(fakeTx)),
            observeInboxAlerts = ObserveInboxAlertsUseCase(ObserveFailedInboxUseCase(inbox), markers),
            observeInbox = ObserveFailedInboxUseCase(inbox),
            dismissInboxBanner = DismissInboxBannerUseCase(markers),
            clock = clock,
            isDebuggable = true,
        )

    protected fun TestScope.open(handle: SavedStateHandle = SavedStateHandle()) =
        viewModel(handle).also { runCurrent() }

    protected fun inboxItem(
        id: String,
        isHidden: Boolean = false,
    ) = FailedInboxItem(
        id = id,
        logIds = listOf(id),
        packageName = "pkg",
        title = "t",
        content = "c",
        postTime = 1L,
        receivedAt = 1L,
        reason = "no_rule_matched",
        parsed = null,
        isHidden = isHidden,
        isKeywordHidden = false,
    )

    protected fun row(
        id: String,
        type: TransactionType = TransactionType.EXPENSE,
        status: ReimbursementStatus = ReimbursementStatus.NONE,
    ): Transaction =
        tx(type, 10_000, at = ROW_AT)
            .copy(id = id, reimbursementStatus = status, isExcludedFromAnalytics = status != ReimbursementStatus.NONE)

    protected fun store(vararg rows: Transaction) {
        rows.forEach { fakeTx.stored[it.id] = it }
        fakeTx.transactionsFlow.value = rows.toList()
    }
}

class MutableClock(
    var now: Instant,
    private val zone: ZoneId,
) : Clock() {
    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)

    override fun instant(): Instant = now
}
