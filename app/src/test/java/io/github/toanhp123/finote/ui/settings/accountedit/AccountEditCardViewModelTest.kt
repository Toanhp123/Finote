package io.github.toanhp123.finote.ui.settings.accountedit

import io.github.toanhp123.finote.domain.account.error.AccountError
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountMergeRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.notification.usecase.FakeParserRuleRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import io.github.toanhp123.finote.ui.common.format.balanceFromInput
import io.github.toanhp123.finote.ui.settings.accountedit.logic.AccountDraft
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The credit card side of the edit screen: debt, limit, days and summary. */
@OptIn(ExperimentalCoroutinesApi::class)
class AccountEditCardViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.ofEpochMilli(5_000L), ZoneOffset.UTC)
    private val currentDay = CurrentDay(clock)
    private val repo = FakeAccountRepository()

    private val typedDebt = balanceFromInput(500_000L, AccountType.CREDIT_CARD)

    private fun bank(
        id: String,
        type: AccountType = AccountType.BANK,
    ) = testAccount(id = id, name = id, type = type).copy(bankPackageName = "vcb")

    private fun viewModel(
        id: String?,
        vararg accounts: Account,
    ): AccountEditViewModel {
        accounts.forEach { repo.stored[it.id] = it }
        return accountEditViewModel(
            id,
            mergeTargetId = null,
            repo,
            FakeAccountMergeRepository(),
            FakeTransactionRepository(),
            FakeParserRuleRepository(),
            clock,
            currentDay,
        )
    }

    private fun card(
        limit: Long? = 20_000_000L,
        startBalance: Long = -1_000L,
    ) = bank("c", AccountType.CREDIT_CARD).copy(
        creditLimit = limit,
        initialBalance = startBalance,
        currentBalance = startBalance,
    )

    private fun AccountEditViewModel.change(edit: AccountDraft.() -> AccountDraft) =
        onIntent(AccountEditIntent.DraftChanged(checkNotNull(state.value.draft).edit()))

    @Test
    fun `card create with debt 500000 stores minus 500000`() =
        runTest(mainRule.dispatcher) {
            val vm = viewModel(null)
            runCurrent()
            vm.change {
                copy(
                    name = "Card",
                    type = AccountType.CREDIT_CARD,
                    bankPackageName = "vcb",
                    startBalance = typedDebt,
                    creditLimit = 20_000_000L,
                    statementDay = 20,
                    dueDay = 5,
                )
            }

            effectOf(vm) { vm.onIntent(AccountEditIntent.SaveClicked) }

            val saved = repo.stored.values.single()
            assertEquals(-500_000L to true, saved.initialBalance to saved.isInitialized)
            assertEquals(Triple(20_000_000L, 20, 5), Triple(saved.creditLimit, saved.statementDay, saved.dueDay))
        }

    @Test
    fun `card create without bank app shows NoBankApp`() =
        runTest(mainRule.dispatcher) {
            val vm = viewModel(null)
            runCurrent()
            vm.change { copy(name = "Card", type = AccountType.CREDIT_CARD) }

            val effect = effectOf(vm) { vm.onIntent(AccountEditIntent.SaveClicked) }

            assertEquals(AccountEditEffect.ShowError(AccountError.NoBankApp), effect)
            assertEquals(0, repo.writes)
        }

    @Test
    fun `provisional card start of debt 500000 saves minus 500000`() =
        runTest(mainRule.dispatcher) {
            val vm = viewModel("c", card(startBalance = 0L))
            runCurrent()
            vm.change { copy(startBalance = typedDebt) }

            effectOf(vm) { vm.onIntent(AccountEditIntent.SaveClicked) }

            val saved = checkNotNull(repo.stored["c"])
            assertEquals(-500_000L to true, saved.initialBalance to saved.isInitialized)
        }

    @Test
    fun `rename of a provisional card keeps it provisional`() =
        runTest(mainRule.dispatcher) {
            val vm = viewModel("c", card())
            runCurrent()
            vm.change { copy(name = "New") }

            effectOf(vm) { vm.onIntent(AccountEditIntent.SaveClicked) }

            val saved = checkNotNull(repo.stored["c"])
            assertEquals("New", saved.name)
            assertEquals(-1_000L to false, saved.initialBalance to saved.isInitialized)
        }

    @Test
    fun `a limit edit of a provisional card sends no stale start`() =
        runTest(mainRule.dispatcher) {
            val vm = viewModel("c", card())
            runCurrent()
            // A booking re-derives the provisional start while the form is open.
            repo.stored["c"] = card(startBalance = -1_500L)
            repo.notifyChanged()
            runCurrent()
            vm.change { copy(creditLimit = 30_000_000L) }

            effectOf(vm) { vm.onIntent(AccountEditIntent.SaveClicked) }

            val saved = checkNotNull(repo.stored["c"])
            assertEquals(listOf(30_000_000L), repo.limits)
            assertEquals(-1_500L to false, saved.initialBalance to saved.isInitialized)
        }

    @Test
    fun `limit cleared shows the CreditLimitCleared error`() =
        runTest(mainRule.dispatcher) {
            val vm = viewModel("c", card())
            runCurrent()
            vm.change { copy(creditLimit = null) }

            val effect = effectOf(vm) { vm.onIntent(AccountEditIntent.SaveClicked) }

            assertEquals(AccountEditEffect.ShowError(AccountError.CreditLimitCleared), effect)
            assertEquals(20_000_000L, repo.stored["c"]?.creditLimit)
        }

    @Test
    fun `card edit state carries the summary of today`() =
        runTest(mainRule.dispatcher) {
            val stored = card(startBalance = -5_000_000L).copy(statementDay = 20, dueDay = 5)
            val vm = viewModel("c", stored)
            runCurrent()

            val summary = checkNotNull(vm.state.value.cardSummary)
            assertEquals(
                Triple(5_000_000L, 15_000_000L, 25),
                Triple(summary.debt, summary.available, summary.usedPercent),
            )
            assertEquals(
                LocalDate.of(1970, 1, 20) to LocalDate.of(1970, 1, 5),
                summary.nextStatement to summary.nextDue,
            )
        }

    @Test
    fun `a new day shows without Resumed`() =
        runTest(mainRule.dispatcher) {
            val vm = viewModel("c", card().copy(statementDay = 20, dueDay = 5))
            runCurrent()

            clock.now = Instant.parse("1970-01-06T00:00:00Z")
            currentDay.refresh()
            runCurrent()

            assertEquals(
                LocalDate.of(1970, 2, 5),
                vm.state.value.cardSummary
                    ?.nextDue,
            )
        }

    @Test
    fun `edit screen hides summary lines without values`() =
        runTest(mainRule.dispatcher) {
            val vm = viewModel("c", card(limit = null), bank("a"))
            runCurrent()

            val summary = checkNotNull(vm.state.value.cardSummary)
            assertNull(summary.available)
            assertNull(summary.usedPercent)
            assertNull(summary.nextStatement)
            assertNull(summary.nextDue)
        }

    @Test
    fun `an account that is not a card has no summary`() =
        runTest(mainRule.dispatcher) {
            val vm = viewModel("a", bank("a"))
            runCurrent()

            assertNull(vm.state.value.cardSummary)
        }
}
