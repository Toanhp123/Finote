package io.github.toanhp123.finote.ui.settings.accountedit

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.usecase.AddAccountIdentifierUseCase
import io.github.toanhp123.finote.domain.account.usecase.ArchiveAccountUseCase
import io.github.toanhp123.finote.domain.account.usecase.CountMergeMovesUseCase
import io.github.toanhp123.finote.domain.account.usecase.CountTrashableTransactionsUseCase
import io.github.toanhp123.finote.domain.account.usecase.CreateAccountUseCase
import io.github.toanhp123.finote.domain.account.usecase.DeleteAccountUseCase
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountMergeRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeDriftAcknowledgementRepository
import io.github.toanhp123.finote.domain.account.usecase.GetMergeDroppedStartUseCase
import io.github.toanhp123.finote.domain.account.usecase.MergeAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountIdentifiersUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveBankAppsUseCase
import io.github.toanhp123.finote.domain.account.usecase.RemoveAccountIdentifierUseCase
import io.github.toanhp123.finote.domain.account.usecase.SaveAccountUseCase
import io.github.toanhp123.finote.domain.account.usecase.SetAccountIgnoredUseCase
import io.github.toanhp123.finote.domain.account.usecase.SetPrimaryAccountUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.notification.usecase.FakeParserRuleRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.ReconcileBalanceUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import java.time.Clock

/** The view model on its real use cases over fakes. */
@Suppress("LongParameterList") // why: test wiring, one fake per port the tests read
internal fun accountEditViewModel(
    id: String?,
    mergeTargetId: String?,
    repo: FakeAccountRepository,
    mergeRepo: FakeAccountMergeRepository,
    txRepo: FakeTransactionRepository,
    rules: FakeParserRuleRepository,
    clock: Clock,
    currentDay: CurrentDay = CurrentDay(clock),
): AccountEditViewModel {
    val tx = FakeTransactionRunner()
    return AccountEditViewModel(
        id,
        mergeTargetId,
        ObserveAccountsUseCase(repo),
        ObserveAccountIdentifiersUseCase(repo),
        ObserveBankAppsUseCase(rules),
        CreateAccountUseCase(repo, tx, clock),
        SaveAccountUseCase(repo, tx, clock),
        SetPrimaryAccountUseCase(repo, tx, clock),
        ArchiveAccountUseCase(repo, tx, clock),
        DeleteAccountUseCase(repo, tx, clock),
        SetAccountIgnoredUseCase(repo, tx, clock),
        AddAccountIdentifierUseCase(repo, mergeRepo, tx),
        RemoveAccountIdentifierUseCase(repo, tx),
        MergeAccountsUseCase(repo, mergeRepo, tx, clock),
        CountMergeMovesUseCase(repo),
        GetMergeDroppedStartUseCase(mergeRepo),
        CountTrashableTransactionsUseCase(repo),
        ReconcileBalanceUseCase(txRepo, FakeDriftAcknowledgementRepository(), tx, clock),
        currentDay,
        isDebuggable = true,
    )
}

/** The first effect that [action] causes. */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun TestScope.effectOf(
    vm: AccountEditViewModel,
    action: () -> Unit,
): AccountEditEffect {
    var effect: AccountEditEffect? = null
    vm.effects.test {
        action()
        runCurrent()
        effect = awaitItem()
        cancelAndIgnoreRemainingEvents()
    }
    return checkNotNull(effect)
}
