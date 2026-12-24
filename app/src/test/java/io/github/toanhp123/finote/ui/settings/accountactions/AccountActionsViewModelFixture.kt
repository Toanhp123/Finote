package io.github.toanhp123.finote.ui.settings.accountactions

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountIdentifier
import io.github.toanhp123.finote.domain.account.repository.AccountMergeRepository
import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.ArchiveAccountUseCase
import io.github.toanhp123.finote.domain.account.usecase.CountMergeMovesUseCase
import io.github.toanhp123.finote.domain.account.usecase.CountTrashableTransactionsUseCase
import io.github.toanhp123.finote.domain.account.usecase.DeleteAccountUseCase
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountMergeRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeDriftAcknowledgementRepository
import io.github.toanhp123.finote.domain.account.usecase.GetMergeDroppedStartUseCase
import io.github.toanhp123.finote.domain.account.usecase.MergeAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountIdentifiersUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveBankAppsUseCase
import io.github.toanhp123.finote.domain.account.usecase.SetAccountIgnoredUseCase
import io.github.toanhp123.finote.domain.account.usecase.SetPrimaryAccountUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.notification.usecase.FakeParserRuleRepository
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.ReconcileBalanceUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import java.time.Clock
import java.time.Instant

internal fun storageFailure() = StorageException(IllegalStateException("disk"))

/** The fake, plus reads a test can hold back and failures the fake has no switch for. */
internal class ActionsAccountRepository(
    val fake: FakeAccountRepository = FakeAccountRepository(),
) : AccountRepository by fake {
    /** Each gate holds back one call, in call order. */
    val liveCountGates = ArrayDeque<CompletableDeferred<Unit>>()
    val trashableGates = ArrayDeque<CompletableDeferred<Unit>>()
    val unreadableIdentifiers = mutableSetOf<String>()
    var isWriteFailing = false

    /** Holds a delete back, so a test can act while it runs. */
    var deleteGate: CompletableDeferred<Unit>? = null

    /** The write of an archive works, and every read of the accounts after it fails. */
    var shouldFailReadsAfterArchive = false

    override suspend fun getLiveTransactionCount(id: String): Int {
        liveCountGates.removeFirstOrNull()?.await()
        return fake.getLiveTransactionCount(id)
    }

    override suspend fun getTrashableTransactionCount(id: String): Int {
        trashableGates.removeFirstOrNull()?.await()
        return fake.getTrashableTransactionCount(id)
    }

    override suspend fun setArchived(
        id: String,
        archived: Boolean,
        updatedAt: Long,
    ) {
        if (isWriteFailing) throw storageFailure()
        fake.setArchived(id, archived, updatedAt)
        if (shouldFailReadsAfterArchive) fake.observeFailure = storageFailure()
    }

    override suspend fun softDelete(
        id: String,
        deletedAt: Long,
    ) {
        if (isWriteFailing) throw storageFailure()
        deleteGate?.await()
        fake.softDelete(id, deletedAt)
    }

    override fun observeIdentifiers(accountId: String): Flow<List<AccountIdentifier>> =
        if (accountId in unreadableIdentifiers) {
            flow { throw storageFailure() }
        } else {
            fake.observeIdentifiers(accountId)
        }
}

/** The fake, plus a reconcile a test can hold back. */
internal class ActionsTransactionRepository(
    val fake: FakeTransactionRepository = FakeTransactionRepository(activeAccounts = setOf("a")),
) : TransactionRepository by fake {
    var reconcileGate: CompletableDeferred<Unit>? = null

    override suspend fun reconcile(
        id: String,
        accountId: String,
        actualBalance: Long,
        now: Long,
    ): Transaction? {
        reconcileGate?.await()
        return fake.reconcile(id, accountId, actualBalance, now)
    }
}

/** The fake, plus a merge a test can hold back. */
internal class ActionsMergeRepository(
    val fake: FakeAccountMergeRepository = FakeAccountMergeRepository(),
) : AccountMergeRepository by fake {
    var mergeGate: CompletableDeferred<Unit>? = null

    override suspend fun merge(
        sourceId: String,
        targetId: String,
        now: Long,
    ) {
        mergeGate?.await()
        fake.merge(sourceId, targetId, now)
    }
}

/** A usable bank account of one bank with a fixed start. */
internal fun bank(id: String) = testAccount(id = id, name = id).copy(bankPackageName = "vcb", isInitialized = true)

/** The view model on its real use cases over fakes. */
internal class ActionsFixture {
    val clock = MutableClock(Instant.ofEpochMilli(5_000L))
    val accounts = ActionsAccountRepository()
    val repo = accounts.fake
    val merges = ActionsMergeRepository()
    val mergeRepo = merges.fake
    val transactions = ActionsTransactionRepository()
    val rules = FakeParserRuleRepository()
    val currentDay = CurrentDay(clock)

    fun viewModel(vararg stored: Account): AccountActionsViewModel {
        stored.forEach { repo.stored[it.id] = it }
        return accountActionsViewModel(accounts, merges, transactions, rules, clock, currentDay)
    }

    fun store(account: Account) {
        repo.stored[account.id] = account
        repo.notifyChanged()
    }

    /** The account leaves the list, as when another screen deletes it. */
    fun remove(id: String) = store(checkNotNull(repo.stored[id]).copy(deletedAt = 1L))

    fun failReads() {
        repo.observeFailure = storageFailure()
        repo.notifyChanged()
    }
}

@Suppress("LongParameterList") // why: test wiring, one fake per port the tests read
internal fun accountActionsViewModel(
    repo: AccountRepository,
    mergeRepo: AccountMergeRepository,
    txRepo: TransactionRepository,
    rules: FakeParserRuleRepository,
    clock: Clock,
    currentDay: CurrentDay,
): AccountActionsViewModel {
    val tx = FakeTransactionRunner()
    return AccountActionsViewModel(
        ObserveAccountsUseCase(repo),
        ObserveAccountIdentifiersUseCase(repo),
        ObserveBankAppsUseCase(rules),
        SetPrimaryAccountUseCase(repo, tx, clock),
        ArchiveAccountUseCase(repo, tx, clock),
        DeleteAccountUseCase(repo, tx, clock),
        SetAccountIgnoredUseCase(repo, tx, clock),
        MergeAccountsUseCase(repo, mergeRepo, tx, clock),
        CountMergeMovesUseCase(repo),
        GetMergeDroppedStartUseCase(mergeRepo),
        CountTrashableTransactionsUseCase(repo),
        ReconcileBalanceUseCase(txRepo, FakeDriftAcknowledgementRepository(), tx, clock),
        currentDay,
        isDebuggable = true,
    )
}

/** Every effect the view model sends from here on. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.effectsOf(vm: AccountActionsViewModel): List<AccountActionsEffect> {
    val effects = mutableListOf<AccountActionsEffect>()
    vm.effects.onEach { effects += it }.launchIn(backgroundScope)
    runCurrent()
    return effects
}
