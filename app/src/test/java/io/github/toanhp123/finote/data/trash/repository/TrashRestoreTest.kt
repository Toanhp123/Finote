package io.github.toanhp123.finote.data.trash.repository

import androidx.room3.useWriterConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.database.FinoteDatabase
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.transaction
import io.github.toanhp123.finote.data.transaction.mapper.toEntity
import io.github.toanhp123.finote.data.transaction.repository.LedgerWriter
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.domainTx
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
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
import kotlin.math.abs

/** Restored rows move money again. Rows are booked and deleted through the real writers where it matters. */
@RunWith(AndroidJUnit4::class)
class TrashRestoreTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    @get:Rule
    val otherRule = InMemoryDatabaseRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-15T00:00:00Z"), ZoneOffset.UTC)
    private val now = clock.millis()
    private lateinit var trash: TrashRepositoryImpl

    @Before
    fun setUp() {
        trash = TrashRepositoryImpl(dbRule.db, clock)
    }

    private suspend fun insert(
        id: String,
        currentBalance: Long = 1_000_000L,
        db: FinoteDatabase = dbRule.db,
    ) = db.accountDao().insert(account(id = id, currentBalance = currentBalance))

    /** An account whose start the bank balances still decide. */
    private suspend fun young(id: String) =
        dbRule.db.accountDao().insert(account(id = id, currentBalance = 5L).copy(isInitialized = false))

    private suspend fun acc(
        id: String,
        db: FinoteDatabase = dbRule.db,
    ) = checkNotNull(db.accountDao().getById(id))

    private suspend fun row(id: String) = checkNotNull(dbRule.db.transactionDao().getById(id))

    private suspend fun book(
        vararg rows: Transaction,
        coldStart: Boolean = false,
        db: FinoteDatabase = dbRule.db,
    ) = rows.forEach { LedgerWriter(db, clock).insert(it, coldStart) }

    private suspend fun delete(
        vararg ids: String,
        db: FinoteDatabase = dbRule.db,
    ) = ids.forEach { TransactionRepositoryImpl(db, clock).softDelete(it, DELETED) }

    private suspend fun restore(vararg ids: String) = trash.restoreLedger(emptySet(), ids.toSet(), now)

    /** The monthly figures of acc-1 and acc-2, without the row ids and write times. */
    private suspend fun snapshots(db: FinoteDatabase = dbRule.db) =
        listOf("acc-1", "acc-2").flatMap { id ->
            db
                .accountBalanceSnapshotDao()
                .getByAccount(id)
                .map { it.copy(id = "", updatedAt = 0L) }
                .sortedBy { it.monthYear }
        }

    private fun minute(n: Long) = Instant.parse("2026-11-10T00:00:00Z").toEpochMilli() + n * 60_000L

    /** A parsed bank row at minute [at]: [amount] is signed, [post] the bank balance printed after it, if any. */
    private fun bank(
        id: String,
        amount: Long,
        at: Long,
        post: Long?,
        accountId: String = "acc-1",
    ): Transaction {
        val type = if (amount > 0) TransactionType.INCOME else TransactionType.EXPENSE
        return domainTx(id = id, type = type, amount = abs(amount), accountId = accountId).copy(
            timestamp = minute(at),
            createdAt = minute(at),
            source = TransactionSource.NOTIFICATION_PARSER,
            postBalance = post,
        )
    }

    @Test
    fun `a transfer comes back into both balances and snapshots`() =
        runTest {
            insert("acc-1")
            insert("acc-2")
            book(domainTx(id = "move", type = TransactionType.TRANSFER, toAccountId = "acc-2"))
            val before = snapshots()
            delete("move")
            assertEquals(1_000_000L, acc("acc-2").currentBalance)

            restore("move")

            assertNull(row("move").deletedAt)
            assertEquals(now, row("move").updatedAt)
            assertEquals(800_000L, acc("acc-1").currentBalance)
            assertEquals(1_200_000L, acc("acc-2").currentBalance)
            assertEquals(before, snapshots())
            val september = snapshots().filter { it.monthYear == "2026-09" }
            assertEquals(listOf(200_000L, 0L), september.map { it.totalTransferOut })
            assertEquals(listOf(0L, 200_000L), september.map { it.totalTransferIn })
        }

    @Test
    fun `an account comes back with its row and is not primary`() =
        runTest {
            val deleted =
                account(id = "acc-1", sortOrder = 3, deletedAt = DELETED)
                    .copy(isArchived = true, isIgnored = true, isPrimary = true)
            dbRule.db.accountDao().insert(deleted)
            // No row comes back with this one, and its stored balance is stale.
            val empty = account(id = "acc-2", deletedAt = DELETED).copy(currentBalance = 5L)
            dbRule.db.accountDao().insert(empty)
            dbRule.db.transactionDao().insert(domainTx(id = "tx-1").copy(deletedAt = DELETED).toEntity())

            trash.restoreLedger(setOf("acc-1", "acc-2"), setOf("tx-1"), now)

            assertEquals(
                deleted.copy(deletedAt = null, isPrimary = false, currentBalance = 800_000L, updatedAt = now),
                acc("acc-1"),
            )
            assertNull(acc("acc-2").deletedAt)
            assertEquals(1_000_000L, acc("acc-2").currentBalance)
        }

    @Test
    fun `many rows give the same balance as one by one`() =
        runTest {
            val rows =
                listOf(
                    domainTx(id = "in", type = TransactionType.INCOME, amount = 500_000L),
                    domainTx(id = "out", amount = 100_000L, at = "2026-10-05T00:00:00Z"),
                    domainTx(id = "move", type = TransactionType.TRANSFER, toAccountId = "acc-2"),
                )
            listOf(dbRule.db, otherRule.db).forEach { db ->
                insert("acc-1", db = db)
                insert("acc-2", db = db)
                book(*rows.toTypedArray(), db = db)
                delete("in", "out", "move", db = db)
            }

            restore("in", "out", "move")
            val oneByOne = TrashRepositoryImpl(otherRule.db, clock)
            rows.forEach { oneByOne.restoreLedger(emptySet(), setOf(it.id), now) }

            assertEquals(1_200_000L, acc("acc-1").currentBalance)
            assertEquals(1_200_000L, acc("acc-2").currentBalance)
            assertEquals(1_200_000L, acc("acc-1", otherRule.db).currentBalance)
            assertEquals(1_200_000L, acc("acc-2", otherRule.db).currentBalance)
            assertEquals(snapshots(), snapshots(otherRule.db))
        }

    @Test
    fun `three hundred rows rebuild each account once`() =
        runTest {
            insert("acc-1")
            insert("acc-2")
            val ids =
                (1..300).map { n ->
                    val id = "tx-$n"
                    val row =
                        if (n % 3 == 0) {
                            transaction(id, toAccountId = "acc-2", type = TransactionType.TRANSFER)
                        } else {
                            transaction(id, accountId = "acc-${n % 3}")
                        }
                    dbRule.db.transactionDao().insert(row.copy(deletedAt = DELETED))
                    id
                }
            dbRule.execSql("CREATE TABLE rebuilds (accountId TEXT NOT NULL)")
            dbRule.execSql(
                "CREATE TRIGGER count_rebuilds AFTER UPDATE ON accounts " +
                    "BEGIN INSERT INTO rebuilds VALUES (NEW.id); END",
            )

            restore(*ids.toTypedArray())

            val rebuilt =
                dbRule.db.useWriterConnection { connection ->
                    connection.usePrepared("SELECT accountId FROM rebuilds ORDER BY accountId") {
                        buildList { while (it.step()) add(it.getText(0)) }
                    }
                }
            assertEquals(listOf("acc-1", "acc-2"), rebuilt)
            assertEquals(200, dbRule.db.transactionDao().countActiveByAccount("acc-1"))
            assertEquals(200, dbRule.db.transactionDao().countActiveByAccount("acc-2"))
        }

    @Test
    fun `a bank row on a provisional account ends at the bank's balance`() =
        runTest {
            young("acc-1")
            book(bank("a", 300, 1, 1_200), bank("b", -100, 2, 1_100), coldStart = true)
            delete("a")
            book(bank("c", -50, 3, 1_050), coldStart = true)
            assertEquals(1_200L, acc("acc-1").initialBalance)
            assertFalse(acc("acc-1").isInitialized)

            restore("a")

            assertEquals(900L, acc("acc-1").initialBalance)
            assertEquals(1_050L, acc("acc-1").currentBalance)
        }

    @Test
    fun `a transfer's receiver starts again from its own bank balance`() =
        runTest {
            insert("acc-1")
            young("acc-2")
            val transfer =
                domainTx(id = "a", type = TransactionType.TRANSFER, amount = 300L, toAccountId = "acc-2")
                    .copy(
                        timestamp = minute(1),
                        createdAt = minute(1),
                        source = TransactionSource.NOTIFICATION_PARSER,
                        toPostBalance = 1_200L,
                        toTimestamp = minute(1),
                    )
            book(transfer, bank("b", -100, 2, 1_100, "acc-2"), coldStart = true)
            delete("a")
            book(bank("c", -50, 3, 1_050, "acc-2"), coldStart = true)
            assertEquals(1_200L, acc("acc-2").initialBalance)
            assertFalse(acc("acc-2").isInitialized)

            restore("a")

            assertEquals(900L, acc("acc-2").initialBalance)
            assertEquals(1_050L, acc("acc-2").currentBalance)
        }

    @Test
    fun `every row is live before the first cold start`() =
        runTest {
            young("acc-1")
            book(bank("a", 100, 1, 1_100), coldStart = true)
            delete("a")
            book(bank("b", -50, 20, 1_050), coldStart = true)
            delete("b")
            book(bank("l", -50, 60, 1_000), coldStart = true)
            assertFalse(acc("acc-1").isInitialized)

            // b first: b and l alone span enough time to lock a start that misses a.
            restore("b", "a")

            assertEquals(1_000L, acc("acc-1").initialBalance)
            assertEquals(1_000L, acc("acc-1").currentBalance)
        }

    @Test
    fun `a restored notification row without a bank balance recomputes the start`() =
        runTest {
            young("acc-1")
            book(bank("n", -50, 1, null), bank("b", -100, 2, 1_100), coldStart = true)
            assertEquals(1_250L, acc("acc-1").initialBalance)
            delete("n")
            book(bank("c", -50, 3, 1_050), coldStart = true)
            assertEquals(1_200L, acc("acc-1").initialBalance)

            restore("n")

            assertEquals(1_250L, acc("acc-1").initialBalance)
            assertEquals(1_050L, acc("acc-1").currentBalance)
        }

    @Test
    fun `a restored manual row leaves a provisional start as it was`() =
        runTest {
            young("acc-1")
            book(domainTx(id = "m", amount = 50L).copy(timestamp = minute(1)))
            delete("m")
            book(bank("b", -100, 2, 1_100), coldStart = true)
            assertEquals(1_200L, acc("acc-1").initialBalance)

            restore("m")

            assertEquals(1_200L, acc("acc-1").initialBalance)
            assertEquals(1_050L, acc("acc-1").currentBalance)
        }

    @Test
    fun `a restored notification row is no pairing candidate`() =
        runTest {
            insert("acc-1")
            val parsed =
                domainTx(id = "tx-1").copy(
                    createdAt = now,
                    updatedAt = now,
                    source = TransactionSource.NOTIFICATION_PARSER,
                )

            suspend fun candidates() =
                dbRule.db.transferPairDao().getPairCandidates(parsed.amount, parsed.timestamp, parsed.timestamp)
            book(parsed)
            assertEquals(1, candidates().size)
            delete("tx-1")

            restore("tx-1")

            assertNull(row("tx-1").deletedAt)
            assertEquals(now + 1, row("tx-1").updatedAt)
            assertEquals(0, candidates().size)
        }

    @Test
    fun `an overflow leaves every row deleted`() =
        runTest {
            dbRule.db.accountDao().insert(account(currentBalance = Long.MAX_VALUE, deletedAt = DELETED))
            val income = domainTx(type = TransactionType.INCOME, amount = 1L).copy(deletedAt = DELETED)
            dbRule.db.transactionDao().insert(income.toEntity())

            val failure = runCatching { trash.restoreLedger(setOf("acc-1"), setOf("tx-1"), now) }.exceptionOrNull()

            assertTrue(failure.toString(), failure is ArithmeticException)
            assertEquals(DELETED, acc("acc-1").deletedAt)
            assertEquals(DELETED, row("tx-1").deletedAt)
        }

    private companion object {
        const val DELETED = 100L
    }
}
