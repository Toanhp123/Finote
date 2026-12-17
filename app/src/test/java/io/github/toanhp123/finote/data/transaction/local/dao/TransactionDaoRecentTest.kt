package io.github.toanhp123.finote.data.transaction.local.dao

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.transaction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransactionDaoRecentTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val dao get() = dbRule.db.transactionDao()

    private suspend fun seedAccount() = dbRule.db.accountDao().insert(account())

    @Test
    fun `limit caps the rows`() =
        runTest {
            seedAccount()
            dao.insert(transaction(id = "tx-1", timestamp = 1_000L))
            dao.insert(transaction(id = "tx-2", timestamp = 2_000L))
            dao.insert(transaction(id = "tx-3", timestamp = 3_000L))
            assertEquals(listOf("tx-3", "tx-2"), dao.observeRecent(2, 10_000L).first().map { it.id })
        }

    @Test
    fun `order is timestamp, createdAt, id descending`() =
        runTest {
            seedAccount()
            dao.insert(transaction(id = "t-old", timestamp = 1_000L).copy(createdAt = 9_000L))
            dao.insert(transaction(id = "t-early", timestamp = 2_000L).copy(createdAt = 1_000L))
            dao.insert(transaction(id = "t-late", timestamp = 2_000L).copy(createdAt = 2_000L))
            dao.insert(transaction(id = "t-a", timestamp = 3_000L))
            dao.insert(transaction(id = "t-b", timestamp = 3_000L))
            val ids = dao.observeRecent(10, 10_000L).first().map { it.id }
            assertEquals(listOf("t-b", "t-a", "t-late", "t-early", "t-old"), ids)
        }

    @Test
    fun `a deleted row is skipped`() =
        runTest {
            seedAccount()
            dao.insert(transaction(id = "tx-live", timestamp = 1_000L))
            dao.insert(transaction(id = "tx-gone", timestamp = 2_000L).copy(deletedAt = 1L))
            assertEquals(listOf("tx-live"), dao.observeRecent(10, 10_000L).first().map { it.id })
        }

    @Test
    fun `a row at or after endExclusive is skipped`() =
        runTest {
            seedAccount()
            dao.insert(transaction(id = "tx-before", timestamp = 1_999L))
            dao.insert(transaction(id = "tx-at", timestamp = 2_000L))
            dao.insert(transaction(id = "tx-after", timestamp = 2_001L))
            assertEquals(listOf("tx-before"), dao.observeRecent(10, 2_000L).first().map { it.id })
        }

    @Test
    fun `an excluded-from-analytics row shows`() =
        runTest {
            seedAccount()
            // The fixture row is excluded from analytics by default.
            dao.insert(transaction(id = "tx-excluded", timestamp = 1_000L))
            assertEquals(listOf("tx-excluded"), dao.observeRecent(10, 10_000L).first().map { it.id })
        }

    @Test
    fun `a row inserted after subscribing is emitted`() =
        runTest {
            seedAccount()
            dao.observeRecent(10, 10_000L).test {
                assertEquals(emptyList<String>(), awaitItem().map { it.id })
                dao.insert(transaction(id = "tx-new", timestamp = 1_000L))
                assertEquals(listOf("tx-new"), awaitItem().map { it.id })
                cancelAndIgnoreRemainingEvents()
            }
        }
}
