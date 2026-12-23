package io.github.toanhp123.finote.domain.recurring.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.account.repository.AccountRepositoryImpl
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.RoomTransactionRunner
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.category
import io.github.toanhp123.finote.data.recurring.repository.RecurringRepositoryImpl
import io.github.toanhp123.finote.data.tag.repository.TagRepositoryImpl
import io.github.toanhp123.finote.data.transaction.mapper.toDomain
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.FakeRecurringNotifier
import io.github.toanhp123.finote.domain.recurring.FakeRecurringScheduler
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.OPEN
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.PAID
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.SKIPPED
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.model.ReminderKind.NEEDS_ANSWER
import io.github.toanhp123.finote.domain.recurring.model.ReminderKind.UPCOMING
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.recurring.testZone
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.AddTransactionUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

private const val START_BALANCE = 10_000_000L

private fun dec(day: Int): LocalDate = LocalDate.of(2026, 12, day)

// 15:00 local, so that noon of the same day is already past.
private fun afternoon(date: LocalDate): Instant = date.atTime(15, 0).atZone(testZone).toInstant()

private fun noon(date: LocalDate): Long =
    date
        .atTime(12, 0)
        .atZone(testZone)
        .toInstant()
        .toEpochMilli()

@RunWith(AndroidJUnit4::class)
@Suppress("LargeClass") // why: one class per use case; every case shares its database, clock and plan helpers
class SyncRecurringUseCaseTest {
    private val today = dec(10)
    private val clock = MutableClock(afternoon(today), testZone)

    @get:Rule
    val dbRule = InMemoryDatabaseRule(clock = clock)

    private val repository by lazy { RecurringRepositoryImpl(dbRule.db) }
    private val accounts by lazy { AccountRepositoryImpl(dbRule.db, clock) }
    private val ledger by lazy { TransactionRepositoryImpl(dbRule.db, clock) }
    private val tx by lazy { RoomTransactionRunner(dbRule.db) }
    private val notifier = FakeRecurringNotifier()
    private val scheduler = FakeRecurringScheduler()

    @Before
    fun insertAccounts() =
        runTest {
            insertAccount("cash")
            insertAccount("bank", bankPackageName = "fake.bank")
        }

    private suspend fun insertAccount(
        id: String,
        balance: Long = START_BALANCE,
        bankPackageName: String? = null,
    ) = dbRule.db.accountDao().insert(
        account(id = id, currentBalance = balance, bankPackageName = bankPackageName),
    )

    private fun writer(repo: RecurringRepository = repository) =
        WriteDuePeriodUseCase(
            repo,
            accounts,
            AddTransactionUseCase(ledger, TagRepositoryImpl(dbRule.db), tx, clock),
            tx,
            clock,
        )

    private fun useCase(
        repo: RecurringRepository = repository,
        writeRepo: RecurringRepository = repo,
    ) = SyncRecurringUseCase(repo, accounts, writer(writeRepo), notifier, scheduler, tx, clock)

    private suspend fun sync(canAsk: Boolean = false) = useCase().invoke(canAsk)

    private suspend fun insert(plan: RecurringPlan) = repository.insertPlan(plan)

    private fun goTo(date: LocalDate) {
        clock.now = afternoon(date)
    }

    private suspend fun periods(planId: String = "plan") = repository.getPeriods(planId)

    private suspend fun period(
        due: LocalDate,
        planId: String = "plan",
    ): RecurringPeriod = periods(planId).single { it.dueDate == due }

    private suspend fun rows(accountId: String = "cash"): List<Transaction> =
        dbRule.db
            .transactionDao()
            .getActiveByAccount(accountId)
            .map { it.toDomain() }
            .sortedBy { it.timestamp }

    private suspend fun balance(accountId: String = "cash") = accounts.getAccount(accountId)?.currentBalance

    private fun assertOpen(
        period: RecurringPeriod,
        isBlocked: Boolean = false,
    ) {
        assertEquals(OPEN, period.status)
        assertNull(period.transactionId)
        assertEquals(isBlocked, period.isWriteBlocked)
    }

    @Test
    fun `a due automatic plan writes one row`() =
        runTest {
            insert(testPlan(start = today, shouldAutoCreate = true, merchantName = "Fake merchant"))

            sync()

            val row = rows().single()
            assertEquals(TransactionSource.RECURRING, row.source)
            assertEquals(TransactionType.EXPENSE, row.type)
            assertEquals("Rent", row.note)
            assertEquals("Fake merchant", row.merchantName)
            assertEquals(1_000_000L, row.amount)
            assertEquals(0L, row.feeAmount)
            assertEquals(clock.millis(), row.timestamp)
            assertEquals(9_000_000L, balance())
            val paid = period(today)
            assertEquals(PAID, paid.status)
            assertEquals(row.id, paid.transactionId)
            val plan = repository.getPlan("plan")
            assertEquals(LocalDate.of(2027, 1, 10), plan?.nextDueDate)

            sync()

            assertEquals(listOf(row), rows())
            assertEquals(listOf(paid), periods())
            assertEquals(plan, repository.getPlan("plan"))
        }

    @Test
    fun `an automatic period waits for its due date`() =
        runTest {
            insert(testPlan(start = dec(11), shouldAutoCreate = true))

            sync()

            assertOpen(period(dec(11)))
            assertTrue(rows().isEmpty())
        }

    @Test
    fun `the write refuses a period that is not open or not due`() =
        runTest {
            insert(testPlan(start = dec(8), frequency = RecurrenceFrequency.DAILY, shouldAutoCreate = true))
            ledger.add(testRow(dec(1), amount = 5))
            val skipped = testPeriod(dec(8), status = SKIPPED)
            val paid = testPeriod(dec(9), status = PAID, transactionId = "row")
            val notDue = testPeriod(today)
            repository.insertPeriods(listOf(skipped, paid, notDue))

            listOf(skipped, paid).forEach { writer().invoke(it.id, today) }
            writer().invoke(notDue.id, dec(9))
            writer().invoke("missing", today)

            assertEquals(1, rows().size)
            assertEquals(listOf(skipped, paid, notDue), periods())
        }

    @Test
    fun `a row is never dated after now`() =
        runTest {
            insert(testPlan(start = dec(11), shouldAutoCreate = true))
            val tomorrow = testPeriod(dec(11))
            repository.insertPeriods(listOf(tomorrow))

            writer().invoke(tomorrow.id, dec(11))

            assertTrue(rows().isEmpty())
            assertEquals(listOf(tomorrow), periods())
        }

    @Test
    fun `an account linked between the phases is not written`() =
        runTest {
            insert(testPlan(start = today, shouldAutoCreate = true))
            val linkedMeanwhile =
                object : RecurringRepository by repository {
                    override suspend fun getPeriod(id: String): RecurringPeriod? {
                        accounts.setBankPackage("cash", "fake.bank", clock.millis())
                        return repository.getPeriod(id)
                    }
                }

            useCase(writeRepo = linkedMeanwhile).invoke()

            assertTrue(rows().isEmpty())
            assertOpen(period(today))
        }

    @Test
    fun `a tracked account is never written`() =
        runTest {
            insert(testPlan(accountId = "bank", start = today, shouldAutoCreate = true))

            sync()

            assertOpen(period(today))
            assertTrue(rows("bank").isEmpty())
            assertEquals(START_BALANCE, balance("bank"))
        }

    @Test
    fun `an early bank row pays the period`() =
        runTest {
            insert(testPlan(accountId = "bank", start = today))
            ledger.add(testRow(dec(8), accountId = "bank", source = TransactionSource.NOTIFICATION_PARSER))

            sync(canAsk = true)

            assertEquals("row", period(today).transactionId)
            assertEquals(PAID, period(today).status)
            goTo(dec(14))
            sync(canAsk = true)
            assertTrue(notifier.sent.isEmpty())
        }

    @Test
    fun `a manual row the day before stops the automatic one`() =
        runTest {
            insert(testPlan(start = today, shouldAutoCreate = true))
            ledger.add(testRow(dec(9)))

            sync()

            assertEquals(listOf("row"), rows().map { it.id })
            assertEquals("row", period(today).transactionId)
        }

    @Test
    fun `three missed periods are written on their dates`() =
        runTest {
            insert(testPlan(start = dec(11), frequency = RecurrenceFrequency.WEEKLY, shouldAutoCreate = true))
            goTo(dec(31))

            sync()

            val due = listOf(dec(11), dec(18), dec(25))
            assertEquals(due.map(::noon), rows().map { it.timestamp })
            assertEquals(rows().map { it.id }, due.map { period(it).transactionId })
            assertEquals(7_000_000L, balance())
        }

    @Test
    fun `a clock set back writes nothing new`() =
        runTest {
            insert(testPlan(start = today, frequency = RecurrenceFrequency.WEEKLY, shouldAutoCreate = true))
            goTo(dec(24))
            sync()
            val written = rows()
            val stored = periods()
            assertEquals(3, written.size)

            goTo(dec(12))
            sync()

            assertEquals(written, rows())
            assertEquals(stored, periods())
        }

    @Test
    fun `a deleted row does not return`() =
        runTest {
            insert(testPlan(start = dec(8), shouldAutoCreate = true))
            sync()
            ledger.softDelete(rows().single().id, clock.millis())

            sync(canAsk = true)
            sync(canAsk = true)

            val reopened = period(dec(8))
            assertOpen(reopened, isBlocked = true)
            assertEquals(0L, reopened.askedAt)
            assertTrue(rows().isEmpty())
            assertTrue(notifier.sent.isEmpty())
        }

    @Test
    fun `no reminder for a row deleted on its due date`() =
        runTest {
            insert(testPlan(start = today, shouldAutoCreate = true))
            sync()
            ledger.softDelete(rows().single().id, clock.millis())

            sync(canAsk = true)

            assertTrue(notifier.sent.isEmpty())
            assertEquals(0L, period(today).remindedAt)
        }

    @Test
    fun `a paused plan sends nothing`() =
        runTest {
            insert(testPlan(start = dec(8), isActive = false))
            repository.insertPeriods(listOf(testPeriod(dec(8))))

            sync(canAsk = true)

            assertTrue(notifier.sent.isEmpty())
            assertNull(period(dec(8)).askedAt)
        }

    @Test
    fun `a row hidden by pairing reopens as normal`() =
        runTest {
            insert(testPlan(accountId = "bank", start = today))
            ledger.add(testRow(dec(9), accountId = "bank"))
            sync()
            assertEquals(PAID, period(today).status)
            ledger.add(testRow(dec(9), id = "pair", accountId = "bank", amount = 999))
            dbRule.execSql("UPDATE transactions SET deletedAt = 1, pairedIntoId = 'pair' WHERE id = 'row'")

            sync()

            val reopened = period(today)
            assertOpen(reopened)
            assertNull(reopened.askedAt)
            ledger.add(testRow(today, id = "real", accountId = "bank"))
            sync()
            assertEquals("real", period(today).transactionId)
        }

    @Test
    fun `linking the account to a bank stops writing`() =
        runTest {
            insert(testPlan(start = today, frequency = RecurrenceFrequency.WEEKLY, shouldAutoCreate = true))
            sync()
            accounts.setBankPackage("cash", "fake.bank", clock.millis())
            goTo(dec(17))

            sync()

            assertEquals(1, rows().size)
            assertOpen(period(dec(17)))
        }

    @Test
    fun `an unusable account opens and writes nothing, and goes on after its return`() =
        runTest {
            insert(testPlan(start = dec(11), frequency = RecurrenceFrequency.WEEKLY, shouldAutoCreate = true))
            sync()
            assertEquals(listOf(dec(11)), periods().map { it.dueDate })
            accounts.setArchived("cash", true, clock.millis())
            sync()
            // The next date is already past the first one from today: it must not move back.
            assertEquals(dec(18), repository.getPlan("plan")?.nextDueDate)

            goTo(dec(20))
            sync()
            goTo(dec(21))
            sync()

            assertEquals(listOf(dec(11)), periods().map { it.dueDate })
            assertTrue(rows().isEmpty())
            val plan = repository.getPlan("plan")
            assertEquals(dec(21), plan?.autoWriteFrom)
            assertEquals(dec(25), plan?.nextDueDate)

            accounts.setArchived("cash", false, clock.millis())
            goTo(dec(25))
            notifier.sent.clear()
            sync(canAsk = true)

            assertOpen(period(dec(11)))
            assertEquals(1, rows().size)
            assertEquals(PAID, period(dec(25)).status)
            assertEquals(listOf(dec(11), dec(25)), periods().map { it.dueDate })
            assertEquals(listOf(NEEDS_ANSWER to dec(11)), notifier.sent.map { it.kind to it.dueDate })
        }

    @Test
    fun `no question is sent while an account cannot be used`() =
        runTest {
            insert(testPlan(start = dec(3)))
            goTo(dec(3))
            sync()
            goTo(today)
            accounts.setArchived("cash", true, clock.millis())
            notifier.sent.clear()

            sync(canAsk = true)

            assertTrue(notifier.sent.isEmpty())

            accounts.setArchived("cash", false, clock.millis())
            sync(canAsk = true)

            assertEquals(listOf(NEEDS_ANSWER to dec(3)), notifier.sent.map { it.kind to it.dueDate })
        }

    @Test
    fun `an adjustment after the due date blocks the write`() =
        runTest {
            insertAccount("spare")
            insertAccount("wallet")
            insertAccount("other")
            insert(testPlan(id = "source", start = dec(8), shouldAutoCreate = true))
            insert(
                testPlan(
                    id = "destination",
                    type = TransactionType.TRANSFER,
                    accountId = "spare",
                    toAccountId = "wallet",
                    start = dec(8),
                    shouldAutoCreate = true,
                ),
            )
            insert(testPlan(id = "earlier", accountId = "other", start = dec(8), shouldAutoCreate = true))
            ledger.add(testRow(dec(9), id = "a1", type = TransactionType.ADJUSTMENT))
            ledger.add(testRow(dec(9), id = "a2", type = TransactionType.ADJUSTMENT, accountId = "wallet"))
            ledger.add(testRow(dec(7), id = "a3", type = TransactionType.ADJUSTMENT, accountId = "other"))

            sync()

            assertOpen(period(dec(8), "source"), isBlocked = true)
            assertOpen(period(dec(8), "destination"), isBlocked = true)
            assertNull(period(dec(8), "destination").askedAt)
            assertTrue(rows("spare").isEmpty())
            assertEquals(PAID, period(dec(8), "earlier").status)
        }

    @Test
    fun `a refused write becomes a question`() =
        runTest {
            dbRule.db.categoryDao().insert(category(id = "salary").copy(type = CategoryType.INCOME))
            insert(testPlan(id = "refused", categoryId = "salary", start = dec(8), shouldAutoCreate = true))
            insert(testPlan(id = "next", amount = 2_000, start = dec(9), shouldAutoCreate = true, createdAt = 2L))

            sync(canAsk = true)

            assertOpen(period(dec(8), "refused"), isBlocked = true)
            assertEquals(PAID, period(dec(9), "next").status)
            assertEquals(listOf(2_000L), rows().map { it.amount })
            assertEquals(START_BALANCE - 2_000, balance())
            assertEquals(listOf("refused"), notifier.sent.map { it.planId })
        }

    @Test
    fun `an overflowing balance blocks one plan only`() =
        runTest {
            insertAccount("rich", balance = Long.MAX_VALUE)
            insert(
                testPlan(
                    id = "over",
                    type = TransactionType.INCOME,
                    accountId = "rich",
                    start = dec(8),
                    shouldAutoCreate = true,
                ),
            )
            insert(testPlan(id = "next", start = dec(9), shouldAutoCreate = true, createdAt = 2L))

            sync()

            assertOpen(period(dec(8), "over"), isBlocked = true)
            assertTrue(rows("rich").isEmpty())
            assertEquals(Long.MAX_VALUE, balance("rich"))
            assertEquals(9_000_000L, balance())
        }

    @Test
    fun `a plan whose dates fail is skipped`() =
        runTest {
            insert(
                testPlan(
                    id = "broken",
                    frequency = RecurrenceFrequency.YEARLY,
                    interval = 1_000_000_000,
                    start = today,
                ),
            )
            insert(testPlan(start = today, shouldAutoCreate = true, createdAt = 2L))

            sync()

            assertTrue(periods("broken").isEmpty())
            assertEquals(1, rows().size)
        }

    @Test
    fun `a paused plan reopens a deleted row and opens nothing`() =
        runTest {
            val plan =
                testPlan(
                    start = dec(1),
                    nextDue = dec(8),
                    frequency = RecurrenceFrequency.WEEKLY,
                    shouldAutoCreate = true,
                    isActive = false,
                )
            insert(plan)
            ledger.add(testRow(dec(1)))
            ledger.softDelete("row", clock.millis())
            repository.insertPeriods(listOf(testPeriod(dec(1), status = PAID, transactionId = "row")))

            sync(canAsk = true)

            assertEquals(listOf(dec(1)), periods().map { it.dueDate })
            assertOpen(period(dec(1)), isBlocked = true)
            assertEquals(plan, repository.getPlan("plan"))
            assertTrue(rows().isEmpty())
            assertTrue(notifier.sent.isEmpty())
        }

    @Test
    fun `two plans, one row`() =
        runTest {
            insert(testPlan(id = "older", accountId = "bank", start = today))
            insert(testPlan(id = "nearer", accountId = "bank", start = dec(11), createdAt = 2L))
            ledger.add(testRow(dec(11), accountId = "bank"))
            goTo(dec(11))

            sync()

            assertOpen(period(today, "older"))
            assertEquals("row", period(dec(11), "nearer").transactionId)
        }

    @Test
    fun `a row saved between the phases is not doubled`() =
        runTest {
            insert(testPlan(start = today, shouldAutoCreate = true))
            val savedMeanwhile =
                object : RecurringRepository by repository {
                    override suspend fun getPeriod(id: String): RecurringPeriod? {
                        ledger.add(testRow(today, id = "manual"))
                        return repository.getPeriod(id)
                    }
                }

            useCase(writeRepo = savedMeanwhile).invoke()

            assertEquals(listOf("manual"), rows().map { it.id })
            assertEquals("manual", period(today).transactionId)
            assertEquals(PAID, period(today).status)
        }

    @Test
    fun `upcoming once`() =
        runTest {
            insert(testPlan(accountId = "bank", start = dec(11)))
            insert(testPlan(id = "later", accountId = "bank", amount = 2, start = dec(13), createdAt = 2L))
            insert(testPlan(id = "late", accountId = "bank", amount = 3, start = dec(9), createdAt = 3L))

            sync()
            sync()
            goTo(dec(11))
            sync()

            val reminder = notifier.sent.single()
            assertEquals(listOf("plan", "Rent"), listOf(reminder.planId, reminder.planName))
            assertEquals(UPCOMING to dec(11), reminder.kind to reminder.dueDate)
            assertFalse("Rent" in reminder.toString())
            assertEquals(clock.millis() - 86_400_000L, period(dec(11)).remindedAt)
            assertNull(period(dec(13), "later").remindedAt)

            goTo(dec(12))
            sync()

            assertEquals(listOf("plan", "later"), notifier.sent.map { it.planId })
        }

    @Test
    fun `not for a daily plan`() =
        runTest {
            insert(testPlan(accountId = "bank", start = today, frequency = RecurrenceFrequency.DAILY))
            insert(
                testPlan(
                    id = "every30",
                    accountId = "bank",
                    amount = 2,
                    start = today,
                    frequency = RecurrenceFrequency.DAILY,
                    interval = 30,
                    createdAt = 2L,
                ),
            )

            sync()

            assertEquals(listOf(today, dec(11)), periods().map { it.dueDate })
            assertEquals(listOf("every30"), notifier.sent.map { it.planId })
        }

    @Test
    fun `a question only with canAsk and no pending log`() =
        runTest {
            insert(testPlan(start = today, remindDaysBefore = 0))
            insert(testPlan(id = "tracked", accountId = "bank", start = today, remindDaysBefore = 0, createdAt = 2L))
            sync()
            assertEquals(listOf(UPCOMING, UPCOMING), notifier.sent.map { it.kind })
            notifier.sent.clear()
            insertPendingLog()
            sync(canAsk = true)
            assertTrue(notifier.sent.isEmpty())
            dbRule.execSql("DELETE FROM notification_logs")
            sync()
            assertTrue(notifier.sent.isEmpty())

            sync(canAsk = true)
            sync(canAsk = true)

            assertEquals(listOf("plan" to NEEDS_ANSWER), notifier.sent.map { it.planId to it.kind })
            goTo(dec(13))
            sync(canAsk = true)
            assertEquals(1, notifier.sent.size)
            goTo(dec(14))
            sync(canAsk = true)
            sync(canAsk = true)
            assertEquals(listOf("plan", "tracked"), notifier.sent.map { it.planId })
        }

    @Test
    fun `only the question when both are due`() =
        runTest {
            insert(testPlan(start = today))

            sync(canAsk = true)
            sync()

            assertEquals(listOf(NEEDS_ANSWER), notifier.sent.map { it.kind })
            assertEquals(clock.millis(), period(today).remindedAt)
            assertEquals(clock.millis(), period(today).askedAt)
        }

    @Test
    fun `a question beats the upcoming of a later period`() =
        runTest {
            insert(testPlan(start = dec(8), frequency = RecurrenceFrequency.WEEKLY, remindDaysBefore = 7))

            sync(canAsk = true)

            assertEquals(listOf(NEEDS_ANSWER to dec(8)), notifier.sent.map { it.kind to it.dueDate })
            assertEquals(clock.millis(), period(dec(15)).remindedAt)
        }

    @Test
    fun `three late periods of an ask-first plan send one question`() =
        runTest {
            val start = LocalDate.of(2026, 11, 26)
            insert(testPlan(start = start, frequency = RecurrenceFrequency.WEEKLY))

            sync(canAsk = true)

            assertEquals(listOf(today), notifier.sent.map { it.dueDate })
            assertEquals(List(3) { clock.millis() }, periods().map { it.askedAt })
        }

    @Test
    fun `reminders wait while notifications are off`() =
        runTest {
            insert(testPlan(start = today))
            notifier.isOn = false

            sync(canAsk = true)

            assertTrue(notifier.sent.isEmpty())
            assertNull(period(today).remindedAt)
            assertNull(period(today).askedAt)
            notifier.isOn = true
            sync(canAsk = true)
            assertEquals(1, notifier.sent.size)
        }

    @Test
    fun `a cancelled pass still sends what it marked`() =
        runTest {
            insert(testPlan(start = today))
            val parent = Job()
            val cancelledWhileMarking =
                object : RecurringRepository by repository {
                    override suspend fun updatePeriod(period: RecurringPeriod) {
                        repository.updatePeriod(period)
                        parent.cancel()
                        // The next suspension point throws unless the block is not cancellable.
                        yield()
                    }
                }

            val job = launch(parent) { useCase(cancelledWhileMarking).invoke(canAsk = true) }
            job.join()

            assertTrue(job.isCancelled)
            assertEquals(1, notifier.sent.size)
            assertEquals(clock.millis(), period(today).askedAt)
        }

    @Test
    fun `a paid period cancels the notification`() =
        runTest {
            insert(testPlan(accountId = "bank", start = dec(11)))
            insert(testPlan(id = "auto", amount = 2_000, start = dec(11), shouldAutoCreate = true, createdAt = 2L))
            sync()
            assertEquals(listOf("plan", "auto"), notifier.sent.map { it.planId })
            sync()
            assertTrue(notifier.cancelled.isEmpty())

            ledger.add(testRow(today, accountId = "bank"))
            sync()
            assertEquals(listOf("plan"), notifier.cancelled)

            goTo(dec(11))
            notifier.cancelled.clear()
            sync()
            assertEquals(listOf("plan", "auto"), notifier.cancelled)
        }

    @Test
    fun `paying an older period keeps the notification of a newer open one`() =
        runTest {
            val start = LocalDate.of(2026, 11, 26)
            insert(testPlan(start = start, frequency = RecurrenceFrequency.WEEKLY))
            sync(canAsk = true)
            ledger.add(testRow(start))

            sync(canAsk = true)

            assertEquals(PAID, period(start).status)
            assertTrue(notifier.cancelled.isEmpty())
        }

    @Test
    fun `a pass that failed before the cancel is made up by the next one`() =
        runTest {
            insert(testPlan(accountId = "bank", start = dec(11)))
            sync()
            insert(testPlan(id = "auto", amount = 2_000, start = today, shouldAutoCreate = true, createdAt = 2L))
            ledger.add(testRow(today, accountId = "bank"))
            val failingAfterTheMatch =
                object : RecurringRepository by repository {
                    override suspend fun getPeriod(id: String): RecurringPeriod? =
                        throw StorageException(IllegalStateException())
                }

            val failure = runCatching { useCase(writeRepo = failingAfterTheMatch).invoke() }.exceptionOrNull()
            assertTrue(failure is StorageException)
            assertEquals(PAID, period(dec(11)).status)
            assertTrue(notifier.cancelled.isEmpty())
            sync()

            assertEquals(listOf("plan"), notifier.cancelled)
        }

    @Test
    fun `the old notification is cancelled before the new one is sent`() =
        runTest {
            insert(testPlan(start = dec(3), frequency = RecurrenceFrequency.WEEKLY))
            goTo(dec(3))
            sync()
            notifier.events.clear()
            ledger.add(testRow(dec(3)))
            goTo(today)

            sync()

            assertEquals(listOf("cancel plan", "notify plan"), notifier.events)
        }

    // One late question (Dec 8) and, in the same pass, a suppressed "upcoming" for Dec 15.
    private suspend fun askDec8AndMarkDec15() {
        insert(testPlan(start = dec(8), frequency = RecurrenceFrequency.WEEKLY, remindDaysBefore = 7))
        sync(canAsk = true)
    }

    @Test
    fun `paying the asked period cancels, though a later one is marked`() =
        runTest {
            askDec8AndMarkDec15()
            ledger.add(testRow(dec(8)))

            sync()

            assertEquals(listOf("plan"), notifier.cancelled)
        }

    @Test
    fun `paying a period that was only marked keeps the question`() =
        runTest {
            askDec8AndMarkDec15()
            goTo(dec(12))
            ledger.add(testRow(dec(12)))

            sync()

            assertEquals(PAID, period(dec(15)).status)
            assertTrue(notifier.cancelled.isEmpty())
        }

    @Test
    fun `a later question survives the paid period announced before it`() =
        runTest {
            insert(
                testPlan(
                    accountId = "bank",
                    start = dec(8),
                    frequency = RecurrenceFrequency.WEEKLY,
                    remindDaysBefore = 7,
                ),
            )
            goTo(dec(8))
            sync()
            notifier.events.clear()
            goTo(dec(12))
            ledger.add(testRow(dec(12), accountId = "bank"))
            sync(canAsk = true)
            assertEquals(listOf("cancel plan", "notify plan"), notifier.events)
            notifier.events.clear()

            sync()

            assertTrue(notifier.events.isEmpty())
        }

    @Test
    fun `a deleted row does not hide which period was announced`() =
        runTest {
            insert(testPlan(start = dec(1), nextDue = dec(29), frequency = RecurrenceFrequency.WEEKLY))
            repository.insertPeriods(listOf(testPeriod(dec(1), askedAt = 5L), testPeriod(dec(8), status = PAID)))
            sync()
            assertOpen(period(dec(8)), isBlocked = true)
            assertTrue(notifier.cancelled.isEmpty())

            ledger.add(testRow(dec(1)))
            sync()

            assertEquals(listOf("plan"), notifier.cancelled)
        }

    @Test
    fun `the scheduler follows active plans`() =
        runTest {
            sync()
            assertEquals(false, scheduler.isEnabled)

            val plan = testPlan(start = today)
            insert(plan)
            sync()
            assertEquals(true, scheduler.isEnabled)

            repository.updatePlan(plan.copy(isActive = false))
            sync()
            assertEquals(false, scheduler.isEnabled)
        }

    private suspend fun insertPendingLog() =
        dbRule.execSql(
            "INSERT INTO notification_logs (id, packageName, title, content, contentHash, postTime, " +
                "receivedAt, status) VALUES ('log', 'fake.bank', 'Fake', 'fake', 'hash', 1, 1, 'PENDING')",
        )
}
