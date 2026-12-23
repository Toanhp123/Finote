package io.github.toanhp123.finote.domain.account.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.account.repository.AccountRepositoryImpl
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.transaction
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.domainTx
import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class RefreshBalancesUseCaseTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val clock = MutableClock(Instant.parse(NOV_15))
    private val cutoffs = FakeBalanceCutoffRepository()
    private val accounts by lazy { AccountRepositoryImpl(dbRule.db, clock) }
    private val transactions by lazy { TransactionRepositoryImpl(dbRule.db, clock) }
    private val refresh by lazy { RefreshBalancesUseCase(accounts, cutoffs, clock) }

    @Before
    fun setUp() =
        runTest {
            dbRule.db.accountDao().insert(account(id = "acc-1", currentBalance = 1_000_000L))
            dbRule.db.accountDao().insert(account(id = "acc-2", currentBalance = 1_000_000L))
            refresh()
        }

    private fun millis(iso: String) = Instant.parse(iso).toEpochMilli()

    private fun moveClock(iso: String) {
        clock.now = Instant.parse(iso)
    }

    private suspend fun rowOf(id: String) = checkNotNull(dbRule.db.accountDao().getById(id))

    private suspend fun balanceOf(id: String) = rowOf(id).currentBalance

    private suspend fun expense(
        accountId: String = "acc-1",
        at: String = "2026-11-16T12:00:00Z",
    ) = transactions.add(domainTx(id = "tx-$accountId", accountId = accountId, at = at))

    private fun refreshWith(onRebuild: (String) -> Unit): RefreshBalancesUseCase {
        val failing =
            object : AccountRepository by accounts {
                override suspend fun rebuildBalance(id: String) {
                    onRebuild(id)
                    accounts.rebuildBalance(id)
                }
            }
        return RefreshBalancesUseCase(failing, cutoffs, clock)
    }

    @Test
    fun `a row counts once its day comes`() =
        runTest {
            expense()
            assertEquals(1_000_000L, balanceOf("acc-1"))

            moveClock(NOV_16)
            refresh()

            assertEquals(800_000L, balanceOf("acc-1"))
            assertEquals(millis(NOV_17), cutoffs.stored)
        }

    @Test
    fun `a due transfer moves both accounts`() =
        runTest {
            transactions.add(
                domainTx(type = TransactionType.TRANSFER, amount = 300_000L, toAccountId = "acc-2", at = NOV_16),
            )

            moveClock(NOV_16)
            refresh()

            assertEquals(700_000L, balanceOf("acc-1"))
            assertEquals(1_300_000L, balanceOf("acc-2"))
        }

    @Test
    fun `an account with no row in the range is not written`() =
        runTest {
            expense()
            // A row outside the range must not pull acc-2 in.
            expense("acc-2", at = "2026-11-10T12:00:00Z")
            val before = rowOf("acc-2").updatedAt

            moveClock(NOV_16)
            refresh()

            assertEquals(before, rowOf("acc-2").updatedAt)
        }

    @Test
    fun `the same day writes nothing`() =
        runTest {
            expense()
            moveClock(NOV_16)
            refresh()
            val before = rowOf("acc-1").updatedAt

            moveClock("2026-11-16T01:00:00Z")
            refresh()

            assertEquals(before, rowOf("acc-1").updatedAt)
        }

    @Test
    fun `a clock set back takes the row out again`() =
        runTest {
            expense()
            moveClock(NOV_16)
            refresh()

            moveClock(NOV_15)
            refresh()

            assertEquals(1_000_000L, balanceOf("acc-1"))
        }

    @Test
    fun `nothing stored repairs an account that counted a future row`() =
        runTest {
            cutoffs.stored = null
            dbRule.db.transactionDao().insert(transaction(timestamp = millis("2026-12-01T00:00:00Z")))
            dbRule.db.accountDao().update(rowOf("acc-1").copy(currentBalance = 800_000L))

            refresh()

            assertEquals(1_000_000L, balanceOf("acc-1"))
        }

    @Test
    fun `midnight during the run stores the cutoff taken at the start`() =
        runTest {
            expense()
            moveClock(NOV_16)

            refreshWith { moveClock(NOV_17) }()

            assertEquals(millis(NOV_17), cutoffs.stored)
        }

    @Test
    fun `an account that throws does not stop the others`() =
        runTest {
            expense()
            expense("acc-2")
            moveClock(NOV_16)

            // An overflow, then the month cap.
            for (failure in listOf(ArithmeticException(), IllegalArgumentException())) {
                cutoffs.stored = millis(NOV_16)
                dbRule.db.accountDao().update(rowOf("acc-2").copy(currentBalance = 1_000_000L))

                refreshWith { if (it == "acc-1") throw failure }()

                assertEquals(800_000L, balanceOf("acc-2"))
                assertEquals(millis(NOV_17), cutoffs.stored)
            }
        }

    @Test
    fun `a storage error keeps the old cutoff`() =
        runTest {
            expense()
            moveClock(NOV_16)
            val failing = refreshWith { throw StorageException(IllegalStateException("disk")) }

            val failure = runCatching { failing() }.exceptionOrNull()

            assertTrue(failure.toString(), failure is StorageException)
            assertEquals(millis(NOV_16), cutoffs.stored)
        }

    @Test
    fun `a deleted account is skipped`() =
        runTest {
            expense("acc-2")
            dbRule.db.accountDao().update(rowOf("acc-2").copy(deletedAt = 1L))
            val before = rowOf("acc-2").updatedAt

            moveClock(NOV_16)
            refresh()

            assertEquals(before, rowOf("acc-2").updatedAt)
        }

    @Test
    fun `a background booking made with the clock ahead is repaired`() =
        runTest {
            // The worker refreshes before it books.
            moveClock("2026-11-18T00:00:00Z")
            refresh()
            expense(at = "2026-11-18T00:00:00Z")
            assertEquals(800_000L, balanceOf("acc-1"))

            moveClock(NOV_15)
            refresh()

            assertEquals(1_000_000L, balanceOf("acc-1"))
        }

    private companion object {
        const val NOV_15 = "2026-11-15T00:00:00Z"
        const val NOV_16 = "2026-11-16T00:00:00Z"
        const val NOV_17 = "2026-11-17T00:00:00Z"
    }
}
