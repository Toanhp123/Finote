package io.github.toanhp123.finote.ui.overview

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.GatedCategories
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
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
import java.time.Instant
import java.time.YearMonth

/** Storage failures: the error state, the Retry, and the same-key rule that keeps data on a reload failure. */
@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModelLoadFailureTest : OverviewViewModelTestBase() {
    @Test
    fun `storage error sets hasError and another month retries`() =
        runTest(mainRule.dispatcher) {
            transactions.failObserve = StorageException(SQLiteException("disk"))
            val vm = open()
            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
            assertNull(vm.state.value.report)

            transactions.failObserve = null
            vm.onIntent(OverviewIntent.PreviousMonth)
            advanceUntilIdle()

            assertFalse(vm.state.value.hasError)
            assertEquals(
                YearMonth.of(2026, 10),
                vm.state.value.report
                    ?.month,
            )
        }

    @Test
    fun `retry after a storage error shows the data`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            transactions.failObserve = StorageException(SQLiteException("disk"))
            val vm = open()
            assertTrue(vm.state.value.hasError)

            transactions.failObserve = null
            vm.onIntent(OverviewIntent.RetryClicked)
            advanceUntilIdle()

            val state = vm.state.value
            assertFalse(state.hasError)
            assertFalse(state.isLoading)
            assertEquals(10_000L, state.report?.expense)
        }

    @Test
    fun `retry while storage still fails keeps the error state`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            transactions.failObserve = StorageException(SQLiteException("disk"))
            val vm = open()

            vm.onIntent(OverviewIntent.RetryClicked)
            advanceUntilIdle()
            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
            assertNull(vm.state.value.report)

            transactions.failObserve = null
            vm.onIntent(OverviewIntent.RetryClicked)
            advanceUntilIdle()
            assertFalse(vm.state.value.hasError)
            assertEquals(
                10_000L,
                vm.state.value.report
                    ?.expense,
            )
        }

    @Test
    fun `retry restarts the has-transactions source`() =
        runTest(mainRule.dispatcher) {
            transactions.failHasTransactions = StorageException(SQLiteException("disk"))
            val vm = open()
            assertTrue(vm.state.value.hasError)
            assertEquals(1, transactions.hasTransactionsSubscriptions)

            transactions.failHasTransactions = null
            vm.onIntent(OverviewIntent.RetryClicked)
            advanceUntilIdle()

            assertEquals(2, transactions.hasTransactionsSubscriptions)
            assertFalse(vm.state.value.hasError)
            assertNotNull(vm.state.value.report)
        }

    // The day rolls on inside the same month, so the resume subscribes the month again and storage fails.
    private fun TestScope.failSameMonthReload(vm: OverviewViewModel) {
        transactions.failObserve = StorageException(SQLiteException("disk"))
        clock.now = Instant.parse("2026-11-16T05:00:00Z")
        vm.onIntent(OverviewIntent.Resumed)
        advanceUntilIdle()
    }

    @Test
    fun `failed load of a new month shows the error state, not the old month`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val vm = open()
            assertEquals(
                10_000L,
                vm.state.value.report
                    ?.expense,
            )

            transactions.failObserve = StorageException(SQLiteException("disk"))
            vm.onIntent(OverviewIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(YearMonth.of(2026, 10), vm.state.value.month)
            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
            assertNull(vm.state.value.report)
            vm.effects.test { expectNoEvents() }
        }

    @Test
    fun `same-month reload failure keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val vm = open()

            vm.effects.test {
                failSameMonthReload(vm)

                assertEquals(
                    10_000L,
                    vm.state.value.report
                        ?.expense,
                )
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(OverviewEffect.LoadFailed, awaitItem())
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
                listed.failObserve = StorageException(SQLiteException("disk"))
                listed.notifyChanged()
                advanceUntilIdle()

                assertNotNull(vm.state.value.report)
                assertFalse(vm.state.value.hasError)
                assertEquals(OverviewEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `has-transactions failure after data keeps the report`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val gated = GatedHasTransactions(transactions)
            val vm = open(hasTransactionsSource = gated)

            vm.effects.test {
                gated.failure.complete(Unit)
                advanceUntilIdle()

                assertEquals(
                    10_000L,
                    vm.state.value.report
                        ?.expense,
                )
                assertFalse(vm.state.value.hasError)
                assertEquals(OverviewEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `snackbar retry after LoadFailed re-subscribes and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val vm = open()

            vm.effects.test {
                failSameMonthReload(vm)
                assertEquals(
                    10_000L,
                    vm.state.value.report
                        ?.expense,
                )
                assertEquals(OverviewEffect.LoadFailed, awaitItem())
                val subscriptions = transactions.observedAccountIds.size

                transactions.failObserve = null
                transactions.transactionsFlow.value += expense("b", 5_000, "2026-11-04T05:00:00Z")
                vm.onIntent(OverviewIntent.RetryClicked)
                advanceUntilIdle()

                assertTrue(transactions.observedAccountIds.size > subscriptions)
                assertEquals(
                    15_000L,
                    vm.state.value.report
                        ?.expense,
                )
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
                listed.failObserve = StorageException(SQLiteException("disk"))
                listed.notifyChanged()
                advanceUntilIdle()
                assertEquals(OverviewEffect.LoadFailed, awaitItem())

                listed.failObserve = null
                vm.onIntent(OverviewIntent.PreviousMonth)
                advanceUntilIdle()

                assertEquals(YearMonth.of(2026, 10), vm.state.value.month)
                assertFalse(vm.state.value.isLoading)
                assertFalse(vm.state.value.hasError)
                assertEquals(
                    7_000L,
                    vm.state.value.report
                        ?.expense,
                )
            }
        }

    @Test
    fun `moving to another month after a failed first load shows that month`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("b", 7_000, "2026-10-03T05:00:00Z"))
            val listed = FakeCategoryRepository()
            listed.failObserve = StorageException(SQLiteException("disk"))
            val vm = open(listedCategories = listed)
            assertTrue(vm.state.value.hasError)

            listed.failObserve = null
            vm.onIntent(OverviewIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(YearMonth.of(2026, 10), vm.state.value.month)
            assertFalse(vm.state.value.isLoading)
            assertFalse(vm.state.value.hasError)
            assertEquals(
                7_000L,
                vm.state.value.report
                    ?.expense,
            )
        }

    @Test
    fun `a new attempt that fails after an unused LoadFailed sends LoadFailed again`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val vm = open()

            vm.effects.test {
                failSameMonthReload(vm)
                assertEquals(OverviewEffect.LoadFailed, awaitItem())

                // The snackbar timed out: no Retry. The next day re-subscribes the month and storage still fails.
                clock.now = Instant.parse("2026-11-17T05:00:00Z")
                vm.onIntent(OverviewIntent.Resumed)
                advanceUntilIdle()

                assertEquals(OverviewEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `one failure that reaches both catches sends LoadFailed once`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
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

                assertEquals(OverviewEffect.LoadFailed, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `a categories change after LoadFailed keeps the snackbar retry working`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val vm = open()

            vm.effects.test {
                failSameMonthReload(vm)
                assertEquals(OverviewEffect.LoadFailed, awaitItem())

                // The list re-pairs with the same report: not a fresh load, so the Retry must still restart.
                categories.stored["cat-1"] = testCategory("cat-1")
                categories.notifyChanged()
                advanceUntilIdle()
                transactions.failObserve = null
                transactions.transactionsFlow.value += expense("b", 5_000, "2026-11-04T05:00:00Z")
                vm.onIntent(OverviewIntent.RetryClicked)
                advanceUntilIdle()

                assertEquals(
                    15_000L,
                    vm.state.value.report
                        ?.expense,
                )
            }
        }

    @Test
    fun `snackbar retry that fails again keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val vm = open()

            vm.effects.test {
                failSameMonthReload(vm)
                assertEquals(OverviewEffect.LoadFailed, awaitItem())

                // Storage still fails: the Retry runs again, and the report on screen must stay.
                vm.onIntent(OverviewIntent.RetryClicked)
                advanceUntilIdle()

                assertEquals(
                    10_000L,
                    vm.state.value.report
                        ?.expense,
                )
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(OverviewEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `resume after an unused LoadFailed restarts the load and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val vm = open()

            vm.effects.test {
                failSameMonthReload(vm)
                assertEquals(OverviewEffect.LoadFailed, awaitItem())

                // A page opened over the screen cancelled the snackbar; the user comes back with no Retry pressed.
                transactions.failObserve = null
                transactions.transactionsFlow.value += expense("b", 5_000, "2026-11-04T05:00:00Z")
                vm.onIntent(OverviewIntent.Resumed)
                advanceUntilIdle()

                assertEquals(
                    15_000L,
                    vm.state.value.report
                        ?.expense,
                )
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `resume restart that fails again keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val vm = open()

            vm.effects.test {
                failSameMonthReload(vm)
                assertEquals(OverviewEffect.LoadFailed, awaitItem())

                // Storage still fails when the user comes back.
                vm.onIntent(OverviewIntent.Resumed)
                advanceUntilIdle()

                assertEquals(
                    10_000L,
                    vm.state.value.report
                        ?.expense,
                )
                assertFalse(vm.state.value.hasError)
                assertEquals(OverviewEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `has-transactions failure after data keeps the net worth card`() =
        runTest(mainRule.dispatcher) {
            seedNetWorth()
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val gated = GatedHasTransactions(transactions)
            val vm = open(hasTransactionsSource = gated)
            assertEquals(
                NetWorthCardUi.Shown(1_500_000, 500_000, listOf(1_000_000, 1_500_000)),
                vm.state.value.netWorth,
            )

            vm.effects.test {
                gated.failure.complete(Unit)
                advanceUntilIdle()

                assertEquals(
                    NetWorthCardUi.Shown(1_500_000, 500_000, listOf(1_000_000, 1_500_000)),
                    vm.state.value.netWorth,
                )
                assertEquals(OverviewEffect.LoadFailed, awaitItem())
            }
        }
}

/** The has-transactions flow answers, then fails when [failure] completes: a failure after data is on screen. */
private class GatedHasTransactions(
    private val inner: FakeTransactionRepository,
) : TransactionRepository by inner {
    val failure = CompletableDeferred<Unit>()

    override fun observeHasTransactions(): Flow<Boolean> =
        channelFlow {
            launch {
                failure.await()
                throw StorageException(SQLiteException("disk"))
            }
            inner.observeHasTransactions().collect { send(it) }
        }
}
