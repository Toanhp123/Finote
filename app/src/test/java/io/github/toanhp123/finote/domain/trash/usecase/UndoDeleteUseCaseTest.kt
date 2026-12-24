package io.github.toanhp123.finote.domain.trash.usecase

import androidx.room3.useWriterConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.account.repository.AccountMergeRepositoryImpl
import io.github.toanhp123.finote.data.account.repository.AccountRepositoryImpl
import io.github.toanhp123.finote.data.category.repository.CategoryRepositoryImpl
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.RoomTransactionRunner
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.category
import io.github.toanhp123.finote.data.database.storageWrite
import io.github.toanhp123.finote.data.database.tag
import io.github.toanhp123.finote.data.database.tagRef
import io.github.toanhp123.finote.data.recurring.repository.RecurringRepositoryImpl
import io.github.toanhp123.finote.data.tag.repository.TagRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.LedgerWriter
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.TransferPairRepositoryImpl
import io.github.toanhp123.finote.data.trash.repository.TrashRepositoryImpl
import io.github.toanhp123.finote.domain.budget.FakeNotificationPromptRepository
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.recurring.FakeRecurringNotifier
import io.github.toanhp123.finote.domain.recurring.FakeRecurringScheduler
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlanDraft
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.recurring.testZone
import io.github.toanhp123.finote.domain.recurring.usecase.SaveRecurringPlanUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.SyncRecurringUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.WriteDuePeriodUseCase
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.service.buildPairedTransfer
import io.github.toanhp123.finote.domain.transaction.usecase.AddTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.DeleteTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.UnpairTransferUseCase
import io.github.toanhp123.finote.domain.trash.error.UndoError
import io.github.toanhp123.finote.domain.trash.model.DeleteReceipt
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.LocalDate

/** Today is 2026-12-23, 15:00. Rows are dated in early December unless a test says otherwise. */
@RunWith(AndroidJUnit4::class)
class UndoDeleteUseCaseTest {
    private val clock =
        MutableClock(
            dec(23).atTime(15, 0).atZone(testZone).toInstant(),
            testZone,
        )

    @get:Rule
    val dbRule = InMemoryDatabaseRule(clock = clock)

    private val accounts by lazy { AccountRepositoryImpl(dbRule.db, clock) }
    private val ledgerRows by lazy { TransactionRepositoryImpl(dbRule.db, clock) }
    private val recurring by lazy { RecurringRepositoryImpl(dbRule.db) }
    private val categories by lazy { CategoryRepositoryImpl(dbRule.db) }
    private val trash by lazy { TrashRepositoryImpl(dbRule.db, clock) }
    private val tx by lazy { RoomTransactionRunner(dbRule.db) }
    private val notifier = FakeRecurringNotifier()
    private val sync by lazy {
        val add = AddTransactionUseCase(ledgerRows, TagRepositoryImpl(dbRule.db), tx, clock)
        val write = WriteDuePeriodUseCase(recurring, accounts, add, tx, clock)
        SyncRecurringUseCase(recurring, accounts, write, notifier, FakeRecurringScheduler(), tx, clock)
    }
    private val delete by lazy {
        val deleteTransaction = DeleteTransactionUseCase(ledgerRows, tx, clock)
        DeleteWithUndoUseCase(deleteTransaction, ledgerRows, accounts, categories, recurring, tx)
    }
    private val undo by lazy { UndoDeleteUseCase(ledgerRows, accounts, recurring, trash, tx, clock) }

    private val changed = Outcome.Err(UndoError.CHANGED)

    @Before
    fun insertAccounts() =
        runTest {
            insertAccount("cash")
            insertAccount("bank", bank = "fake.bank")
        }

    private fun dec(day: Int): LocalDate = LocalDate.of(2026, 12, day)

    private fun noon(day: Int): Long =
        dec(day)
            .atTime(12, 0)
            .atZone(testZone)
            .toInstant()
            .toEpochMilli()

    private fun later(time: Duration = Duration.ofMinutes(1)) {
        clock.now = clock.now.plus(time)
    }

    private suspend fun insertAccount(
        id: String,
        balance: Long = START,
        bank: String? = null,
    ) = dbRule.db.accountDao().insert(account(id = id, currentBalance = balance, bankPackageName = bank))

    private suspend fun row(id: String) = checkNotNull(ledgerRows.getTransaction(id))

    private suspend fun book(vararg rows: Transaction) = rows.forEach { ledgerRows.add(it) }

    private fun spend(
        id: String,
        amount: Long = 200_000,
        day: Int = 10,
        accountId: String = "cash",
    ) = testRow(dec(day), id = id, amount = amount, accountId = accountId, createdAt = noon(day))

    private fun income(
        id: String,
        amount: Long = 100_000,
        accountId: String = "cash",
    ) = spend(id, amount, accountId = accountId).copy(type = TransactionType.INCOME)

    private fun refund(
        id: String,
        of: String,
        amount: Long,
    ) = spend(id, amount, day = 11).copy(type = TransactionType.REFUND, refundForTransactionId = of)

    private fun bankRow(
        id: String,
        type: TransactionType,
        accountId: String,
    ) = spend(id, accountId = accountId).copy(type = type, source = TransactionSource.NOTIFICATION_PARSER)

    /** A monthly plan of 1,000,000 on "cash"; moved past its periods so the sync opens none of its own. */
    private suspend fun plan(
        vararg periods: RecurringPeriod,
        plan: RecurringPlan = testPlan(nextDue = LocalDate.of(2027, 6, 1)),
    ) {
        recurring.insertPlan(plan)
        recurring.insertPeriods(periods.toList())
    }

    private fun paid(
        day: LocalDate,
        by: String,
    ) = testPeriod(day, status = PeriodStatus.PAID, transactionId = by)

    private suspend fun period(day: LocalDate) = checkNotNull(recurring.getPeriod("plan-$day"))

    private suspend fun rows(sql: String): List<Map<String, String?>> =
        dbRule.db.useWriterConnection { connection ->
            connection.usePrepared(sql) { statement ->
                buildList {
                    while (statement.step()) {
                        add(
                            (0 until statement.getColumnCount()).associate {
                                statement.getColumnName(it) to
                                    if (statement.isNull(it)) null else statement.getText(it)
                            },
                        )
                    }
                }
            }
        }

    /** Every row an undo could change. Each rebuild stamps `updatedAt` of accounts and snapshots, so it is left out. */
    private suspend fun ledger(): Map<String, List<Map<String, String?>>> =
        listOf(
            "transactions",
            "accounts",
            "account_balance_snapshots",
            "transaction_tag_cross_ref",
            "recurring_plans",
            "recurring_periods",
        ).associateWith { table ->
            val stored = rows("SELECT * FROM $table ORDER BY 1, 2")
            val isRebuilt = table == "accounts" || table == "account_balance_snapshots"
            if (isRebuilt) stored.map { it - "updatedAt" } else stored
        }

    /** A rebuild also writes the months that passed since the last one, so rebuild before reading. */
    private suspend fun settled(): Map<String, List<Map<String, String?>>> {
        rows("SELECT id FROM accounts WHERE deletedAt IS NULL").forEach {
            accounts.rebuildBalance(checkNotNull(it["id"]))
        }
        return ledger()
    }

    private suspend fun deleted(id: String): DeleteReceipt =
        checkNotNull((delete(id) as Outcome.Ok).value).receipt.also { later() }

    private suspend fun assertUndoIsExact(id: String) {
        val before = settled()
        val receipt = deleted(id)
        assertNotEquals(before, ledger())

        assertEquals(Outcome.Ok(Unit), undo(receipt))

        assertEquals(before, ledger())
    }

    private suspend fun assertRefused(
        receipt: DeleteReceipt,
        error: Outcome<Unit, UndoError> = changed,
    ) {
        val before = settled()

        assertEquals(error, undo(receipt))

        assertEquals(before, ledger())
    }

    @Test
    fun `a spend, an income and a refund come back exactly`() =
        runTest {
            dbRule.db.categoryDao().insert(category(id = "food"))
            val excluded = spend("s", 100_000).copy(categoryId = "food", isExcludedFromAnalytics = true)
            val back = refund("f", of = "s", amount = 40_000).copy(categoryId = "food", isExcludedFromAnalytics = true)
            book(excluded, back, income("i"))

            assertUndoIsExact("s")
            assertUndoIsExact("i")
            assertUndoIsExact("f")
        }

    @Test
    fun `a transfer with a fee comes back exactly`() =
        runTest {
            book(spend("move").copy(type = TransactionType.TRANSFER, toAccountId = "bank", feeAmount = 1_100))

            assertUndoIsExact("move")
        }

    @Test
    fun `an auto-paired transfer comes back exactly`() =
        runTest {
            val debit = bankRow("debit", TransactionType.EXPENSE, "cash")
            val credit = bankRow("credit", TransactionType.INCOME, "bank")
            book(debit)
            dbRule.db.storageWrite {
                LedgerWriter(dbRule.db, clock)
                    .insertPaired(buildPairedTransfer(debit, credit, "move", noon(10)), credit, debit, noon(10))
            }

            assertUndoIsExact("move")

            val unpair = UnpairTransferUseCase(ledgerRows, TransferPairRepositoryImpl(dbRule.db, clock), tx, clock)
            assertEquals(Outcome.Ok(Unit), unpair("move"))
        }

    @Test
    fun `a bank row on a provisional account does not move its start`() =
        runTest {
            val young = account(id = "young", currentBalance = START).copy(isInitialized = false)
            dbRule.db.accountDao().insert(young)
            // A recompute would move the start to 9,200,000.
            book(bankRow("r", TransactionType.EXPENSE, "young").copy(postBalance = 9_000_000))

            assertUndoIsExact("r")
        }

    @Test
    fun `a future row comes back exactly`() =
        runTest {
            book(testRow(LocalDate.of(2027, 2, 10), id = "r", createdAt = noon(23)), spend("s"))

            assertUndoIsExact("r")
        }

    @Test
    fun `a tagged row keeps its tags`() =
        runTest {
            book(spend("r"))
            dbRule.db.tagDao().insert(tag(id = "t"))
            dbRule.db.tagDao().insertTagRefs(listOf(tagRef("r", "t")))

            assertUndoIsExact("r")
        }

    @Test
    fun `a period paid by the row is paid by it again after a sync`() =
        runTest {
            book(spend("r", 1_000_000, day = 20))
            plan(testPeriod(dec(20)))
            sync()
            assertEquals("r", period(dec(20)).transactionId)
            val before = settled()
            val receipt = deleted("r")
            sync()
            assertEquals(PeriodStatus.OPEN, period(dec(20)).status)

            assertEquals(Outcome.Ok(Unit), undo(receipt))

            assertEquals(before, ledger())
            sync()
            assertEquals(before, ledger())
        }

    @Test
    fun `a period deleted with its plan stays gone`() =
        runTest {
            val october = LocalDate.of(2026, 10, 1)
            book(spend("r"))
            plan(paid(october, by = "r"))
            val receipt = deleted("r")
            recurring.deletePlan("plan")

            assertEquals(Outcome.Ok(Unit), undo(receipt))

            assertNull(row("r").deletedAt)
            assertNull(recurring.getPeriod("plan-$october"))
        }

    @Test
    fun `a refund takes what its spend became meanwhile`() =
        runTest {
            dbRule.db.categoryDao().insert(category(id = "food"))
            book(spend("s", 100_000), refund("f", of = "s", amount = 40_000))
            val receipt = deleted("f")
            ledgerRows.update(row("s").copy(categoryId = "food", isExcludedFromAnalytics = true))

            assertEquals(Outcome.Ok(Unit), undo(receipt))

            val back = row("f")
            assertNull(back.deletedAt)
            assertEquals("food", back.categoryId)
            assertTrue(back.isExcludedFromAnalytics)
        }

    @Test
    fun `a period linked by hand is paid by the row again after a sync`() =
        runTest {
            val october = LocalDate.of(2026, 10, 1)
            book(spend("r"))
            plan(paid(october, by = "r"))
            val before = settled()
            val receipt = deleted("r")
            sync()
            assertEquals(PeriodStatus.OPEN, period(october).status)

            assertEquals(Outcome.Ok(Unit), undo(receipt))

            assertEquals(before, ledger())
        }

    @Test
    fun `a period another row paid before the delete does not refuse`() =
        runTest {
            book(spend("other", 1_000_000, day = 1), spend("r", 1_000_000, day = 2))
            plan(paid(dec(1), by = "other"))

            assertUndoIsExact("r")
        }

    @Test
    fun `a rejected period does not refuse`() =
        runTest {
            book(spend("other", 1_000_000, day = 1), spend("r", 1_000_000, day = 2))
            // Paid after any delete of this test, so only the rejection lets the undo through.
            val answered = clock.millis() + Duration.ofDays(1).toMillis()
            plan(paid(dec(1), by = "other").copy(rejectedTransactionIds = setOf("r"), updatedAt = answered))

            assertUndoIsExact("r")
        }

    @Test
    fun `an archived account does not refuse`() =
        runTest {
            book(spend("r"))
            val before = settled()
            val receipt = deleted("r")
            accounts.setArchived("cash", true, clock.millis())

            assertEquals(Outcome.Ok(Unit), undo(receipt))

            accounts.setArchived("cash", false, clock.millis())
            assertEquals(before, ledger())
        }

    @Test
    fun `an undone bank row can still pair`() =
        runTest {
            book(bankRow("r", TransactionType.EXPENSE, "bank"))

            assertUndoIsExact("r")

            assertEquals(row("r").createdAt, row("r").updatedAt)
            val candidates = dbRule.db.transferPairDao().getPairCandidates(200_000, noon(10), noon(10))
            assertEquals(listOf("r"), candidates.map { it.id })
        }

    @Test
    fun `a row restored from the trash meanwhile is Ok and not written again`() =
        runTest {
            book(spend("r"))
            val receipt = deleted("r")
            trash.restoreLedger(emptySet(), setOf("r"), clock.millis())
            later()
            val before = settled()

            assertEquals(Outcome.Ok(Unit), undo(receipt))

            assertEquals(before, ledger())
        }

    @Test
    fun `a row changed in the trash refuses the undo`() =
        runTest {
            insertAccount("source")
            // "again" is on "bank", so the merge into "cash" does not refuse it by itself.
            book(spend("moved", accountId = "source"), spend("again", accountId = "bank"), spend("purged"))
            val moved = deleted("moved")
            val again = deleted("again")
            val purged = deleted("purged")

            AccountMergeRepositoryImpl(dbRule.db, clock).merge("source", "cash", clock.millis())
            trash.restoreLedger(emptySet(), setOf("again"), clock.millis())
            later()
            ledgerRows.softDelete("again", clock.millis())
            dbRule.execSql("DELETE FROM transactions WHERE id = 'purged'")

            assertRefused(moved)
            assertRefused(again)
            assertRefused(purged)
        }

    @Test
    fun `a deleted account refuses the undo`() =
        runTest {
            book(spend("r"), spend("move").copy(type = TransactionType.TRANSFER, toAccountId = "bank"))
            val spent = deleted("r")
            val moved = deleted("move")

            accounts.softDelete("bank", clock.millis())
            assertRefused(moved)

            accounts.softDelete("cash", clock.millis())
            assertRefused(spent)
        }

    @Test
    fun `a moved start refuses the undo`() =
        runTest {
            val young = account(id = "young", currentBalance = START).copy(isInitialized = false)
            dbRule.db.accountDao().insert(young)
            book(spend("r"), spend("locked", accountId = "young"))
            val spent = deleted("r")
            val locked = deleted("locked")

            accounts.setInitialBalance("cash", START + 1, clock.millis())
            // The same number, but fixed now: it was set without the row.
            accounts.setInitialBalance("young", START, clock.millis())

            assertRefused(spent)
            assertRefused(locked)
        }

    @Test
    fun `a correction made after the delete refuses the undo`() =
        runTest {
            book(spend("r"), spend("m", accountId = "bank"))
            val spent = deleted("r")
            val merged = deleted("m")

            book(
                testRow(
                    dec(23),
                    id = "adj",
                    amount = 5_000,
                    type = TransactionType.ADJUSTMENT,
                    source = TransactionSource.ADJUSTMENT,
                    at = clock.millis(),
                    createdAt = clock.millis(),
                ),
            )
            val source = account(id = "old", deletedAt = clock.millis()).copy(mergedIntoId = "bank")
            dbRule.db.accountDao().insert(source)

            assertRefused(spent)
            assertRefused(merged)
        }

    @Test
    fun `a receipt period paid by another row or skipped refuses the undo`() =
        runTest {
            val october = LocalDate.of(2026, 10, 1)
            book(spend("r"), spend("other"))
            plan(paid(october, by = "r"))
            val receipt = deleted("r")

            recurring.updatePeriod(paid(october, by = "other"))
            assertRefused(receipt)

            recurring.updatePeriod(testPeriod(october, status = PeriodStatus.SKIPPED))
            assertRefused(receipt)
        }

    @Test
    fun `a period paid by the plan after the delete refuses the undo`() =
        runTest {
            book(spend("r", 1_000_000, day = 23))
            val automatic = testPlan(start = dec(24), shouldAutoCreate = true)
            plan(testPeriod(dec(24)), plan = automatic)
            val receipt = deleted("r")

            later(Duration.ofDays(1))
            sync()

            assertEquals(PeriodStatus.PAID, period(dec(24)).status)
            assertNotEquals("r", period(dec(24)).transactionId)
            assertRefused(receipt)
        }

    @Test
    fun `a period made by a schedule edit and then paid refuses the undo`() =
        runTest {
            book(spend("r", 1_000_000, day = 23))
            plan(plan = testPlan(start = dec(1), nextDue = LocalDate.of(2027, 6, 1)))
            val receipt = deleted("r")
            book(spend("other", 1_000_000, day = 23))
            val save =
                SaveRecurringPlanUseCase(
                    recurring,
                    accounts,
                    categories,
                    FakeNotificationPromptRepository(),
                    notifier,
                    tx,
                    clock,
                    sync,
                )

            save(
                RecurringPlanDraft(
                    id = "plan",
                    name = "Rent",
                    amount = 1_000_000,
                    type = TransactionType.EXPENSE,
                    accountId = "cash",
                    toAccountId = null,
                    categoryId = null,
                    merchantName = null,
                    frequency = RecurrenceFrequency.MONTHLY,
                    intervalCount = 1,
                    startDate = dec(23),
                    remindDaysBefore = 1,
                    shouldAutoCreate = false,
                ),
            )

            assertEquals("other", recurring.getPeriodOfTransaction("other")?.transactionId)
            assertRefused(receipt)
        }

    @Test
    fun `a refund that no longer fits refuses the undo`() =
        runTest {
            book(spend("s", 100_000), refund("f", of = "s", amount = 60_000))
            book(refund("g", of = "s", amount = 60_000))
            ledgerRows.softDelete("g", clock.millis())
            val spent = deleted("s")
            // A refund of a deleted spend keeps its link on the way back.
            trash.restoreLedger(emptySet(), setOf("g"), clock.millis())
            assertRefused(spent)

            book(spend("t", 100_000), refund("h", of = "t", amount = 60_000))
            val refunded = deleted("h")
            book(refund("i", of = "t", amount = 60_000))
            assertRefused(refunded)
        }

    @Test
    fun `an overflow is AMOUNT_OVERFLOW and nothing is written`() =
        runTest {
            insertAccount("full", balance = Long.MAX_VALUE - 10)
            book(income("in", amount = 5, accountId = "full"))
            val receipt = deleted("in")
            book(income("more", amount = 8, accountId = "full"))

            assertRefused(receipt, Outcome.Err(UndoError.AMOUNT_OVERFLOW))
        }

    private companion object {
        const val START = 10_000_000L
    }
}
