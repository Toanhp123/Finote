package io.github.toanhp123.finote.ui.settings.accountedit

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.usecase.AddAccountIdentifierUseCase
import io.github.toanhp123.finote.domain.account.usecase.CountMergeMovesUseCase
import io.github.toanhp123.finote.domain.account.usecase.CreateAccountUseCase
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountMergeRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.GetMergeDroppedStartUseCase
import io.github.toanhp123.finote.domain.account.usecase.MergeAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountIdentifiersUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveBankAppsUseCase
import io.github.toanhp123.finote.domain.account.usecase.RemoveAccountIdentifierUseCase
import io.github.toanhp123.finote.domain.account.usecase.SaveAccountUseCase
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.notification.usecase.FakeParserRuleRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import java.time.Clock

/** The view model on its real use cases over fakes. */
internal fun accountEditViewModel(
    id: String?,
    repo: FakeAccountRepository,
    mergeRepo: FakeAccountMergeRepository,
    rules: FakeParserRuleRepository,
    clock: Clock,
): AccountEditViewModel {
    val tx = FakeTransactionRunner()
    return AccountEditViewModel(
        id,
        ObserveAccountsUseCase(repo),
        ObserveAccountIdentifiersUseCase(repo),
        ObserveBankAppsUseCase(rules),
        CreateAccountUseCase(repo, tx, clock),
        SaveAccountUseCase(repo, tx, clock),
        AddAccountIdentifierUseCase(repo, mergeRepo, tx),
        RemoveAccountIdentifierUseCase(repo, tx),
        MergeAccountsUseCase(repo, mergeRepo, tx, clock),
        CountMergeMovesUseCase(repo),
        GetMergeDroppedStartUseCase(mergeRepo),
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
