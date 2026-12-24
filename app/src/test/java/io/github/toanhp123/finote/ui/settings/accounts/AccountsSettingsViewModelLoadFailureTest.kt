package io.github.toanhp123.finote.ui.settings.accounts

import app.cash.turbine.test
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
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** A first-load failure is the error state; a reload failure keeps the list (same-key rule) and offers a Retry. */
@OptIn(ExperimentalCoroutinesApi::class)
class AccountsSettingsViewModelLoadFailureTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.ofEpochMilli(5_000L), ZoneOffset.UTC)
    private val accounts = FakeAccountRepository()

    private fun bank(id: String): Account = testAccount(id = id, name = id).copy(bankPackageName = null)

    private fun TestScope.open(vararg seeded: Account): AccountsSettingsViewModel {
        seeded.forEach { accounts.stored[it.id] = it }
        val dismissals = FakeMergeDismissalRepository()
        val vm =
            AccountsSettingsViewModel(
                ObserveAccountsUseCase(accounts),
                ObserveBankAppsUseCase(FakeParserRuleRepository()),
                ObserveMergeSuggestionsUseCase(accounts, FakeAccountMergeRepository(), dismissals),
                DismissMergeSuggestionUseCase(dismissals),
                ReorderAccountsUseCase(accounts, FakeTransactionRunner(), clock),
                CurrentDay(clock),
                isDebuggable = true,
            )
        runCurrent()
        return vm
    }

    private fun failStorage() {
        accounts.observeFailure = StorageException(IllegalStateException("disk"))
    }

    private fun TestScope.failReload() {
        failStorage()
        accounts.notifyChanged()
        runCurrent()
    }

    private fun AccountsSettingsViewModel.rowIds() =
        state.value.items
            .flatMap { it.accounts }
            .map { it.id }

    @Test
    fun `load failure shows the error state`() =
        runTest(mainRule.dispatcher) {
            failStorage()
            val vm = open(bank("a"))

            vm.effects.test {
                assertTrue(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertTrue(vm.rowIds().isEmpty())
                expectNoEvents()
            }
        }

    @Test
    fun `retry after a load failure shows the data`() =
        runTest(mainRule.dispatcher) {
            failStorage()
            val vm = open(bank("a"))

            accounts.observeFailure = null
            vm.onIntent(AccountsSettingsIntent.RetryClicked)
            // The skeleton shows while the retry runs.
            assertTrue(vm.state.value.isLoading)
            assertFalse(vm.state.value.hasError)
            runCurrent()

            assertEquals(listOf("a"), vm.rowIds())
            assertFalse(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `reload failure with data keeps the list and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = open(bank("a"))

            vm.effects.test {
                failReload()

                assertEquals(listOf("a"), vm.rowIds())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(AccountsSettingsEffect.LoadFailed, awaitItem())
                // One failure, one snackbar.
                expectNoEvents()
            }
        }

    @Test
    fun `snackbar retry after LoadFailed shows fresh data`() =
        runTest(mainRule.dispatcher) {
            val vm = open(bank("a"))

            vm.effects.test {
                failReload()
                assertEquals(AccountsSettingsEffect.LoadFailed, awaitItem())

                accounts.observeFailure = null
                accounts.stored["b"] = bank("b")
                vm.onIntent(AccountsSettingsIntent.RetryClicked)
                assertEquals(AccountsSettingsEffect.ReloadRequested, awaitItem())
                // The list stays while the retry runs: no skeleton, no error state.
                assertFalse(vm.state.value.isLoading)
                assertFalse(vm.state.value.hasError)
                runCurrent()

                assertEquals(setOf("a", "b"), vm.rowIds().toSet())
                assertFalse(vm.state.value.hasError)
            }
        }

    @Test
    fun `resume after an unused LoadFailed restarts the load and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            val vm = open(bank("a"))

            vm.effects.test {
                failReload()
                assertEquals(AccountsSettingsEffect.LoadFailed, awaitItem())

                // A page over the screen cancelled the snackbar; the user pressed no Retry.
                accounts.observeFailure = null
                accounts.stored["b"] = bank("b")
                vm.onIntent(AccountsSettingsIntent.Resumed)
                runCurrent()

                assertEquals(setOf("a", "b"), vm.rowIds().toSet())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }
}
