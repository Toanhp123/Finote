package io.github.toanhp123.finote.data.recurring.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import io.github.toanhp123.finote.data.account.repository.AccountMergeRepositoryImpl
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.assertStorageFailure
import io.github.toanhp123.finote.data.database.category
import io.github.toanhp123.finote.data.database.storageWrite
import io.github.toanhp123.finote.data.database.transaction
import io.github.toanhp123.finote.domain.recurring.model.LostPeriod
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RecurringRepositoryImplTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val repository by lazy { RecurringRepositoryImpl(dbRule.db) }

    private val jan1 = LocalDate.of(2027, 1, 1)
    private val feb1 = LocalDate.of(2027, 2, 1)

    private suspend fun insertAccounts(vararg ids: String) =
        ids.forEach { dbRule.db.accountDao().insert(account(id = it)) }

    private suspend fun insertRow(
        id: String,
        accountId: String = "cash",
        timestamp: Long = 100L,
    ) = dbRule.db.transactionDao().insert(transaction(id = id, accountId = accountId, timestamp = timestamp))

    private suspend fun insertAdjustment(
        id: String,
        timestamp: Long,
        accountId: String = "cash",
        deletedAt: Long? = null,
    ) = dbRule.db.transactionDao().insert(
        transaction(id = id, accountId = accountId, timestamp = timestamp, type = TransactionType.ADJUSTMENT)
            .copy(adjustmentDirection = AdjustmentDirection.IN, deletedAt = deletedAt),
    )

    @Test
    fun `plan and period round trip`() =
        runTest {
            insertAccounts("cash", "bank")
            dbRule.db.categoryDao().insert(category())
            insertRow("tx-1")
            val plan =
                testPlan(
                    type = TransactionType.TRANSFER,
                    toAccountId = "bank",
                    categoryId = "cat-1",
                    merchantName = "Fake merchant",
                    frequency = RecurrenceFrequency.WEEKLY,
                    interval = 2,
                    nextDue = feb1,
                    shouldAutoCreate = true,
                    autoWriteFrom = LocalDate.of(2027, 1, 15),
                    remindDaysBefore = 3,
                    isActive = false,
                    createdAt = 5L,
                    updatedAt = 6L,
                )
            val later = testPlan(id = "a-later", createdAt = 7L)
            val paid =
                testPeriod(
                    dueDate = jan1,
                    status = PeriodStatus.PAID,
                    transactionId = "tx-1",
                    isWriteBlocked = true,
                    rejectedTransactionIds = setOf("tx-8", "tx-9"),
                    remindedAt = 2L,
                    askedAt = 3L,
                )
            val open = testPeriod(dueDate = feb1)

            repository.insertPlan(later)
            repository.insertPlan(plan)
            repository.insertPeriods(listOf(open, paid))

            assertEquals(plan, repository.getPlan("plan"))
            assertNull(repository.getPlan("missing"))
            assertEquals(listOf(plan, later), repository.getPlans())
            assertEquals(listOf(plan, later), repository.observePlans().first())
            assertEquals(paid, repository.getPeriod(paid.id))
            assertEquals(open, repository.getPeriod(open.id))
            assertEquals(listOf(paid, open), repository.getPeriods("plan"))
            assertEquals(emptyList<Any>(), repository.getPeriods("a-later"))
            assertEquals(listOf(paid, open), repository.observePeriods().first())
            assertEquals(listOf(open), repository.getOpenPeriods())
            assertEquals(paid, repository.getPeriodOfTransaction("tx-1"))
            assertNull(repository.getPeriodOfTransaction("tx-8"))

            val renamed = plan.copy(name = "New name", isActive = true)
            val skipped = open.copy(status = PeriodStatus.SKIPPED, updatedAt = 9L)
            repository.updatePlan(renamed)
            repository.updatePeriod(skipped)
            assertEquals(renamed, repository.getPlan("plan"))
            assertEquals(skipped, repository.getPeriod(open.id))

            repository.deletePeriods(setOf(open.id))
            assertEquals(listOf(paid), repository.getPeriods("plan"))
        }

    @Test
    fun `a second period on the same date is refused`() =
        runTest {
            insertAccounts("cash")
            repository.insertPlan(testPlan())
            repository.insertPeriods(listOf(testPeriod(dueDate = jan1)))

            assertStorageFailure { repository.insertPeriods(listOf(testPeriod(dueDate = jan1, id = "other"))) }
        }

    @Test
    fun `one row cannot pay two periods`() =
        runTest {
            insertAccounts("cash")
            insertRow("tx-1")
            repository.insertPlan(testPlan())
            val first = testPeriod(dueDate = jan1, status = PeriodStatus.PAID, transactionId = "tx-1")
            val second = testPeriod(dueDate = feb1)
            repository.insertPeriods(listOf(first, second))

            assertStorageFailure {
                repository.updatePeriod(second.copy(status = PeriodStatus.PAID, transactionId = "tx-1"))
            }
            assertEquals(second, repository.getPeriod(second.id))
        }

    @Test
    fun `deleting a plan drops its periods and keeps the transaction`() =
        runTest {
            insertAccounts("cash")
            insertRow("tx-1")
            repository.insertPlan(testPlan())
            repository.insertPeriods(
                listOf(testPeriod(dueDate = jan1, status = PeriodStatus.PAID, transactionId = "tx-1")),
            )

            repository.deletePlan("plan")

            assertNull(repository.getPlan("plan"))
            assertEquals(emptyList<Any>(), repository.getPeriods("plan"))
            assertNotNull(dbRule.db.transactionDao().getById("tx-1"))
        }

    @Test
    fun `purging a row clears the link`() =
        runTest {
            insertAccounts("cash")
            insertRow("tx-1")
            repository.insertPlan(testPlan())
            val paid = testPeriod(dueDate = jan1, status = PeriodStatus.PAID, transactionId = "tx-1")
            repository.insertPeriods(listOf(paid))

            dbRule.execSql("DELETE FROM transactions WHERE id = 'tx-1'")

            val cleared = paid.copy(transactionId = null)
            assertEquals(cleared, repository.getPeriod(paid.id))
            assertEquals(listOf(LostPeriod(cleared, isHiddenByPairing = false)), repository.getLostPeriods())
        }

    @Test
    fun `lost periods tell a paired row from a deleted one`() =
        runTest {
            insertAccounts("cash")
            insertRow("live")
            val dao = dbRule.db.transactionDao()
            dao.insert(transaction(id = "deleted", accountId = "cash").copy(deletedAt = 5L))
            dao.insert(transaction(id = "paired", accountId = "cash").copy(deletedAt = 5L, pairedIntoId = "live"))
            repository.insertPlan(testPlan())
            val periods =
                listOf("live", "deleted", "paired").mapIndexed { month, row ->
                    val due = jan1.plusMonths(month.toLong())
                    testPeriod(dueDate = due, status = PeriodStatus.PAID, transactionId = row)
                }
            val skipped = testPeriod(dueDate = jan1.plusMonths(3), status = PeriodStatus.SKIPPED)
            val open = testPeriod(dueDate = jan1.plusMonths(4))
            repository.insertPeriods(periods + skipped + open)

            assertEquals(
                listOf(
                    LostPeriod(periods[1], isHiddenByPairing = false),
                    LostPeriod(periods[2], isHiddenByPairing = true),
                ),
                repository.getLostPeriods(),
            )
        }

    @Test
    fun `unlinked rows leave out linked, deleted and adjustment rows and include the destination side`() =
        runTest {
            insertAccounts("cash", "bank", "other")
            val dao = dbRule.db.transactionDao()
            insertRow("early", timestamp = 99L)
            insertRow("at-from", timestamp = 100L)
            insertRow("linked", timestamp = 150L)
            insertRow("elsewhere", accountId = "other", timestamp = 150L)
            insertRow("at-until", timestamp = 200L)
            dao.insert(transaction(id = "deleted", accountId = "cash", timestamp = 150L).copy(deletedAt = 5L))
            insertAdjustment("adjustment", timestamp = 150L)
            dao.insert(
                transaction(
                    id = "incoming",
                    accountId = "other",
                    toAccountId = "bank",
                    type = TransactionType.TRANSFER,
                    timestamp = 160L,
                ),
            )
            repository.insertPlan(testPlan())
            repository.insertPeriods(
                listOf(
                    testPeriod(dueDate = jan1, status = PeriodStatus.PAID, transactionId = "linked"),
                    testPeriod(dueDate = feb1),
                ),
            )

            val rows = repository.getUnlinkedRows(setOf("cash", "bank"), from = 100L, until = 200L)

            assertEquals(listOf("at-from", "incoming"), rows.map { it.id })
            assertEquals(
                listOf("at-from", "linked", "incoming"),
                repository.getRows(setOf("cash", "bank"), from = 100L, until = 200L).map { it.id },
            )
        }

    @Test
    fun `periods paid by rows come from every plan`() =
        runTest {
            insertAccounts("cash")
            listOf("a", "b", "c").forEach { insertRow(it) }
            repository.insertPlan(testPlan())
            repository.insertPlan(testPlan(id = "other"))
            val later = testPeriod(dueDate = feb1, status = PeriodStatus.PAID, transactionId = "a")
            val earlier = testPeriod(dueDate = jan1, planId = "other", status = PeriodStatus.PAID, transactionId = "b")
            val unasked = testPeriod(dueDate = jan1, status = PeriodStatus.PAID, transactionId = "c")
            repository.insertPeriods(listOf(later, earlier, unasked, testPeriod(dueDate = feb1, planId = "other")))

            assertEquals(listOf(earlier, later), repository.getPeriodsPaidBy(setOf("a", "b", "missing")))
            assertEquals(emptyList<RecurringPeriod>(), repository.getPeriodsPaidBy(emptySet()))
        }

    @Test
    fun `adjustment after a time`() =
        runTest {
            insertAccounts("cash", "other")
            insertAdjustment("live", timestamp = 500L)
            insertAdjustment("deleted", timestamp = 900L, deletedAt = 901L)
            insertAdjustment("elsewhere", timestamp = 900L, accountId = "other")
            insertRow("plain", timestamp = 900L)

            assertTrue(repository.hasAdjustmentAfter(setOf("cash"), 499L))
            assertFalse(repository.hasAdjustmentAfter(setOf("cash"), 500L))
        }

    @Test
    fun `pending notifications`() =
        runTest {
            suspend fun insertLog(
                id: String,
                status: String,
            ) = dbRule.execSql(
                "INSERT INTO notification_logs (id, packageName, title, content, contentHash, postTime, " +
                    "receivedAt, status) VALUES ('$id', 'fake.bank', 'Fake', 'fake', 'hash-$id', 1, 1, '$status')",
            )
            insertLog("parsed", "PARSED")
            assertFalse(repository.hasPendingNotifications())

            insertLog("pending", "PENDING")

            assertTrue(repository.hasPendingNotifications())
        }

    // The amount differs from the plan's, as for an answered question: a row without its period would not match.
    @Test
    fun `the ledger read never holds a payment without its paid period`() =
        runTest {
            insertAccounts("cash")
            repository.insertPlan(testPlan(amount = 300_000))
            val open = testPeriod(dueDate = jan1)
            repository.insertPeriods(listOf(open))
            val cash = checkNotNull(dbRule.db.accountDao().getById("cash"))
            val spent = cash.copy(currentBalance = cash.currentBalance - 300_000)

            repository.observeLedger(0L).test {
                assertEquals(listOf(open), awaitItem().periods)

                repeat(20) { round ->
                    dbRule.db.storageWrite {
                        insertRow("tx-$round")
                        repository.updatePeriod(open.copy(status = PeriodStatus.PAID, transactionId = "tx-$round"))
                        dbRule.db.accountDao().update(spent)
                    }
                    // Waits for the write to show; every emission on the way must be one state of the database.
                    do {
                        val read = awaitItem()
                        val paidBy = read.periods.single().transactionId
                        assertTrue(paidBy == null || read.rows.any { it.id == paidBy })
                        assertEquals(if (paidBy == null) 0 else 1, read.rows.size)
                        val expected = if (paidBy == null) cash else spent
                        assertEquals(expected.currentBalance, read.accounts.single().currentBalance)
                    } while (paidBy != "tx-$round")
                    dbRule.db.storageWrite {
                        repository.updatePeriod(open)
                        dbRule.execSql("DELETE FROM transactions")
                        dbRule.db.accountDao().update(cash)
                    }
                    do {
                        val read = awaitItem()
                        val paidBy = read.periods.single().transactionId
                        assertEquals(if (paidBy == null) 0 else 1, read.rows.size)
                        val expected = if (paidBy == null) cash else spent
                        assertEquals(expected.currentBalance, read.accounts.single().currentBalance)
                    } while (paidBy != null)
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    // The sync books a period and moves the plan past it in one write: apart, the date would drop out of the bills.
    @Test
    fun `the ledger read never holds a moved plan without its period`() =
        runTest {
            insertAccounts("cash")
            val plan = testPlan(nextDue = jan1)
            repository.insertPlan(plan)
            val period = testPeriod(dueDate = jan1)
            val moved = plan.copy(nextDueDate = feb1)

            repository.observeLedger(0L).test {
                assertEquals(listOf(plan), awaitItem().plans)

                // Waits for the write to show; every emission on the way must be one state of the database.
                suspend fun awaitPlan(expected: RecurringPlan) {
                    do {
                        val read = awaitItem()
                        val current = read.plans.orEmpty().single()
                        assertEquals(current == moved, read.periods.isNotEmpty())
                    } while (current != expected)
                }
                repeat(20) {
                    dbRule.db.storageWrite {
                        repository.insertPeriods(listOf(period))
                        repository.updatePlan(moved)
                    }
                    awaitPlan(moved)
                    dbRule.db.storageWrite {
                        repository.deletePeriods(setOf(period.id))
                        repository.updatePlan(plan)
                    }
                    awaitPlan(plan)
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    // A merge moves the plans and drops the source in one write: apart, the bills of a moved plan would drop out.
    @Test
    fun `the ledger read never holds a plan whose account is missing`() =
        runTest {
            insertAccounts("cash")
            val merges = AccountMergeRepositoryImpl(dbRule.db, Clock.systemUTC())

            repository.observeLedger(0L).test {
                // Waits until [done]; every emission on the way must be one state of the database.
                suspend fun awaitPlans(done: (List<RecurringPlan>) -> Boolean) {
                    do {
                        val read = awaitItem()
                        val plans = read.plans.orEmpty()
                        assertTrue(plans.all { plan -> read.accounts.any { it.id == plan.accountId } })
                    } while (!done(plans))
                }
                repeat(20) { round ->
                    val source = "source-$round"
                    dbRule.db.storageWrite {
                        insertAccounts(source)
                        repository.insertPlan(testPlan(id = "plan-$round", accountId = source))
                    }
                    awaitPlans { plans -> plans.any { it.accountId == source } }
                    merges.merge(source, "cash", now = 1L)
                    awaitPlans { plans -> plans.size == round + 1 && plans.all { it.accountId == "cash" } }
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the ledger read holds the live rows from the start time on`() =
        runTest {
            insertAccounts("cash")
            insertRow("before", timestamp = 99L)
            insertRow("at", timestamp = 100L)
            insertRow("later", timestamp = 5_000_000_000_000L)
            dbRule.db.transactionDao().insert(transaction(id = "gone", accountId = "cash").copy(deletedAt = 1L))

            val read = repository.observeLedger(100L).first()

            assertEquals(listOf("later", "at"), read.rows.map { it.id })
        }

    @Test
    fun `plans that cannot be read leave the rows and periods, and the next commit reads them again`() =
        runTest {
            insertAccounts("cash")
            repository.insertPlan(testPlan())
            val period = testPeriod(dueDate = jan1)
            repository.insertPeriods(listOf(period))
            dbRule.execSql("ALTER TABLE recurring_plans RENAME COLUMN createdAt TO renamed")

            repository.observeLedger(0L).test {
                val failed = awaitItem()
                assertNull(failed.plans)
                assertEquals(listOf(period), failed.periods)

                dbRule.execSql("ALTER TABLE recurring_plans RENAME COLUMN renamed TO createdAt")
                dbRule.db.storageWrite { insertRow("tx-1") }

                assertEquals(1, awaitItem().plans?.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a failure inside the ledger read is a storage error`() =
        runTest {
            dbRule.execSql("ALTER TABLE recurring_periods RENAME COLUMN dueDate TO renamed")

            assertStorageFailure { repository.observeLedger(0L).first() }
        }
}
