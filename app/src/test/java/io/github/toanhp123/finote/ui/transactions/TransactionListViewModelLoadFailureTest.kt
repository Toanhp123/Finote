package io.github.toanhp123.finote.ui.transactions

import androidx.lifecycle.SavedStateHandle
import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.C
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same-key rule: a reload failure keeps the rows on screen, a first or new-account failure is the error state. */
@OptIn(ExperimentalCoroutinesApi::class)
class TransactionListViewModelLoadFailureTest : TransactionListViewModelTestBase() {
    private fun disk() = StorageException(SQLiteException("disk"))

    // A change makes the running sources emit again, and the account source fails on that emission.
    private fun TestScope.failReload() {
        accounts.observeFailure = disk()
        accounts.notifyChanged()
        runCurrent()
    }

    // One row of account A on screen, with A as the chosen account: the key of the list is that account.
    private fun TestScope.openOnAccountA(): TransactionListViewModel {
        seed()
        store(row("r1"))
        return open(SavedStateHandle(mapOf("selected_account_id" to A)))
    }

    private fun TransactionListViewModel.rowIds() =
        state.value.days
            .flatMap { it.transactions }
            .map { it.id }

    @Test
    fun `same-account reload failure keeps the rows and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = openOnAccountA()

            vm.effects.test {
                failReload()

                assertEquals(listOf("r1"), vm.rowIds())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(TransactionListEffect.LoadFailed, awaitItem())
                // One failure, one snackbar.
                expectNoEvents()
            }
        }

    @Test
    fun `categories failure after rows keeps the rows and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = openOnAccountA()

            vm.effects.test {
                categories.failObserve = disk()
                categories.notifyChanged()
                runCurrent()

                assertEquals(listOf("r1"), vm.rowIds())
                assertFalse(vm.state.value.hasError)
                assertEquals(TransactionListEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `snackbar retry after LoadFailed re-subscribes`() =
        runTest(mainRule.dispatcher) {
            val vm = openOnAccountA()

            vm.effects.test {
                failReload()
                assertEquals(TransactionListEffect.LoadFailed, awaitItem())
                val subscriptions = fakeTx.observedAccountIds.size

                accounts.observeFailure = null
                store(row("r1"), row("r2"))
                vm.onIntent(TransactionListIntent.RetryClicked)
                runCurrent()

                assertTrue(fakeTx.observedAccountIds.size > subscriptions)
                assertEquals(listOf("r1", "r2").sorted(), vm.rowIds().sorted())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `snackbar retry that fails again keeps the rows and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = openOnAccountA()

            vm.effects.test {
                failReload()
                assertEquals(TransactionListEffect.LoadFailed, awaitItem())

                // Storage still fails: the Retry runs again, and the rows on screen must stay.
                vm.onIntent(TransactionListIntent.RetryClicked)
                runCurrent()

                assertEquals(listOf("r1"), vm.rowIds())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(TransactionListEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `a failed list query on the shown choice keeps the rows and sends one LoadFailed`() =
        runTest(mainRule.dispatcher) {
            seed()
            store(row("r1"))
            val vm = open()

            vm.effects.test {
                failReload()
                assertEquals(TransactionListEffect.LoadFailed, awaitItem())

                // The account source is back; the list query itself fails on the Retry.
                accounts.observeFailure = null
                fakeTx.failObserve = disk()
                vm.onIntent(TransactionListIntent.RetryClicked)
                runCurrent()

                assertEquals(listOf("r1"), vm.rowIds())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(TransactionListEffect.LoadFailed, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `first-load failure shows the error state`() =
        runTest(mainRule.dispatcher) {
            seed()
            fakeTx.failObserve = disk()
            val vm = viewModel()

            vm.effects.test {
                runCurrent()

                assertTrue(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                // No rows were on screen, so there is nothing to keep and no snackbar.
                expectNoEvents()
            }
        }

    @Test
    fun `resume after LoadFailed restarts`() =
        runTest(mainRule.dispatcher) {
            val vm = openOnAccountA()

            vm.effects.test {
                failReload()
                assertEquals(TransactionListEffect.LoadFailed, awaitItem())

                // A page opened over the screen cancelled the snackbar; the user comes back with no Retry pressed.
                accounts.observeFailure = null
                store(row("r1"), row("r2"))
                vm.onIntent(TransactionListIntent.Resumed)
                runCurrent()

                assertEquals(listOf("r1", "r2"), vm.rowIds().sorted())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `resume restart that fails again keeps the rows and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = openOnAccountA()

            vm.effects.test {
                failReload()
                assertEquals(TransactionListEffect.LoadFailed, awaitItem())

                vm.onIntent(TransactionListIntent.Resumed)
                runCurrent()

                assertEquals(listOf("r1"), vm.rowIds())
                assertFalse(vm.state.value.hasError)
                assertEquals(TransactionListEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `resume without a failure does not subscribe again`() =
        runTest(mainRule.dispatcher) {
            val vm = openOnAccountA()
            val subscriptions = fakeTx.observedAccountIds.size

            vm.onIntent(TransactionListIntent.Resumed)
            runCurrent()

            assertEquals(subscriptions, fakeTx.observedAccountIds.size)
        }

    @Test
    fun `failed load of another account shows the error state, not the old rows`() =
        runTest(mainRule.dispatcher) {
            seed()
            accounts.stored[C] = testAccount(C)
            store(row("r1"))
            val vm = open()
            assertEquals(listOf("r1"), vm.rowIds())

            vm.effects.test {
                fakeTx.failObserve = disk()
                vm.onIntent(TransactionListIntent.SelectAccount(C))
                runCurrent()

                assertTrue(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertTrue(vm.rowIds().isEmpty())
                expectNoEvents()
            }
        }

    @Test
    fun `moving to another account after a kept-data failure shows that account`() =
        runTest(mainRule.dispatcher) {
            seed()
            accounts.stored[C] = testAccount(C)
            store(row("r1"), tx(TransactionType.EXPENSE, 10_000, account = C, at = ROW_AT).copy(id = "c1"))
            val vm = open()

            vm.effects.test {
                categories.failObserve = disk()
                categories.notifyChanged()
                runCurrent()
                assertEquals(TransactionListEffect.LoadFailed, awaitItem())

                // The chain ended on the failure, so the new account loads only if the move restarts it.
                categories.failObserve = null
                vm.onIntent(TransactionListIntent.SelectAccount(C))
                runCurrent()

                assertEquals(C, vm.state.value.selectedAccountId)
                assertFalse(vm.state.value.hasError)
                assertEquals(listOf("c1"), vm.rowIds())
            }
        }

    @Test
    fun `moving to the pending view after a kept-data failure shows that view`() =
        runTest(mainRule.dispatcher) {
            seed()
            store(row("r1"), row("wait", status = ReimbursementStatus.PENDING))
            val vm = open()

            vm.effects.test {
                categories.failObserve = disk()
                categories.notifyChanged()
                runCurrent()
                assertEquals(TransactionListEffect.LoadFailed, awaitItem())

                // The chain ended on the failure, so the pending view loads only if the move restarts it.
                categories.failObserve = null
                vm.onIntent(TransactionListIntent.SelectPending)
                runCurrent()

                assertTrue(vm.state.value.isPendingOnly)
                assertFalse(vm.state.value.hasError)
                assertEquals(listOf("wait"), vm.rowIds())
            }
        }
}
