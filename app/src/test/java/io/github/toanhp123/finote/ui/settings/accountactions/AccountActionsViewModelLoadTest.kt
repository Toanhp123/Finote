package io.github.toanhp123.finote.ui.settings.accountactions

import io.github.toanhp123.finote.domain.account.model.AccountIdentifier
import io.github.toanhp123.finote.domain.account.model.IdentifierKind
import io.github.toanhp123.finote.domain.notification.testRule
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.LocalDate

/** How the actions read the accounts: failures, restarts and the requests that wait for the first read. */
@OptIn(ExperimentalCoroutinesApi::class)
class AccountActionsViewModelLoadTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val fixture = ActionsFixture()
    private val repo = fixture.repo

    private fun AccountActionsViewModel.ids() = state.value.accounts?.map { it.id }

    private fun AccountActionsViewModel.balanceOfA() =
        state.value.accounts
            ?.first { it.id == "a" }
            ?.currentBalance

    @Test
    fun `a first failure shows the error, Retry loads`() =
        runTest(mainRule.dispatcher) {
            fixture.rules.stored.value = listOf(testRule(id = "r1", packageName = "vcb", bankName = "VCB"))
            repo.observeFailure = storageFailure()
            val vm = fixture.viewModel(bank("a"))
            val effects = effectsOf(vm)
            assertTrue(vm.state.value.hasError)
            assertNull(vm.state.value.accounts)

            repo.observeFailure = null
            vm.onIntent(AccountActionsIntent.RetryClicked)
            assertFalse(vm.state.value.hasError)
            runCurrent()

            assertEquals(listOf("a"), vm.ids())
            assertEquals(mapOf("vcb" to "VCB"), vm.state.value.bankNames)
            assertTrue(effects.isEmpty())
        }

    @Test
    fun `a reload failure is silent and keeps the accounts`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"))
            val effects = effectsOf(vm)
            vm.onIntent(AccountActionsIntent.Opened("a"))
            runCurrent()

            fixture.failReads()
            runCurrent()

            assertTrue(effects.isEmpty())
            assertEquals(listOf("a"), vm.ids())
            assertEquals("a", vm.state.value.openedId)
            assertFalse(vm.state.value.hasError)
        }

    @Test
    fun `the next request restarts an ended read`() =
        runTest(mainRule.dispatcher) {
            val requests =
                listOf(
                    AccountActionsIntent.Opened("a"),
                    AccountActionsIntent.MenuRequested("a"),
                    AccountActionsIntent.MergeSuggested("a", "b"),
                )
            for (request in requests) {
                val own = ActionsFixture()
                val vm = own.viewModel(bank("a"), bank("b"))
                runCurrent()
                own.failReads()
                runCurrent()
                own.repo.observeFailure = null
                own.repo.stored["a"] = bank("a").copy(currentBalance = 42L)

                vm.onIntent(request)
                runCurrent()

                assertEquals("$request", 42L, vm.balanceOfA())
            }
        }

    @Test
    fun `Resumed restarts an ended read`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"))
            runCurrent()
            fixture.failReads()
            runCurrent()
            repo.observeFailure = null
            repo.stored["a"] = bank("a").copy(currentBalance = 42L)

            vm.onIntent(AccountActionsIntent.Resumed)
            runCurrent()

            assertEquals(42L, vm.balanceOfA())
        }

    @Test
    fun `a suggestion after an ended read is judged on a fresh list`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"))
            val effects = effectsOf(vm)
            fixture.failReads()
            runCurrent()
            repo.observeFailure = null
            repo.stored["a"] = bank("a").copy(currentBalance = 42L)
            repo.stored["b"] = bank("b")

            vm.onIntent(AccountActionsIntent.MergeSuggested("a", "b"))
            runCurrent()

            val merge = (vm.state.value.question as AccountQuestion.Merge).question
            assertEquals("b" to 42L, merge.target.id to merge.source.currentBalance)
            assertTrue(effects.isEmpty())
        }

    @Test
    fun `a tap on an account the list already dropped is settled by a fresh read`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"))
            val effects = effectsOf(vm)

            vm.onIntent(AccountActionsIntent.Opened("gone"))
            runCurrent()

            assertNull(vm.state.value.openedId)
            assertEquals(listOf(AccountActionsEffect.ShowGone), effects)
        }

    @Test
    fun `a failed read drops the waiting menu`() =
        runTest(mainRule.dispatcher) {
            repo.observeFailure = storageFailure()
            val vm = fixture.viewModel(bank("a"))
            vm.onIntent(AccountActionsIntent.MenuRequested("a"))

            val effects = effectsOf(vm)
            assertEquals(listOf(AccountActionsEffect.MenuFailed), effects)

            // A later failure has no menu to drop, and a later good read opens nothing.
            vm.onIntent(AccountActionsIntent.RetryClicked)
            runCurrent()
            repo.observeFailure = null
            vm.onIntent(AccountActionsIntent.RetryClicked)
            runCurrent()

            assertEquals(listOf(AccountActionsEffect.MenuFailed), effects)
            assertEquals(listOf("a"), vm.ids())

            // A read that ended well has served the menu: a failure after it says nothing.
            val own = ActionsFixture()
            val served = own.viewModel(bank("a"))
            served.onIntent(AccountActionsIntent.MenuRequested("a"))
            val later = effectsOf(served)
            own.failReads()
            runCurrent()

            assertTrue(later.isEmpty())
        }

    @Test
    fun `a suggestion before the first read opens when it ends well`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"), bank("b"))

            vm.onIntent(AccountActionsIntent.MergeSuggested("a", "b"))
            assertNull(vm.state.value.question)
            runCurrent()

            val merge = (vm.state.value.question as AccountQuestion.Merge).question
            assertEquals("a" to "b", merge.source.id to merge.target.id)
        }

    @Test
    fun `a suggestion before the first read is dropped by a tap`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"), bank("b"), bank("c"))

            vm.onIntent(AccountActionsIntent.MergeSuggested("a", "b"))
            vm.onIntent(AccountActionsIntent.Opened("c"))
            runCurrent()

            assertNull(vm.state.value.question)
            assertEquals("c", vm.state.value.openedId)
        }

    @Test
    fun `a suggestion before a failed first read is dropped with a message`() =
        runTest(mainRule.dispatcher) {
            repo.observeFailure = storageFailure()
            val vm = fixture.viewModel(bank("a"), bank("b"))
            vm.onIntent(AccountActionsIntent.MergeSuggested("a", "b"))

            val effects = effectsOf(vm)
            repo.observeFailure = null
            vm.onIntent(AccountActionsIntent.RetryClicked)
            runCurrent()

            assertEquals(listOf(AccountActionsEffect.ShowStorageFailed), effects)
            assertNull(vm.state.value.question)
        }

    @Test
    fun `a reload failure closes a sheet still waiting for its account`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"))
            val effects = effectsOf(vm)
            repo.observeFailure = storageFailure()

            vm.onIntent(AccountActionsIntent.Opened("new"))
            assertEquals("new", vm.state.value.openedId)
            runCurrent()

            assertNull(vm.state.value.openedId)
            assertEquals(listOf(AccountActionsEffect.ShowStorageFailed), effects)
        }

    @Test
    fun `masks follow the opened account`() =
        runTest(mainRule.dispatcher) {
            repo.identifiers += AccountIdentifier("vcb", IdentifierKind.ACCOUNT, "1234", "a")
            // The read of "b" fails, so nothing but the change of the id can take "1234" away.
            fixture.accounts.unreadableIdentifiers += "b"
            val vm = fixture.viewModel(bank("a"), bank("b"))
            runCurrent()

            vm.onIntent(AccountActionsIntent.Opened("a"))
            runCurrent()
            assertEquals(
                listOf("1234"),
                vm.state.value.identifiers
                    .map { it.mask },
            )

            vm.onIntent(AccountActionsIntent.Opened("b"))
            runCurrent()
            assertTrue(
                vm.state.value.identifiers
                    .isEmpty(),
            )
        }

    @Test
    fun `a new day moves today`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"))
            runCurrent()
            val first = vm.state.value.today

            fixture.clock.now = fixture.clock.now.plus(Duration.ofDays(1))
            fixture.currentDay.refresh()
            runCurrent()

            assertEquals(LocalDate.of(1970, 1, 1), first)
            assertEquals(LocalDate.of(1970, 1, 2), vm.state.value.today)
        }
}
