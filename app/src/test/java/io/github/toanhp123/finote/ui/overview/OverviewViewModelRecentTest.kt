package io.github.toanhp123.finote.ui.overview

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.notification.model.ParserRule
import io.github.toanhp123.finote.domain.notification.repository.ParserRuleRepository
import io.github.toanhp123.finote.domain.notification.testRule
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** The recent rows, the accounts and their bank names Overview loads next to the report. */
@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModelRecentTest : OverviewViewModelTestBase() {
    private val disk = StorageException(SQLiteException("disk"))

    private fun failingRecent() =
        object : TransactionRepository by transactions {
            override fun observeRecent(
                limit: Int,
                endExclusive: Long,
            ): Flow<List<Transaction>> = flow { throw disk }
        }

    @Test
    fun `recent shows the newest rows up to today, whatever their month`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value =
                listOf(
                    expense("o", 1_000, "2026-10-05T05:00:00Z"),
                    expense("n", 2_000, "2026-11-03T05:00:00Z"),
                )

            assertEquals(
                listOf("n", "o"),
                open()
                    .state.value.recent
                    .map { it.id },
            )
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
    fun `retry restarts recent`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("n", 2_000, "2026-11-03T05:00:00Z"))
            transactions.failObserve = disk
            val vm = open()
            assertTrue(vm.state.value.hasError)
            assertTrue(
                vm.state.value.recent
                    .isEmpty(),
            )

            transactions.failObserve = null
            vm.onIntent(OverviewIntent.RetryClicked)
            advanceUntilIdle()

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

    private var isFailing = true

    private fun flakyRecent() =
        object : TransactionRepository by transactions {
            var subscriptions = 0

            override fun observeRecent(
                limit: Int,
                endExclusive: Long,
            ): Flow<List<Transaction>> =
                flow {
                    subscriptions++
                    if (isFailing) throw disk
                    emitAll(transactions.observeRecent(limit, endExclusive))
                }
        }

    @Test
    fun `Resumed after a recent error loads the rows again`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("n", 2_000, "2026-11-03T05:00:00Z"))
            recentSource = flakyRecent()
            val vm = open()
            assertTrue(
                vm.state.value.recent
                    .isEmpty(),
            )
            val seen = record(vm)

            isFailing = false
            resume(vm)

            assertEquals(
                listOf("n"),
                vm.state.value.recent
                    .map { it.id },
            )
            seen.assertReportStays()
        }

    @Test
    fun `a block that fails again is tried once per resume`() =
        runTest(mainRule.dispatcher) {
            val source = flakyRecent()
            recentSource = source
            val vm = open()
            assertEquals(1, source.subscriptions)

            resume(vm)
            assertEquals(2, source.subscriptions)

            resume(vm)
            assertEquals(3, source.subscriptions)
        }

    @Test
    fun `Resumed after an accounts error loads the accounts again`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["a"] = testAccount(id = "a")
            accountsSource =
                object : AccountRepository by accounts {
                    override fun observeAccounts(): Flow<List<Account>> =
                        flow {
                            if (isFailing) throw disk
                            emitAll(accounts.observeAccounts())
                        }
                }
            val vm = open()
            assertNull(vm.state.value.accounts)
            val seen = record(vm)

            isFailing = false
            resume(vm)

            assertEquals(
                listOf("a"),
                vm.state.value.accounts
                    ?.map { it.id },
            )
            seen.assertReportStays()
        }

    private fun rulesReading(flow: Flow<List<ParserRule>>) =
        object : ParserRuleRepository by rules {
            override fun observeRules(): Flow<List<ParserRule>> = flow
        }

    @Test
    fun `bank names come from the parser rules`() =
        runTest(mainRule.dispatcher) {
            rules.stored.value = listOf(testRule(id = "1", packageName = "pkg.a", bankName = "Alpha"))

            assertEquals(mapOf("pkg.a" to "Alpha"), open().state.value.bankNames)
        }

    @Test
    fun `a failed first read of the bank names gives an empty map, the accounts and no message`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["a"] = testAccount(id = "a")
            rulesSource = rulesReading(flow { throw disk })
            val vm = open()

            vm.effects.test {
                assertEquals(emptyMap<String, String>(), vm.state.value.bankNames)
                assertEquals(
                    listOf("a"),
                    vm.state.value.accounts
                        ?.map { it.id },
                )
                assertFalse(vm.state.value.hasError)
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a later failure keeps the bank names already read`() =
        runTest(mainRule.dispatcher) {
            val alpha = testRule(id = "1", packageName = "pkg.a", bankName = "Alpha")
            rulesSource =
                rulesReading(
                    flow {
                        emit(listOf(alpha))
                        throw disk
                    },
                )

            assertEquals(mapOf("pkg.a" to "Alpha"), open().state.value.bankNames)
        }

    @Test
    fun `bank names that never answer stay unread and do not hold back the accounts`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["a"] = testAccount(id = "a")
            rulesSource = rulesReading(flow { awaitCancellation() })

            val state = open().state.value

            assertNull(state.bankNames)
            assertEquals(listOf("a"), state.accounts?.map { it.id })
        }

    @Test
    fun `an account card and the heading ask to open their page`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.effects.test {
                vm.onIntent(OverviewIntent.AccountClicked("a"))
                assertEquals(OverviewEffect.OpenAccount("a"), awaitItem())
                vm.onIntent(OverviewIntent.AccountsClicked)
                assertEquals(OverviewEffect.OpenAccounts, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }
}
