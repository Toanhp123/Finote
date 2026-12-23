package io.github.toanhp123.finote.data.account.local.dao

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.account.local.entity.AccountEntity
import io.github.toanhp123.finote.data.account.local.entity.AccountIdentifierEntity
import io.github.toanhp123.finote.data.account.mapper.toDomain
import io.github.toanhp123.finote.data.account.repository.AccountMergeRepositoryImpl
import io.github.toanhp123.finote.data.account.repository.AccountRepositoryImpl
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.snapshot
import io.github.toanhp123.finote.data.database.transaction
import io.github.toanhp123.finote.data.recurring.repository.RecurringRepositoryImpl
import io.github.toanhp123.finote.data.transaction.local.entity.TransactionEntity
import io.github.toanhp123.finote.data.transaction.mapper.toDomain
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.model.IdentifierKind
import io.github.toanhp123.finote.domain.account.service.balanceDriftKey
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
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
class AccountMergeTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    // Fixed clock: "this month" is 2026-11.
    private val clock = Clock.fixed(Instant.parse("2026-11-15T00:00:00Z"), ZoneOffset.UTC)
    private lateinit var repo: AccountRepositoryImpl
    private lateinit var mergeRepo: AccountMergeRepositoryImpl

    @Before
    fun setUp() {
        repo = AccountRepositoryImpl(dbRule.db, clock)
        mergeRepo = AccountMergeRepositoryImpl(dbRule.db, clock)
    }

    private fun at(day: String) = Instant.parse("2026-$day").toEpochMilli()

    private suspend fun bank(
        id: String,
        balance: Long = 0L,
        type: AccountType = AccountType.BANK,
        pkg: String? = PKG,
        initialized: Boolean = true,
        deletedAt: Long? = null,
    ): AccountEntity {
        val row =
            account(
                id = id,
                type = type,
                currentBalance = balance,
                bankPackageName = pkg,
                deletedAt = deletedAt,
            ).copy(isInitialized = initialized)
        dbRule.db.accountDao().insert(row)
        return row
    }

    // why: one named default per transaction field the merge tests vary.
    @Suppress("LongParameterList")
    private suspend fun tx(
        id: String,
        accountId: String,
        day: String,
        amount: Long = 100_000L,
        type: TransactionType = TransactionType.EXPENSE,
        toAccountId: String? = null,
        postBalance: Long? = null,
        deletedAt: Long? = null,
    ): TransactionEntity {
        val row =
            transaction(
                id = id,
                accountId = accountId,
                toAccountId = toAccountId,
                type = type,
                timestamp = at(day),
                postBalance = postBalance,
            ).copy(amount = amount, feeAmount = 0L, deletedAt = deletedAt)
        dbRule.db.transactionDao().insert(row)
        return row
    }

    private suspend fun key(
        accountId: String,
        mask: String,
        kind: IdentifierKind = IdentifierKind.ACCOUNT,
        pkg: String = PKG,
    ) = dbRule.db.accountIdentifierDao().insert(AccountIdentifierEntity(pkg, kind, mask, accountId))

    private suspend fun rowOf(id: String) = checkNotNull(dbRule.db.accountDao().getById(id))

    private suspend fun txOf(id: String) = checkNotNull(dbRule.db.transactionDao().getById(id))

    private suspend fun snapshotMonths(id: String) =
        dbRule.db
            .accountBalanceSnapshotDao()
            .getByAccount(id)
            .map { it.monthYear }

    @Test
    fun `merge moves source and destination columns, deleted rows too`() =
        runTest {
            bank("acc-a")
            bank("acc-b")
            bank("acc-c", pkg = "other")
            tx("live", "acc-a", "11-01T00:00:00Z")
            tx("gone", "acc-a", "11-01T00:00:00Z", deletedAt = 3L)
            tx("in-live", "acc-c", "11-01T00:00:00Z", type = TransactionType.TRANSFER, toAccountId = "acc-a")
            tx(
                "out-gone",
                "acc-a",
                "11-01T00:00:00Z",
                type = TransactionType.TRANSFER,
                toAccountId = "acc-c",
                deletedAt = 3L,
            )
            tx(
                "in-gone",
                "acc-c",
                "11-01T00:00:00Z",
                type = TransactionType.TRANSFER,
                toAccountId = "acc-a",
                deletedAt = 3L,
            )
            tx("other", "acc-c", "11-01T00:00:00Z")

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals("acc-b", txOf("live").accountId)
            assertEquals("acc-b", txOf("gone").accountId)
            assertEquals("acc-b", txOf("in-live").toAccountId)
            assertEquals("acc-b", txOf("in-gone").toAccountId)
            assertEquals("acc-b", txOf("out-gone").accountId)
            assertEquals(1_700_000_000_000L, txOf("other").updatedAt)
        }

    @Test
    fun `merge keeps moved rows' updatedAt`() =
        runTest {
            bank("acc-a")
            bank("acc-b")
            bank("acc-c", pkg = "other")
            val source = tx("live", "acc-a", "11-01T00:00:00Z")
            val destination =
                tx("in", "acc-c", "11-01T00:00:00Z", type = TransactionType.TRANSFER, toAccountId = "acc-a")

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(source.updatedAt, txOf("live").updatedAt)
            assertEquals(destination.updatedAt, txOf("in").updatedAt)
        }

    @Test
    fun `merge moves identifiers to target`() =
        runTest {
            bank("acc-a")
            bank("acc-b")
            bank("acc-c", pkg = "other")
            key("acc-a", "1111")
            key("acc-a", "2222", IdentifierKind.CARD)
            key("acc-b", "3333")
            key("acc-c", "4444", pkg = "other")

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(
                mapOf("1111" to "acc-b", "2222" to "acc-b", "3333" to "acc-b", "4444" to "acc-c"),
                dbRule.db
                    .accountIdentifierDao()
                    .getAll()
                    .associate { it.mask to it.accountId },
            )
        }

    @Test
    fun `merge keeps the bank balance`() =
        runTest {
            bank("acc-a", balance = 5_000_000L)
            bank("acc-b", balance = 10_100_000L)
            tx("b1", "acc-b", "11-05T00:00:00Z", postBalance = 10_000_000L)
            tx("a1", "acc-a", "11-03T00:00:00Z", amount = 200_000L)

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(10_000_000L, rowOf("acc-b").currentBalance)
            assertEquals(10_300_000L, rowOf("acc-b").initialBalance)
        }

    @Test
    fun `dropped start when both initialized without anchor`() =
        runTest {
            bank("acc-a", balance = 5_000_000L)
            bank("acc-b", balance = 7_000_000L)
            tx("a1", "acc-a", "11-03T00:00:00Z")
            tx("b1", "acc-b", "11-05T00:00:00Z")

            assertEquals(5_000_000L, mergeRepo.getMergeDroppedStart("acc-a", "acc-b"))
            // The read writes nothing: the source is still live and its rows stay put.
            assertNull(rowOf("acc-a").deletedAt)
            assertEquals("acc-a", txOf("a1").accountId)
        }

    @Test
    fun `dropped start is null when the merged rows carry a bank balance`() =
        runTest {
            bank("acc-a", balance = 5_000_000L)
            bank("acc-b", balance = 7_000_000L)
            tx("a1", "acc-a", "11-03T00:00:00Z", postBalance = 4_900_000L)
            tx("b1", "acc-b", "11-05T00:00:00Z")

            assertNull(mergeRepo.getMergeDroppedStart("acc-a", "acc-b"))
        }

    @Test
    fun `dropped start is null when the source start is zero`() =
        runTest {
            bank("acc-a", balance = 0L)
            bank("acc-b", balance = 7_000_000L)
            tx("a1", "acc-a", "11-03T00:00:00Z")

            assertNull(mergeRepo.getMergeDroppedStart("acc-a", "acc-b"))
        }

    @Test
    fun `dropped start is null when only the source is initialized`() =
        runTest {
            bank("acc-a", balance = 5_000_000L)
            bank("acc-b", balance = 7_000_000L, initialized = false)

            assertNull(mergeRepo.getMergeDroppedStart("acc-a", "acc-b"))
        }

    @Test
    fun `dropped start is null when only the target is initialized`() =
        runTest {
            bank("acc-a", balance = 5_000_000L, initialized = false)
            bank("acc-b", balance = 7_000_000L)

            assertNull(mergeRepo.getMergeDroppedStart("acc-a", "acc-b"))
        }

    @Test
    fun `merge sets an uninitialized target from its first bank balance and keeps the gap out`() =
        runTest {
            bank("acc-a")
            bank("acc-b", initialized = false)
            tx("b1", "acc-b", "11-02T00:00:00Z", amount = 20_000L, postBalance = 6_900_000L)
            tx(
                "a1",
                "acc-a",
                "11-06T00:00:00Z",
                amount = 50_000L,
                type = TransactionType.INCOME,
                postBalance = 7_000_000L,
            )
            tx("a2", "acc-a", "11-08T00:00:00Z", amount = 10_000L)

            mergeRepo.merge("acc-a", "acc-b", NOW)

            val target = rowOf("acc-b")
            // The balance rows span days, so the start locks. It is the balance before b1 (6_900_000 + 20_000); the
            // 50_000 missing between b1 and a1 is not folded into it, so the drift banner shows.
            assertTrue(target.isInitialized)
            assertEquals(6_920_000L, target.initialBalance)
            assertEquals(6_940_000L, target.currentBalance)
            assertNotNull(driftKeyOf("acc-b"))
        }

    /** A swapped pair on two accounts of one bank: the real order is 1_000_000 -> 900_000 -> 1_200_000. */
    private suspend fun swappedPair() {
        tx("s1", "acc-a", "11-05T00:01:00Z", amount = 300_000L, type = TransactionType.INCOME, postBalance = 1_200_000L)
        tx("s2", "acc-b", "11-05T00:02:00Z", amount = 100_000L, postBalance = 900_000L)
    }

    private suspend fun driftKeyOf(id: String) =
        balanceDriftKey(
            rowOf(id).toDomain(),
            dbRule.db
                .transactionDao()
                .getActiveByAccount(id)
                .map { it.toDomain() },
        )

    @Test
    fun `merge into initialized target with a swap shows a banner`() =
        runTest {
            bank("acc-a")
            bank("acc-b")
            swappedPair()

            mergeRepo.merge("acc-a", "acc-b", NOW)

            // Today's anchor: 900_000 minus the ledger effect (+300_000 -100_000). The real start is 1_000_000.
            assertEquals(700_000L, rowOf("acc-b").initialBalance)
            assertNotNull(driftKeyOf("acc-b"))
        }

    @Test
    fun `merge into a provisional target uses the chain start`() =
        runTest {
            bank("acc-a")
            bank("acc-b", initialized = false)
            swappedPair()

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(1_000_000L, rowOf("acc-b").initialBalance)
            assertFalse(rowOf("acc-b").isInitialized)
            assertNull(driftKeyOf("acc-b"))
        }

    @Test
    fun `merge into a provisional target locks it when balance rows span 30 minutes`() =
        runTest {
            bank("acc-a")
            bank("acc-b", initialized = false)
            swappedPair()
            tx("s3", "acc-b", "11-05T00:31:00Z", amount = 50_000L, postBalance = 1_150_000L)

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(1_000_000L, rowOf("acc-b").initialBalance)
            assertTrue(rowOf("acc-b").isInitialized)
        }

    @Test
    fun `merge after reconcile keeps balance and books no drift`() =
        runTest {
            bank("acc-a")
            bank("acc-b", balance = 1_000_000L)
            tx("b1", "acc-b", "11-01T00:00:00Z", postBalance = 800_000L)
            // The row went in through the DAO, so the stored balance is stale: bring it to 1_000_000 - 100_000.
            dbRule.db.accountDao().update(rowOf("acc-b").copy(currentBalance = 900_000L))
            TransactionRepositoryImpl(dbRule.db, clock).reconcile("adj-1", "acc-b", 800_000L, clock.millis())

            mergeRepo.merge("acc-a", "acc-b", NOW)

            val target = rowOf("acc-b")
            assertEquals(800_000L, target.currentBalance)
            assertEquals(1_000_000L, target.initialBalance)
            val rows =
                dbRule.db
                    .transactionDao()
                    .getActiveByAccount("acc-b")
                    .map { it.toDomain() }
            assertNull(balanceDriftKey(target.toDomain(), rows))
        }

    @Test
    fun `received transfer post balance does not re-anchor`() =
        runTest {
            bank("acc-a")
            bank("acc-b")
            bank("acc-c", pkg = "other")
            tx("b1", "acc-b", "11-01T00:00:00Z", postBalance = 500L)
            tx(
                "in1",
                "acc-c",
                "11-05T00:00:00Z",
                type = TransactionType.TRANSFER,
                toAccountId = "acc-b",
                postBalance = 9_999L,
            )

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(100_500L, rowOf("acc-b").initialBalance)
            assertEquals(100_500L, rowOf("acc-b").currentBalance)
        }

    @Test
    fun `merge re-anchors a credit card on its reading`() =
        runTest {
            bank("acc-a")
            bank("acc-b", type = AccountType.CREDIT_CARD, balance = -500_000L)
            tx("b1", "acc-b", "11-05T00:00:00Z", postBalance = 123L)

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(100_123L, rowOf("acc-b").initialBalance)
            assertEquals(123L, rowOf("acc-b").currentBalance)
        }

    private suspend fun card(
        id: String,
        creditLimit: Long?,
        statementDay: Int?,
        dueDay: Int?,
    ) {
        bank(id, type = AccountType.CREDIT_CARD)
        dbRule.db.accountDao().update(
            rowOf(id).copy(creditLimit = creditLimit, statementDay = statementDay, dueDay = dueDay),
        )
    }

    private suspend fun cardFieldsOf(id: String) = rowOf(id).let { Triple(it.creditLimit, it.statementDay, it.dueDay) }

    @Test
    fun `merge of two cards keeps the target limit`() =
        runTest {
            card("acc-a", creditLimit = 20_000_000L, statementDay = 5, dueDay = 20)
            card("acc-b", creditLimit = 30_000_000L, statementDay = 10, dueDay = 25)

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(Triple(30_000_000L, 10, 25), cardFieldsOf("acc-b"))
        }

    @Test
    fun `merge fills a missing target limit from the source`() =
        runTest {
            card("acc-a", creditLimit = 20_000_000L, statementDay = 5, dueDay = 20)
            card("acc-b", creditLimit = null, statementDay = null, dueDay = null)

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(Triple(20_000_000L, 5, 20), cardFieldsOf("acc-b"))
        }

    @Test
    fun `merge of two cards re-anchors on the newest reading`() =
        runTest {
            card("acc-a", creditLimit = 20_000_000L, statementDay = 5, dueDay = 20)
            card("acc-b", creditLimit = null, statementDay = null, dueDay = null)
            tx("b1", "acc-b", "11-05T00:00:00Z", postBalance = -300_000L)
            tx("a1", "acc-a", "11-08T00:00:00Z", postBalance = -700_000L)

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(-700_000L, rowOf("acc-b").currentBalance)
            assertEquals(-500_000L, rowOf("acc-b").initialBalance)
            assertEquals(Triple(20_000_000L, 5, 20), cardFieldsOf("acc-b"))
        }

    // Each reading is a debt computed with its own card's limit, so different limits (a reissued card) shift nothing.
    @Test
    fun `merge of cards with different limits keeps the source reading as stored`() =
        runTest {
            card("acc-a", creditLimit = 20_000_000L, statementDay = null, dueDay = null)
            card("acc-b", creditLimit = 30_000_000L, statementDay = null, dueDay = null)
            dbRule.db.accountDao().update(rowOf("acc-b").copy(initialBalance = -6_000_000L))
            tx("a1", "acc-a", "11-08T00:00:00Z", postBalance = -6_000_000L)

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(-6_000_000L, txOf("a1").postBalance)
            assertEquals(-6_000_000L, rowOf("acc-b").currentBalance)
            assertNull(driftKeyOf("acc-b"))
        }

    @Test
    fun `merge into a provisional card with another limit chains both readings`() =
        runTest {
            card("acc-a", creditLimit = 20_000_000L, statementDay = null, dueDay = null)
            card("acc-b", creditLimit = 30_000_000L, statementDay = null, dueDay = null)
            dbRule.db.accountDao().update(rowOf("acc-b").copy(isInitialized = false))
            tx("a1", "acc-a", "11-05T00:00:00Z", amount = 6_000_000L, postBalance = -6_000_000L)
            tx("b1", "acc-b", "11-08T00:00:00Z", amount = 1_000_000L, postBalance = -7_000_000L)

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(-7_000_000L, rowOf("acc-b").currentBalance)
            assertNull(driftKeyOf("acc-b"))
        }

    @Test
    fun `merge without any postBalance copies an initialized source start`() =
        runTest {
            bank("acc-a", balance = 3_000_000L)
            bank("acc-b", balance = 1_000_000L, initialized = false)
            tx("a1", "acc-a", "11-03T00:00:00Z")

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertTrue(rowOf("acc-b").isInitialized)
            assertEquals(3_000_000L, rowOf("acc-b").initialBalance)
            assertEquals(2_900_000L, rowOf("acc-b").currentBalance)
        }

    @Test
    fun `merge without any postBalance keeps the target start`() =
        runTest {
            bank("acc-a", balance = 3_000_000L)
            bank("acc-b", balance = 1_000_000L)
            tx("a1", "acc-a", "11-03T00:00:00Z")

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals(1_000_000L, rowOf("acc-b").initialBalance)
            assertEquals(900_000L, rowOf("acc-b").currentBalance)
        }

    @Test
    fun `merge deletes source snapshots and rebuilds target snapshots`() =
        runTest {
            bank("acc-a")
            bank("acc-b")
            tx("a1", "acc-a", "09-10T00:00:00Z")
            dbRule.db.accountBalanceSnapshotDao().insert(
                snapshot(id = "snap-a", accountId = "acc-a", monthYear = "2026-09"),
            )
            dbRule.db.accountBalanceSnapshotDao().insert(
                snapshot(id = "snap-b", accountId = "acc-b", monthYear = "2026-01"),
            )

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertTrue(snapshotMonths("acc-a").isEmpty())
            assertEquals(listOf("2026-01", "2026-09", "2026-10", "2026-11"), snapshotMonths("acc-b"))
        }

    @Test
    fun `failure after the move rolls everything back`() =
        runTest {
            val source = bank("acc-a")
            val target = bank("acc-b", balance = Long.MAX_VALUE - 10L)
            val moved = tx("a1", "acc-a", "11-01T00:00:00Z", type = TransactionType.INCOME)
            dbRule.db.accountBalanceSnapshotDao().insert(
                snapshot(id = "snap-a", accountId = "acc-a", monthYear = "2026-09"),
            )

            val failure = runCatching { mergeRepo.merge("acc-a", "acc-b", NOW) }.exceptionOrNull()

            // The rebuild overflows after the transactions were moved.
            assertTrue(failure.toString(), failure is ArithmeticException)
            assertEquals(moved, txOf("a1"))
            assertEquals(source, rowOf("acc-a"))
            assertNull(rowOf("acc-a").mergedIntoId)
            assertEquals(target, rowOf("acc-b"))
            assertEquals(listOf("2026-09"), snapshotMonths("acc-a"))
        }

    @Test
    fun `merge soft-deletes the source with mergedIntoId`() =
        runTest {
            bank("acc-a")
            bank("acc-b")

            mergeRepo.merge("acc-a", "acc-b", NOW)

            val source = rowOf("acc-a")
            assertEquals(NOW, source.deletedAt)
            assertEquals(NOW, source.updatedAt)
            assertEquals("acc-b", source.mergedIntoId)
            assertNull(rowOf("acc-b").deletedAt)
            assertNull(rowOf("acc-b").mergedIntoId)
        }

    @Test
    fun `merge moves the star to the target`() =
        runTest {
            dbRule.db.accountDao().insert(account(id = "acc-a").copy(isPrimary = true))
            bank("acc-b")

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertTrue(rowOf("acc-b").isPrimary)
            assertFalse(rowOf("acc-a").isPrimary)
        }

    @Test
    fun `merge into an ignored or archived target drops the star`() =
        runTest {
            dbRule.db.accountDao().insert(account(id = "acc-a").copy(isPrimary = true))
            dbRule.db.accountDao().insert(account(id = "acc-b").copy(isIgnored = true))
            dbRule.db.accountDao().insert(account(id = "acc-c").copy(isPrimary = true))
            dbRule.db.accountDao().insert(account(id = "acc-d").copy(isArchived = true))

            mergeRepo.merge("acc-a", "acc-b", NOW)
            mergeRepo.merge("acc-c", "acc-d", NOW)

            assertFalse(rowOf("acc-b").isPrimary)
            assertFalse(rowOf("acc-d").isPrimary)
        }

    @Test
    fun `merge of an unstarred source leaves the star where it is`() =
        runTest {
            bank("acc-a")
            dbRule.db.accountDao().insert(account(id = "acc-b").copy(isPrimary = true))
            bank("acc-c")

            mergeRepo.merge("acc-a", "acc-c", NOW)

            assertTrue(rowOf("acc-b").isPrimary)
            assertFalse(rowOf("acc-c").isPrimary)
        }

    @Test
    fun `chained merge repoints older rows`() =
        runTest {
            bank("acc-a")
            bank("acc-b")
            bank("acc-c")

            mergeRepo.merge("acc-a", "acc-b", NOW)
            mergeRepo.merge("acc-b", "acc-c", NOW + 1)

            assertEquals("acc-c", rowOf("acc-a").mergedIntoId)
            assertEquals("acc-c", rowOf("acc-b").mergedIntoId)
            assertNull(rowOf("acc-c").mergedIntoId)
            assertNotNull(repo.getAccount("acc-a"))
        }

    @Test
    fun `countTransfersBetween counts live and deleted transfers in either direction`() =
        runTest {
            bank("acc-a")
            bank("acc-b")
            bank("acc-c")
            tx("none", "acc-a", "11-01T00:00:00Z")
            assertEquals(0, mergeRepo.countTransfersBetween("acc-a", "acc-b"))

            tx("t1", "acc-b", "11-01T00:00:00Z", type = TransactionType.TRANSFER, toAccountId = "acc-a")
            tx("t2", "acc-a", "11-02T00:00:00Z", type = TransactionType.TRANSFER, toAccountId = "acc-b", deletedAt = 3L)
            tx("t3", "acc-a", "11-03T00:00:00Z", type = TransactionType.TRANSFER, toAccountId = "acc-c")

            assertEquals(2, mergeRepo.countTransfersBetween("acc-a", "acc-b"))
            assertEquals(2, mergeRepo.countTransfersBetween("acc-b", "acc-a"))
            assertEquals(1, mergeRepo.countTransfersBetween("acc-a", "acc-c"))
        }

    private val plans by lazy { RecurringRepositoryImpl(dbRule.db) }

    private suspend fun transferPlan(
        id: String,
        from: String,
        to: String,
        isActive: Boolean = true,
    ) = plans.insertPlan(
        testPlan(id = id, type = TransactionType.TRANSFER, accountId = from, toAccountId = to, isActive = isActive),
    )

    private suspend fun sidesOf(planId: String) =
        checkNotNull(plans.getPlan(planId)).let { it.accountId to it.toAccountId }

    @Test
    fun `a merge moves plans of both sides`() =
        runTest {
            bank("acc-a")
            bank("acc-b")
            bank("acc-c", pkg = "other")
            plans.insertPlan(testPlan(id = "bill", accountId = "acc-a"))
            transferPlan("out", from = "acc-a", to = "acc-c", isActive = false)
            transferPlan("in", from = "acc-c", to = "acc-a", isActive = false)

            mergeRepo.merge("acc-a", "acc-b", NOW)

            assertEquals("acc-b" to null, sidesOf("bill"))
            assertEquals("acc-b" to "acc-c", sidesOf("out"))
            assertEquals("acc-c" to "acc-b", sidesOf("in"))
        }

    @Test
    fun `countTransferPlansBetween counts plans in either direction, paused ones too`() =
        runTest {
            bank("acc-a")
            bank("acc-b")
            bank("acc-c")
            plans.insertPlan(testPlan(id = "bill", accountId = "acc-a"))
            assertEquals(0, mergeRepo.countTransferPlansBetween("acc-a", "acc-b"))

            transferPlan("t1", from = "acc-b", to = "acc-a")
            transferPlan("t2", from = "acc-a", to = "acc-b", isActive = false)
            transferPlan("t3", from = "acc-a", to = "acc-c")

            assertEquals(2, mergeRepo.countTransferPlansBetween("acc-a", "acc-b"))
            assertEquals(2, mergeRepo.countTransferPlansBetween("acc-b", "acc-a"))
            assertEquals(1, mergeRepo.countTransferPlansBetween("acc-a", "acc-c"))
        }

    @Test
    fun `getLiveTransactionCount counts source and destination once and skips deleted`() =
        runTest {
            bank("acc-a")
            bank("acc-b", pkg = "other")
            tx("e1", "acc-a", "11-01T00:00:00Z")
            tx("e2", "acc-a", "11-01T00:00:00Z", deletedAt = 3L)
            tx("t1", "acc-b", "11-01T00:00:00Z", type = TransactionType.TRANSFER, toAccountId = "acc-a")

            assertEquals(2, repo.getLiveTransactionCount("acc-a"))
        }

    private companion object {
        const val PKG = "com.vcb"
        const val NOW = 1_800_000_000_000L
    }
}
