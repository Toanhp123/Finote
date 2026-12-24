package io.github.toanhp123.finote.data.transaction.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.category
import io.github.toanhp123.finote.data.database.transaction
import io.github.toanhp123.finote.data.transaction.local.entity.TransactionEntity
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class TransactionRepositoryRefundTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-15T00:00:00Z"), ZoneOffset.UTC)
    private val dao get() = dbRule.db.transactionDao()
    private lateinit var repo: TransactionRepositoryImpl

    @Before
    fun setUp() =
        runTest {
            repo = TransactionRepositoryImpl(dbRule.db, clock)
            dbRule.db.accountDao().insert(account(id = "acc-1"))
            dbRule.db.categoryDao().insert(category(id = "cat-1"))
            dbRule.db.categoryDao().insert(category(id = "cat-2"))
        }

    private suspend fun spend(
        id: String,
        amount: Long = 100_000L,
        timestamp: Long = DAY * 10,
        type: TransactionType = TransactionType.EXPENSE,
        deletedAt: Long? = null,
    ) = dao.insert(
        transaction(id = id, type = type, timestamp = timestamp).copy(amount = amount, deletedAt = deletedAt),
    )

    private suspend fun refund(
        id: String,
        original: String,
        amount: Long = 30_000L,
        timestamp: Long = DAY * 11,
        deletedAt: Long? = null,
        categoryId: String? = null,
    ) = dao.insert(
        transaction(id = id, type = TransactionType.REFUND, timestamp = timestamp, categoryId = categoryId)
            .copy(amount = amount, deletedAt = deletedAt, refundForTransactionId = original),
    )

    private suspend fun candidates(
        refundId: String = "r-new",
        amount: Long = 10_000L,
        from: Long = 0L,
        to: Long = DAY * 30,
    ) = repo.getRefundCandidates(refundId, amount, from, to).map { it.id }

    @Test
    fun `linked refunds skip deleted ones`() =
        runTest {
            spend("s1")
            refund("r1", "s1", timestamp = DAY * 11)
            refund("r2", "s1", timestamp = DAY * 12)
            refund("r3", "s1", deletedAt = 5L)
            refund("r4", "other")

            assertEquals(listOf("r2", "r1"), repo.getLinkedRefunds("s1").map { it.id })
        }

    @Test
    fun `candidates hide a spend with no room left`() =
        runTest {
            spend("full", amount = 100_000L)
            refund("r1", "full", amount = 100_000L)
            spend("part", amount = 100_000L)
            refund("r2", "part", amount = 90_000L)

            assertEquals(listOf("part"), candidates(amount = 10_000L))
            assertEquals(emptyList<String>(), candidates(amount = 10_001L))
        }

    @Test
    fun `candidates count room without the edited refund`() =
        runTest {
            spend("s1", amount = 100_000L)
            refund("r1", "s1", amount = 100_000L)

            assertEquals(emptyList<String>(), candidates(refundId = "other", amount = 50_000L))
            assertEquals(listOf("s1"), candidates(refundId = "r1", amount = 100_000L))
        }

    @Test
    fun `candidates exclude the refund row itself`() =
        runTest {
            spend("s1")
            spend("self")

            assertEquals(listOf("s1"), candidates(refundId = "self"))
        }

    @Test
    fun `candidates respect the window`() =
        runTest {
            spend("before", timestamp = DAY * 5 - 1)
            spend("start", timestamp = DAY * 5)
            spend("end", timestamp = DAY * 20)
            spend("after", timestamp = DAY * 20 + 1)

            assertEquals(listOf("end", "start"), candidates(from = DAY * 5, to = DAY * 20))
        }

    @Test
    fun `candidates exclude income, transfers and deleted spends`() =
        runTest {
            spend("s1")
            spend("inc", type = TransactionType.INCOME)
            spend("tr", type = TransactionType.TRANSFER)
            spend("ref", type = TransactionType.REFUND)
            spend("del", deletedAt = 5L)

            assertEquals(listOf("s1"), candidates())
        }

    @Test
    fun `sync linked refunds rewrites category and flag of live refunds only`() =
        runTest {
            refund("live", "s1", categoryId = "cat-1")
            refund("gone", "s1", categoryId = "cat-1", deletedAt = 5L)
            refund("else", "s2", categoryId = "cat-1")

            repo.syncLinkedRefunds("s1", "cat-2", isExcludedFromAnalytics = false, now = 99L)

            val live = checkNotNull(dao.getById("live"))
            assertEquals("cat-2", live.categoryId)
            assertFalse(live.isExcludedFromAnalytics)
            assertEquals(99L, live.updatedAt)
            assertUntouched("gone")
            assertUntouched("else")
        }

    @Test
    fun `set linked refund category keeps updatedAt`() =
        runTest {
            refund("live", "s1")
            refund("gone", "s1", deletedAt = 5L)
            val before = checkNotNull(dao.getById("live"))

            dao.setLinkedRefundCategory("s1", "cat-2")

            val after = checkNotNull(dao.getById("live"))
            assertEquals("cat-2", after.categoryId)
            assertEquals(before.updatedAt, after.updatedAt)
            assertTrue(checkNotNull(dao.getById("gone")).categoryId == null)
        }

    @Test
    fun `unlinkRefunds clears the link and keeps the balance`() =
        runTest {
            spend("s1")
            refund("r1", "s1")
            refund("r2", "s1")
            val balance = checkNotNull(dbRule.db.accountDao().getById("acc-1")).currentBalance

            repo.unlinkRefunds(emptySet(), now = 98L)
            repo.unlinkRefunds(setOf("r1"), now = 99L)

            val row = checkNotNull(dao.getById("r1"))
            assertNull(row.refundForTransactionId)
            assertFalse(row.isExcludedFromAnalytics)
            assertEquals(99L, row.updatedAt)
            val kept = checkNotNull(dao.getById("r2"))
            assertEquals("s1", kept.refundForTransactionId)
            assertTrue(kept.isExcludedFromAnalytics)
            assertEquals(balance, checkNotNull(dbRule.db.accountDao().getById("acc-1")).currentBalance)
        }

    private suspend fun assertUntouched(id: String) {
        val row: TransactionEntity = checkNotNull(dao.getById(id))
        assertEquals(1_700_000_000_000L, row.updatedAt)
        assertTrue(row.isExcludedFromAnalytics)
    }

    private companion object {
        const val DAY = 86_400_000L
    }
}
