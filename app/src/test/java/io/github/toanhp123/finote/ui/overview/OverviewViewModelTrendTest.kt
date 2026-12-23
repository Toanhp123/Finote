package io.github.toanhp123.finote.ui.overview

import androidx.lifecycle.SavedStateHandle
import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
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

/** The trend, the recent rows and the accounts the redesigned Overview loads next to the report. */
@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModelTrendTest : OverviewViewModelTestBase() {
    private val september = november.minusMonths(2)
    private val october = november.minusMonths(1)
    private val disk = StorageException(SQLiteException("disk"))

    private fun failingRecent() =
        object : TransactionRepository by transactions {
            override fun observeRecent(
                limit: Int,
                endExclusive: Long,
            ): Flow<List<Transaction>> = flow { throw disk }
        }

    private fun failingTrend() =
        object : TransactionRepository by transactions {
            override fun observeTransactionsBetween(
                startInclusive: Long,
                endExclusive: Long,
            ): Flow<List<Transaction>> = flow { throw disk }
        }

    @Test
    fun `trend follows the viewed month`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value =
                listOf(
                    expense("s", 1_000, "2026-09-10T05:00:00Z"),
                    expense("n", 2_000, "2026-11-03T05:00:00Z"),
                )
            val vm = open()
            assertEquals(
                listOf(september, october, november),
                vm.state.value.trend
                    .map { it.month },
            )

            vm.onIntent(OverviewIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(
                listOf(september, october),
                vm.state.value.trend
                    .map { it.month },
            )
        }

    @Test
    fun `a trend error hides the block silently`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("n", 2_000, "2026-11-03T05:00:00Z"))
            trendSource = failingTrend()
            val vm = open()

            vm.effects.test {
                assertTrue(
                    vm.state.value.trend
                        .isEmpty(),
                )
                assertFalse(vm.state.value.hasError)
                assertNotNull(vm.state.value.report)
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `recent only in the current month`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value =
                listOf(
                    expense("o", 1_000, "2026-10-05T05:00:00Z"),
                    expense("n", 2_000, "2026-11-03T05:00:00Z"),
                )
            val vm = open(SavedStateHandle(mapOf("month" to october.toString())))
            assertTrue(
                vm.state.value.recent
                    .isEmpty(),
            )
            assertEquals(0, transactions.recentSubscriptions)

            vm.onIntent(OverviewIntent.NextMonth)
            advanceUntilIdle()
            // The newest rows up to today, whatever their month.
            assertEquals(
                listOf("n", "o"),
                vm.state.value.recent
                    .map { it.id },
            )
            assertEquals(1, transactions.recentSubscriptions)

            vm.onIntent(OverviewIntent.PreviousMonth)
            advanceUntilIdle()
            assertTrue(
                vm.state.value.recent
                    .isEmpty(),
            )
            assertEquals(1, transactions.recentSubscriptions)
        }

    @Test
    fun `recent re-subscribes on a day change`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value =
                listOf(
                    expense("r3", 1_000, "2026-11-03T05:00:00Z"),
                    expense("r16", 2_000, "2026-11-16T05:00:00Z"),
                )
            val vm = open()
            assertEquals(
                listOf("r3"),
                vm.state.value.recent
                    .map { it.id },
            )

            clock.now = Instant.parse("2026-11-16T05:00:00Z")
            currentDay.refresh()
            advanceUntilIdle()

            assertEquals(
                listOf("r16", "r3"),
                vm.state.value.recent
                    .map { it.id },
            )
        }

    @Test
    fun `a recent error hides the block silently`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("n", 2_000, "2026-11-03T05:00:00Z"))
            recentSource = failingRecent()
            val vm = open()

            vm.effects.test {
                assertTrue(
                    vm.state.value.recent
                        .isEmpty(),
                )
                assertFalse(vm.state.value.hasError)
                assertNotNull(vm.state.value.report)
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `recent holds the three newest rows`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value =
                listOf(
                    expense("r1", 1_000, "2026-11-01T05:00:00Z"),
                    expense("r2", 1_000, "2026-11-02T05:00:00Z"),
                    expense("r3", 1_000, "2026-11-03T05:00:00Z"),
                    expense("r4", 1_000, "2026-11-04T05:00:00Z"),
                )

            assertEquals(
                listOf("r4", "r3", "r2"),
                open()
                    .state.value.recent
                    .map { it.id },
            )
        }

    @Test
    fun `a month move empties the trend until the new month answers`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value =
                listOf(
                    expense("s", 1_000, "2026-09-10T05:00:00Z"),
                    expense("n", 2_000, "2026-11-03T05:00:00Z"),
                )
            val gate = CompletableDeferred<Unit>()
            var isHeld = false
            trendSource =
                object : TransactionRepository by transactions {
                    override fun observeTransactionsBetween(
                        startInclusive: Long,
                        endExclusive: Long,
                    ): Flow<List<Transaction>> =
                        transactions
                            .observeTransactionsBetween(startInclusive, endExclusive)
                            .onStart { if (isHeld) gate.await() }
                }
            val vm = open()
            assertEquals(
                november,
                vm.state.value.trend
                    .last()
                    .month,
            )

            isHeld = true
            vm.onIntent(OverviewIntent.PreviousMonth)
            advanceUntilIdle()
            assertTrue(
                vm.state.value.trend
                    .isEmpty(),
            )

            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(
                october,
                vm.state.value.trend
                    .last()
                    .month,
            )
        }

    @Test
    fun `column select and reset`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            assertNull(vm.state.value.selectedMonth)

            vm.onIntent(OverviewIntent.ColumnSelected(september))
            assertEquals(september, vm.state.value.selectedMonth)

            vm.onIntent(OverviewIntent.PreviousMonth)
            advanceUntilIdle()
            assertNull(vm.state.value.selectedMonth)
        }

    @Test
    fun `retry restarts trend and recent`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("n", 2_000, "2026-11-03T05:00:00Z"))
            transactions.failObserve = disk
            val vm = open()
            assertTrue(vm.state.value.hasError)
            assertTrue(
                vm.state.value.trend
                    .isEmpty(),
            )
            assertTrue(
                vm.state.value.recent
                    .isEmpty(),
            )

            transactions.failObserve = null
            vm.onIntent(OverviewIntent.RetryClicked)
            advanceUntilIdle()

            assertEquals(
                listOf(november),
                vm.state.value.trend
                    .map { it.month },
            )
            assertEquals(
                listOf("n"),
                vm.state.value.recent
                    .map { it.id },
            )
        }

    @Test
    fun `accounts are loaded once and an accounts error hides them silently`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["a"] = testAccount(id = "a")
            assertEquals(
                listOf("a"),
                open()
                    .state.value.accounts
                    ?.map { it.id },
            )

            accountsSource =
                object : AccountRepository by accounts {
                    override fun observeAccounts(): Flow<List<Account>> = flow { throw disk }
                }
            val vm = open()

            vm.effects.test {
                // Null, not empty: the screen then hides the recent rows instead of naming every account "deleted".
                assertNull(vm.state.value.accounts)
                assertFalse(vm.state.value.hasError)
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a new day computes the trend again`() =
        runTest(mainRule.dispatcher) {
            var reads = 0
            trendSource =
                object : TransactionRepository by transactions {
                    override fun observeTransactionsBetween(
                        startInclusive: Long,
                        endExclusive: Long,
                    ): Flow<List<Transaction>> =
                        transactions.observeTransactionsBetween(startInclusive, endExclusive).onStart { reads++ }
                }
            open()
            assertEquals(1, reads)

            clock.now = Instant.parse("2026-11-16T05:00:00Z")
            currentDay.refresh()
            advanceUntilIdle()

            assertEquals(2, reads)
        }

    @Test
    fun `a new day whose trend read fails keeps the trend on screen`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("n", 2_000, "2026-11-03T05:00:00Z"))
            var isFailing = false
            trendSource =
                object : TransactionRepository by transactions {
                    override fun observeTransactionsBetween(
                        startInclusive: Long,
                        endExclusive: Long,
                    ): Flow<List<Transaction>> =
                        transactions
                            .observeTransactionsBetween(startInclusive, endExclusive)
                            .onStart { if (isFailing) throw disk }
                }
            val vm = open()

            isFailing = true
            clock.now = Instant.parse("2026-11-16T05:00:00Z")
            currentDay.refresh()
            advanceUntilIdle()

            assertEquals(
                listOf(november),
                vm.state.value.trend
                    .map { it.month },
            )
        }
}
