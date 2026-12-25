package io.github.toanhp123.finote.ui.analysis

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.repository.BudgetRepository
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.GatedCategories
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

/** Storage failures: the error state, the Retry, and the same-key rule that keeps data on a reload failure. */
@OptIn(ExperimentalCoroutinesApi::class)
class AnalysisViewModelLoadFailureTest : AnalysisViewModelTestBase() {
    private val disk = StorageException(SQLiteException("disk"))

    private fun seedExpense() {
        transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
    }

    private fun AnalysisViewModel.spent() = state.value.report?.expense

    // The day rolls on inside the same month, so the new day subscribes the month again and storage fails.
    private fun TestScope.failSameMonthReload() {
        transactions.failObserve = disk
        passTo("2026-11-16T05:00:00Z")
    }

    @Test
    fun `storage error sets hasError and another month retries`() =
        runTest(mainRule.dispatcher) {
            transactions.failObserve = disk
            val vm = open()
            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
            assertNull(vm.state.value.report)

            transactions.failObserve = null
            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            assertFalse(vm.state.value.hasError)
            assertEquals(
                october,
                vm.state.value.report
                    ?.month,
            )
        }

    @Test
    fun `retry after a storage error shows the data`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            transactions.failObserve = disk
            val vm = open()
            assertTrue(vm.state.value.hasError)

            transactions.failObserve = null
            vm.onIntent(AnalysisIntent.RetryClicked)
            advanceUntilIdle()

            assertFalse(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
            assertEquals(10_000L, vm.spent())
        }

    @Test
    fun `retry while storage still fails keeps the error state`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            transactions.failObserve = disk
            val vm = open()

            vm.onIntent(AnalysisIntent.RetryClicked)
            advanceUntilIdle()
            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
            assertNull(vm.state.value.report)

            transactions.failObserve = null
            vm.onIntent(AnalysisIntent.RetryClicked)
            advanceUntilIdle()
            assertFalse(vm.state.value.hasError)
            assertEquals(10_000L, vm.spent())
        }

    @Test
    fun `retry restarts the net worth card's has-transactions read`() =
        runTest(mainRule.dispatcher) {
            seedNetWorth()
            transactions.failHasTransactions = disk
            transactions.failObserve = disk
            val vm = open()
            assertEquals(NetWorthCardUi.Hidden, vm.state.value.netWorth)
            assertEquals(1, transactions.hasTransactionsSubscriptions)

            transactions.failHasTransactions = null
            transactions.failObserve = null
            vm.onIntent(AnalysisIntent.RetryClicked)
            advanceUntilIdle()

            assertEquals(2, transactions.hasTransactionsSubscriptions)
            assertTrue(vm.state.value.netWorth is NetWorthCardUi.Shown)
        }

    @Test
    fun `failed load of a new month shows the error state, not the old month`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            val vm = open()
            assertEquals(10_000L, vm.spent())

            transactions.failObserve = disk
            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(october, vm.state.value.month)
            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
            assertNull(vm.state.value.report)
            vm.effects.test { expectNoEvents() }
        }

    @Test
    fun `a failed load of the month the clock passed into shows the error state`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            val vm = open()

            transactions.failObserve = disk
            passTo("2026-12-02T05:00:00Z")

            assertEquals(november.plusMonths(1), vm.state.value.month)
            assertTrue(vm.state.value.hasError)
            assertNull(vm.state.value.report)
        }

    @Test
    fun `same-month reload failure keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            val vm = open()

            vm.effects.test {
                failSameMonthReload()

                assertEquals(10_000L, vm.spent())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(AnalysisEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `categories flow failure after data keeps the report`() =
        runTest(mainRule.dispatcher) {
            // The category list is a side flow of the combine, apart from the one the report reads.
            val listed = FakeCategoryRepository()
            val vm = open(listedCategories = listed)
            assertNotNull(vm.state.value.report)

            vm.effects.test {
                listed.failObserve = disk
                listed.notifyChanged()
                advanceUntilIdle()

                assertNotNull(vm.state.value.report)
                assertFalse(vm.state.value.hasError)
                assertEquals(AnalysisEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `a has-transactions failure after an answer is silent and lets a new total through`() =
        runTest(mainRule.dispatcher) {
            seedNetWorth()
            seedExpense()
            val gated = GatedHasTransactions(transactions)
            val vm = open(hasTransactionsSource = gated)
            val card = NetWorthCardUi.Shown(1_500_000, 500_000, listOf(1_000_000, 1_500_000))
            assertEquals(card, vm.state.value.netWorth)

            vm.effects.test {
                gated.failure.complete(Unit)
                advanceUntilIdle()

                assertEquals(10_000L, vm.spent())
                assertEquals(card, vm.state.value.netWorth)
                assertFalse(vm.state.value.hasError)

                accounts.setBalanceSnapshots(listOf(closing(october, 1_000_000), closing(november, 1_800_000)))
                advanceUntilIdle()

                assertEquals(
                    NetWorthCardUi.Shown(1_800_000, 800_000, listOf(1_000_000, 1_800_000)),
                    vm.state.value.netWorth,
                )
                expectNoEvents()
            }
        }

    @Test
    fun `a has-transactions failure before any answer hides the card`() =
        runTest(mainRule.dispatcher) {
            seedNetWorth()
            transactions.failHasTransactions = disk

            val state = open().state.value

            assertEquals(NetWorthCardUi.Hidden, state.netWorth)
            assertFalse(state.hasError)
        }

    @Test
    fun `a net worth series error hides a card on screen`() =
        runTest(mainRule.dispatcher) {
            val broken = FakeAccountRepository()
            seedNetWorth(broken)
            val vm = open(netWorthAccounts = broken)
            assertTrue(vm.state.value.netWorth is NetWorthCardUi.Shown)

            broken.observeFailure = disk
            broken.setBalanceSnapshots(listOf(closing(november, 1_800_000)))
            advanceUntilIdle()

            assertEquals(NetWorthCardUi.Hidden, vm.state.value.netWorth)
            assertFalse(vm.state.value.hasError)
        }

    @Test
    fun `snackbar retry after LoadFailed re-subscribes and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            val vm = open()

            vm.effects.test {
                failSameMonthReload()
                assertEquals(10_000L, vm.spent())
                assertEquals(AnalysisEffect.LoadFailed, awaitItem())
                val subscriptions = transactions.observedAccountIds.size

                transactions.failObserve = null
                transactions.transactionsFlow.value += expense("b", 5_000, "2026-11-04T05:00:00Z")
                vm.onIntent(AnalysisIntent.RetryClicked)
                advanceUntilIdle()

                assertTrue(transactions.observedAccountIds.size > subscriptions)
                assertEquals(15_000L, vm.spent())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `moving to another month after a kept-data failure shows that month, not the old report`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value =
                listOf(
                    expense("a", 10_000, "2026-11-03T05:00:00Z"),
                    expense("b", 7_000, "2026-10-03T05:00:00Z"),
                )
            val listed = FakeCategoryRepository()
            val vm = open(listedCategories = listed)

            vm.effects.test {
                // The screen's category list ends the whole combine, so no month would load after it.
                listed.failObserve = disk
                listed.notifyChanged()
                advanceUntilIdle()
                assertEquals(AnalysisEffect.LoadFailed, awaitItem())

                listed.failObserve = null
                vm.onIntent(AnalysisIntent.PreviousMonth)
                advanceUntilIdle()

                assertEquals(october, vm.state.value.month)
                assertFalse(vm.state.value.isLoading)
                assertFalse(vm.state.value.hasError)
                assertEquals(7_000L, vm.spent())
            }
        }

    @Test
    fun `moving to another month after a failed first load shows that month`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("b", 7_000, "2026-10-03T05:00:00Z"))
            val listed = FakeCategoryRepository()
            listed.failObserve = disk
            val vm = open(listedCategories = listed)
            assertTrue(vm.state.value.hasError)

            listed.failObserve = null
            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(october, vm.state.value.month)
            assertFalse(vm.state.value.isLoading)
            assertFalse(vm.state.value.hasError)
            assertEquals(7_000L, vm.spent())
        }

    @Test
    fun `a new attempt that fails after an unused LoadFailed sends LoadFailed again`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            val vm = open()

            vm.effects.test {
                failSameMonthReload()
                assertEquals(AnalysisEffect.LoadFailed, awaitItem())

                // The snackbar timed out: no Retry. The next day re-subscribes the month and storage still fails.
                passTo("2026-11-17T05:00:00Z")

                assertEquals(AnalysisEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `one failure that reaches both catches sends LoadFailed once`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            val gated = GatedCategories(categories)
            val vm = open(reportCategories = gated, listedCategories = gated)
            // [0] is the screen's own list, [1] the one read inside the month report.
            assertEquals(2, gated.failures.size)

            vm.effects.test {
                // The report fails first and the screen's list after it: the order that used to send two.
                gated.failures[1].complete(Unit)
                advanceUntilIdle()
                gated.failures[0].complete(Unit)
                advanceUntilIdle()

                assertEquals(AnalysisEffect.LoadFailed, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `a categories change after LoadFailed keeps the snackbar retry working`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            val vm = open()

            vm.effects.test {
                failSameMonthReload()
                assertEquals(AnalysisEffect.LoadFailed, awaitItem())

                // The list re-pairs with the same report: not a fresh load, so the Retry must still restart.
                categories.stored["cat-1"] = testCategory("cat-1")
                categories.notifyChanged()
                advanceUntilIdle()
                transactions.failObserve = null
                transactions.transactionsFlow.value += expense("b", 5_000, "2026-11-04T05:00:00Z")
                vm.onIntent(AnalysisIntent.RetryClicked)
                advanceUntilIdle()

                assertEquals(15_000L, vm.spent())
            }
        }

    @Test
    fun `snackbar retry that fails again keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            val vm = open()

            vm.effects.test {
                failSameMonthReload()
                assertEquals(AnalysisEffect.LoadFailed, awaitItem())

                // Storage still fails: the Retry runs again, and the report on screen must stay.
                vm.onIntent(AnalysisIntent.RetryClicked)
                advanceUntilIdle()

                assertEquals(10_000L, vm.spent())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(AnalysisEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `resume after an unused LoadFailed restarts the load and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            val vm = open()

            vm.effects.test {
                failSameMonthReload()
                assertEquals(AnalysisEffect.LoadFailed, awaitItem())

                // A page opened over the screen cancelled the snackbar; the user comes back with no Retry pressed.
                transactions.failObserve = null
                transactions.transactionsFlow.value += expense("b", 5_000, "2026-11-04T05:00:00Z")
                vm.onIntent(AnalysisIntent.Resumed)
                advanceUntilIdle()

                assertEquals(15_000L, vm.spent())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `resume restart that fails again keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            val vm = open()

            vm.effects.test {
                failSameMonthReload()
                assertEquals(AnalysisEffect.LoadFailed, awaitItem())

                // Storage still fails when the user comes back.
                vm.onIntent(AnalysisIntent.Resumed)
                advanceUntilIdle()

                assertEquals(10_000L, vm.spent())
                assertFalse(vm.state.value.hasError)
                assertEquals(AnalysisEffect.LoadFailed, awaitItem())
            }
        }

    // [isFailing] is read on each subscription, so a test can heal the source.
    private fun flakyTrend(isFailing: () -> Boolean) =
        object : TransactionRepository by transactions {
            override fun observeTransactionsBetween(
                startInclusive: Long,
                endExclusive: Long,
            ): Flow<List<Transaction>> =
                flow {
                    if (isFailing()) throw disk
                    emitAll(transactions.observeTransactionsBetween(startInclusive, endExclusive))
                }
        }

    @Test
    fun `Resumed after a net worth error loads the card again`() =
        runTest(mainRule.dispatcher) {
            val broken = FakeAccountRepository()
            seedNetWorth(broken)
            broken.observeFailure = disk
            val vm = open(netWorthAccounts = broken)
            assertEquals(NetWorthCardUi.Hidden, vm.state.value.netWorth)
            val seen = record(vm)

            broken.observeFailure = null
            resume(vm)

            assertTrue(vm.state.value.netWorth is NetWorthCardUi.Shown)
            seen.assertReportStays()
        }

    @Test
    fun `Resumed after a has-transactions error loads it again`() =
        runTest(mainRule.dispatcher) {
            seedNetWorth()
            transactions.failHasTransactions = disk
            val vm = open()
            assertEquals(NetWorthCardUi.Hidden, vm.state.value.netWorth)
            val seen = record(vm)

            transactions.failHasTransactions = null
            resume(vm)

            assertTrue(vm.state.value.netWorth is NetWorthCardUi.Shown)
            seen.assertReportStays()
        }

    @Test
    fun `a card on screen stays when the reload cannot read has-transactions`() =
        runTest(mainRule.dispatcher) {
            seedNetWorth()
            val gated = GatedHasTransactions(transactions)
            val vm = open(hasTransactionsSource = gated)
            gated.failure.complete(Unit)
            advanceUntilIdle()
            val seen = record(vm)

            // The gate is open for good, so the reload fails as soon as it subscribes.
            resume(vm)

            assertEquals(2, gated.subscriptions)
            assertTrue(seen.all { it.netWorth is NetWorthCardUi.Shown })

            // Still live: a new balance reaches the kept card.
            accounts.setBalanceSnapshots(listOf(closing(october, 1_000_000), closing(november, 1_800_000)))
            advanceUntilIdle()

            assertEquals(
                NetWorthCardUi.Shown(1_800_000, 800_000, listOf(1_000_000, 1_800_000)),
                vm.state.value.netWorth,
            )
        }

    @Test
    fun `Resumed after a trend error loads the trend again`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            var isFailing = true
            trendSource = flakyTrend { isFailing }
            val vm = open()
            assertEquals(emptyList<TrendColumn>(), vm.state.value.trend)
            val seen = record(vm)

            isFailing = false
            resume(vm)

            assertTrue(
                vm.state.value.trend
                    ?.isNotEmpty() == true,
            )
            seen.assertReportStays()
        }

    @Test
    fun `a trend on screen stays when the reload cannot read it`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            var isFailing = false
            var reads = 0
            trendSource =
                flakyTrend {
                    reads++
                    isFailing
                }
            val vm = open()
            val trend = vm.state.value.trend
            isFailing = true
            passTo("2026-11-16T05:00:00Z")
            val readsBefore = reads
            val seen = record(vm)

            resume(vm)

            assertEquals(readsBefore + 1, reads)
            assertTrue(seen.all { it.trend == trend })
        }

    @Test
    fun `Resumed after a budget error loads the budget again`() =
        runTest(mainRule.dispatcher) {
            seedExpense()
            budgets.stored["t1"] = testBudget("t1", november)
            var isFailing = true
            val flaky =
                object : BudgetRepository by budgets {
                    override fun observeUpTo(month: YearMonth): Flow<List<Budget>> =
                        flow {
                            if (isFailing) throw disk
                            emitAll(budgets.observeUpTo(month))
                        }
                }
            val vm = open(budgetSource = flaky)
            assertEquals(MonthBudget(november, null), vm.state.value.budget)
            val seen = record(vm)

            isFailing = false
            resume(vm)

            assertNotNull(
                vm.state.value.budget
                    ?.total,
            )
            seen.assertReportStays()
        }
}

/** The has-transactions flow answers, then fails when [failure] completes: a failure after data is on screen. */
private class GatedHasTransactions(
    private val inner: FakeTransactionRepository,
) : TransactionRepository by inner {
    val failure = CompletableDeferred<Unit>()
    var subscriptions = 0

    override fun observeHasTransactions(): Flow<Boolean> =
        channelFlow {
            subscriptions++
            launch {
                failure.await()
                throw StorageException(SQLiteException("disk"))
            }
            inner.observeHasTransactions().collect { send(it) }
        }
}
