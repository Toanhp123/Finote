package io.github.toanhp123.finote.data.transaction.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.transactions.logic.reconcileBalance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class TransactionRepositoryReconcileTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-15T00:00:00Z"), ZoneOffset.UTC)
    private lateinit var repo: TransactionRepositoryImpl

    @Before
    fun setUp() =
        runTest {
            repo = TransactionRepositoryImpl(dbRule.db, clock)
            dbRule.db.accountDao().insert(
                account(id = "acc-1", currentBalance = 1_000_000L).copy(isInitialized = false),
            )
        }

    private suspend fun stored() = checkNotNull(dbRule.db.accountDao().getById("acc-1"))

    @Test
    fun `zero difference locks a provisional account and books nothing`() =
        runTest {
            assertNull(repo.reconcile("adj-1", "acc-1", 1_000_000L, clock.millis()))

            assertTrue(stored().isInitialized)
            assertEquals(
                0,
                dbRule.db
                    .transactionDao()
                    .observeTransactions(null)
                    .first()
                    .size,
            )
        }

    @Test
    fun `non-zero difference books one adjustment and locks`() =
        runTest {
            assertFalse(stored().isInitialized)

            val tx = repo.reconcile("adj-1", "acc-1", 1_200_000L, clock.millis())

            assertEquals(TransactionType.ADJUSTMENT, tx?.type)
            assertEquals(AdjustmentDirection.IN, tx?.adjustmentDirection)
            assertEquals(200_000L, tx?.amount)
            assertTrue(stored().isInitialized)
            assertEquals(1_200_000L, stored().currentBalance)
        }

    @Test
    fun `reconcile ignores future rows`() =
        runTest {
            repo.add(domainTx(at = "2027-01-10T00:00:00Z"))

            assertNull(repo.reconcile("adj-1", "acc-1", 1_000_000L, clock.millis()))
            assertEquals(1_000_000L, stored().currentBalance)
        }

    /** A counted row whose effect is missing from the stored balance: what a day change leaves behind. */
    private suspend fun makeBalanceStale() {
        repo.add(domainTx(at = "2026-11-10T00:00:00Z"))
        dbRule.db.accountDao().update(stored().copy(currentBalance = 1_000_000L))
    }

    @Test
    fun `reconcile rebuilds a stale balance first`() =
        runTest {
            makeBalanceStale()

            val tx = repo.reconcile("adj-1", "acc-1", 900_000L, clock.millis())

            assertEquals(AdjustmentDirection.IN, tx?.adjustmentDirection)
            assertEquals(100_000L, tx?.amount)
            assertEquals(900_000L, stored().currentBalance)
        }

    @Test
    fun `zero difference on a stale provisional account keeps the fresh balance`() =
        runTest {
            makeBalanceStale()
            assertFalse(stored().isInitialized)

            assertNull(repo.reconcile("adj-1", "acc-1", 800_000L, clock.millis()))

            assertEquals(800_000L, stored().currentBalance)
            assertTrue(stored().isInitialized)
        }

    @Test
    fun `card reconcile of debt clears the drift`() =
        runTest {
            dbRule.db.accountDao().insert(
                account(id = "card", type = AccountType.CREDIT_CARD, currentBalance = -1_000_000L)
                    .copy(creditLimit = 5_000_000L),
            )
            // The bank says the debt is 1,200,000 after a 100,000 spend: another 100,000 spend was missed.
            repo.add(domainTx(accountId = "card", amount = 100_000L).copy(postBalance = -1_200_000L))
            assertNotNull(repo.getDriftKey("card"))

            val typed = checkNotNull(reconcileBalance(1_200_000L, AccountType.CREDIT_CARD))
            val adjustment = repo.reconcile("adj-1", "card", typed, clock.millis())

            assertEquals(AdjustmentDirection.OUT, adjustment?.adjustmentDirection)
            assertEquals(100_000L, adjustment?.amount)
            assertEquals(
                -1_200_000L,
                dbRule.db
                    .accountDao()
                    .getById("card")
                    ?.currentBalance,
            )
            assertNull(repo.getDriftKey("card"))
        }
}
