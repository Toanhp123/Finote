package io.github.toanhp123.finote.data.trash.repository

import androidx.room3.useWriterConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.account.local.entity.AccountIdentifierEntity
import io.github.toanhp123.finote.data.budget.local.entity.BudgetEntity
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.category
import io.github.toanhp123.finote.data.database.snapshot
import io.github.toanhp123.finote.data.database.storageWrite
import io.github.toanhp123.finote.data.database.tag
import io.github.toanhp123.finote.data.database.tagRef
import io.github.toanhp123.finote.data.database.transaction
import io.github.toanhp123.finote.data.database.userKeywordRule
import io.github.toanhp123.finote.data.recurring.repository.RecurringRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.LedgerWriter
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.TransferPairRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.domainTx
import io.github.toanhp123.finote.domain.account.model.IdentifierKind
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.service.buildPairedTransfer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The only hard delete of user records. Rows deleted at [DUE] are due at [CUT], rows deleted at [LATE] are not. */
@RunWith(AndroidJUnit4::class)
class TrashPurgeTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-15T00:00:00Z"), ZoneOffset.UTC)
    private val recurring by lazy { RecurringRepositoryImpl(dbRule.db) }
    private val day = LocalDate.of(2026, 11, 1)

    @Before
    fun foreignKeysAreOn() = runTest { assertEquals(listOf("1"), column("PRAGMA foreign_keys")) }

    private suspend fun purge() = TrashRepositoryImpl(dbRule.db, clock).purge(CUT)

    private suspend fun column(sql: String): List<String> =
        dbRule.db.useWriterConnection { connection ->
            connection.usePrepared(sql) { buildList { while (it.step()) add(it.getText(0)) } }
        }

    private suspend fun ids(table: String) = column("SELECT id FROM $table ORDER BY id")

    private suspend fun count(table: String) = column("SELECT COUNT(*) FROM $table").single().toInt()

    private suspend fun insertAccounts(
        vararg ids: String,
        deletedAt: Long? = null,
    ) = ids.forEach { dbRule.db.accountDao().insert(account(id = it, deletedAt = deletedAt)) }

    private suspend fun insertRow(
        id: String,
        deletedAt: Long? = null,
        accountId: String = "acc-1",
        categoryId: String? = null,
    ) = dbRule.db.transactionDao().insert(
        transaction(id = id, accountId = accountId, categoryId = categoryId).copy(deletedAt = deletedAt),
    )

    private suspend fun insertRefund(
        id: String,
        of: String,
        deletedAt: Long? = null,
    ) = dbRule.db.transactionDao().insert(
        transaction(id = id, type = TransactionType.REFUND)
            .copy(refundForTransactionId = of, deletedAt = deletedAt),
    )

    private suspend fun row(id: String) = dbRule.db.transactionDao().getById(id)

    private suspend fun identifier(accountId: String) =
        dbRule.db.accountIdentifierDao().insert(
            AccountIdentifierEntity("com.test.bank", IdentifierKind.ACCOUNT, "mask-$accountId", accountId),
        )

    /** A debit on acc-a and a credit on acc-b folded into one transfer at [DUE], as the settlement writes them. */
    private suspend fun pair() {
        insertAccounts("acc-a", "acc-b")
        val debit = domainTx(id = "out", accountId = "acc-a").copy(source = TransactionSource.NOTIFICATION_PARSER)
        val credit =
            domainTx(id = "in", type = TransactionType.INCOME, accountId = "acc-b")
                .copy(source = TransactionSource.NOTIFICATION_PARSER)
        dbRule.db.storageWrite {
            val ledger = LedgerWriter(dbRule.db, clock)
            ledger.insert(debit)
            ledger.insertPaired(buildPairedTransfer(debit, credit, TRANSFER, DUE), credit, debit, DUE)
        }
    }

    private suspend fun deleteTransfer(at: Long) = TransactionRepositoryImpl(dbRule.db, clock).softDelete(TRANSFER, at)

    @Test
    fun `a due row goes with its tag refs and its search row`() =
        runTest {
            insertAccounts("acc-1")
            insertRow("due", deletedAt = DUE)
            dbRule.db.tagDao().insert(tag())
            dbRule.db.tagDao().insertTagRefs(listOf(tagRef("due", "tag-1")))
            assertEquals(1, count("transaction_fts"))

            purge()

            assertNull(row("due"))
            assertEquals(0, count("transaction_tag_cross_ref"))
            assertEquals(0, count("transaction_fts"))
            assertEquals(listOf("tag-1"), ids("tags"))
        }

    @Test
    fun `a row not due and a live row stay`() =
        runTest {
            insertAccounts("acc-1")
            insertAccounts("acc-late", deletedAt = LATE)
            insertRow("boundary", deletedAt = CUT)
            insertRow("late", deletedAt = CUT + 1)
            insertRow("live")
            dbRule.db.categoryDao().insert(category(id = "cat-late", deletedAt = LATE))
            dbRule.db.categoryDao().insert(category(id = "cat-live"))
            dbRule.db.tagDao().insert(tag(id = "tag-due", name = "A", deletedAt = DUE))
            dbRule.db.tagDao().insert(tag(id = "tag-late", name = "B", deletedAt = LATE))
            dbRule.db.tagDao().insert(tag(id = "tag-live", name = "C"))

            purge()

            assertEquals(listOf("late", "live"), ids("transactions"))
            assertEquals(listOf("acc-1", "acc-late"), ids("accounts"))
            assertEquals(listOf("cat-late", "cat-live"), ids("categories"))
            assertEquals(listOf("tag-late", "tag-live"), ids("tags"))
        }

    @Test
    fun `originals stay while their transfer lives`() =
        runTest {
            pair()
            purge()
            assertEquals(listOf("in", "out", TRANSFER), ids("transactions"))

            // In the trash, not due.
            deleteTransfer(LATE)
            purge()

            assertEquals(listOf("in", "out", TRANSFER), ids("transactions"))
        }

    @Test
    fun `originals go with their transfer`() =
        runTest {
            pair()
            deleteTransfer(CUT)

            purge()

            assertEquals(emptyList<String>(), ids("transactions"))
        }

    @Test
    fun `a split transfer goes and its revived rows stay`() =
        runTest {
            pair()
            TransferPairRepositoryImpl(dbRule.db, clock).unpair(TRANSFER, CUT)
            val revived = listOf(row("in"), row("out"))

            purge()

            assertEquals(listOf("in", "out"), ids("transactions"))
            assertEquals(revived, listOf(row("in"), row("out")))
        }

    @Test
    fun `a refund of a purged spend loses its link and keeps updatedAt`() =
        runTest {
            insertAccounts("acc-1")
            insertRow("spend", deletedAt = DUE)
            insertRow("waiting", deletedAt = LATE)
            insertRefund("live", of = "spend")
            insertRefund("trashed", of = "spend", deletedAt = LATE)
            insertRefund("kept", of = "waiting")
            val live = checkNotNull(row("live"))
            val trashed = checkNotNull(row("trashed"))
            val kept = checkNotNull(row("kept"))

            purge()

            assertEquals(live.copy(refundForTransactionId = null), row("live"))
            assertEquals(trashed.copy(refundForTransactionId = null), row("trashed"))
            assertEquals(kept, row("kept"))
        }

    @Test
    fun `a purged payer leaves its period without a row`() =
        runTest {
            insertAccounts("acc-1")
            insertRow("payer", deletedAt = DUE)
            recurring.insertPlan(testPlan(accountId = "acc-1"))
            recurring.insertPeriods(listOf(testPeriod(day, status = PeriodStatus.PAID, transactionId = "payer")))

            purge()

            assertNull(row("payer"))
            val period = checkNotNull(recurring.getPeriod("plan-$day"))
            assertNull(period.transactionId)
        }

    @Test
    fun `an account goes with its identifiers and snapshots`() =
        runTest {
            insertAccounts("gone", deletedAt = DUE)
            insertAccounts("acc-1")
            identifier("gone")
            identifier("acc-1")
            dbRule.db.accountBalanceSnapshotDao().insert(snapshot(accountId = "gone"))
            // Its null toAccountId and categoryId must not keep anything alive.
            insertRow("live")

            purge()

            assertEquals(listOf("acc-1"), ids("accounts"))
            assertEquals(listOf("acc-1"), column("SELECT accountId FROM account_identifiers"))
            assertEquals(0, count("account_balance_snapshots"))
            assertEquals(listOf("live"), ids("transactions"))
        }

    @Test
    fun `an account with a row or a plan stays, then goes when they are gone`() =
        runTest {
            val held = listOf("plan-from", "plan-to", "row-from", "row-to")
            insertAccounts(*held.toTypedArray(), deletedAt = DUE)
            insertAccounts("other")
            held.forEach { identifier(it) }
            insertRow("late", deletedAt = LATE, accountId = "row-from")
            val move = transaction("move", "other", toAccountId = "row-to", type = TransactionType.TRANSFER)
            dbRule.db.transactionDao().insert(move.copy(deletedAt = LATE))
            recurring.insertPlan(testPlan(id = "p1", accountId = "plan-from"))
            recurring.insertPlan(
                testPlan(id = "p2", type = TransactionType.TRANSFER, accountId = "other", toAccountId = "plan-to"),
            )

            purge()

            assertEquals(listOf("other") + held, ids("accounts"))
            assertEquals(4, count("account_identifiers"))

            dbRule.execSql("DELETE FROM recurring_plans")
            dbRule.execSql("UPDATE transactions SET deletedAt = $DUE")
            purge()

            assertEquals(listOf("other"), ids("accounts"))
            assertEquals(0, count("account_identifiers"))
        }

    @Test
    fun `a parent category goes after its child in one run`() =
        runTest {
            insertAccounts("acc-1")
            // The parent is stored first, so a single pass meets it while its child is still there.
            dbRule.db.categoryDao().insert(category(id = "parent", deletedAt = DUE))
            dbRule.db.categoryDao().insert(category(id = "child", parentId = "parent", deletedAt = DUE))
            dbRule.db.categoryDao().insert(category(id = "top"))
            insertRow("live")

            purge()

            assertEquals(listOf("top"), ids("categories"))
        }

    @Test
    fun `a category with a rule, budget or plan stays`() =
        runTest {
            insertAccounts("acc-1")
            val held = listOf("budget", "mother", "plan", "row", "rule")
            held.forEach { dbRule.db.categoryDao().insert(category(id = it, deletedAt = DUE)) }
            dbRule.db.categoryDao().insert(category(id = "young", parentId = "mother", deletedAt = LATE))
            dbRule.db.keywordRuleDao().upsert(userKeywordRule("r", categoryId = "rule"))
            dbRule.db.budgetDao().insert(BudgetEntity("b", "budget", 1L, "2026-11", false, 80, null, 1L, 1L))
            recurring.insertPlan(testPlan(accountId = "acc-1", categoryId = "plan"))
            insertRow("late", deletedAt = LATE, categoryId = "row")

            purge()

            assertEquals(held + "young", ids("categories").sortedBy { it == "young" })
        }

    @Test
    fun `every kind of link at once does not break a foreign key`() =
        runTest {
            pair()
            deleteTransfer(DUE)
            insertAccounts("acc-1")
            insertAccounts("gone", "planned", deletedAt = DUE)
            identifier("gone")
            identifier("planned")
            dbRule.db.accountBalanceSnapshotDao().insert(snapshot(accountId = "gone"))
            dbRule.db.categoryDao().insert(category(id = "parent", deletedAt = DUE))
            dbRule.db.categoryDao().insert(category(id = "child", parentId = "parent", deletedAt = DUE))
            dbRule.db.categoryDao().insert(category(id = "ruled", deletedAt = DUE))
            dbRule.db.keywordRuleDao().upsert(userKeywordRule("r", categoryId = "ruled"))
            insertRow("spend", deletedAt = DUE, accountId = "gone", categoryId = "child")
            insertRefund("refund", of = "spend")
            // A refund recorded before pairing hid its spend: that spend goes only as an orphaned original.
            insertRefund("paired-refund", of = "out")
            dbRule.db.tagDao().insert(tag(deletedAt = DUE))
            dbRule.db.tagDao().insertTagRefs(listOf(tagRef("spend", "tag-1"), tagRef("refund", "tag-1")))
            recurring.insertPlan(testPlan(accountId = "planned"))
            recurring.insertPeriods(listOf(testPeriod(day, status = PeriodStatus.PAID, transactionId = "spend")))

            purge()

            assertEquals(emptyList<String>(), column("PRAGMA foreign_key_check"))
            assertEquals(listOf("paired-refund", "refund"), ids("transactions"))
            assertNull(row("refund")?.refundForTransactionId)
            assertNull(row("paired-refund")?.refundForTransactionId)
            assertEquals(listOf("acc-1", "acc-a", "acc-b", "planned"), ids("accounts"))
            assertEquals(listOf("planned"), column("SELECT accountId FROM account_identifiers"))
            assertEquals(listOf("ruled"), ids("categories"))
            assertEquals(emptyList<String>(), ids("tags"))
        }

    private companion object {
        const val DUE = 100L
        const val CUT = 200L
        const val LATE = 300L
        const val TRANSFER = "transfer"
    }
}
