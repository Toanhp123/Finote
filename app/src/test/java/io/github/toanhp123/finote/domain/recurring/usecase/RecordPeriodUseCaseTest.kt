package io.github.toanhp123.finote.domain.recurring.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.error.ConfirmReason
import io.github.toanhp123.finote.domain.recurring.error.ConfirmReason.AdjustedAfter
import io.github.toanhp123.finote.domain.recurring.error.ConfirmReason.SameAmount
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.OPEN
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.PAID
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.SKIPPED
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RecordPeriodUseCaseTest : RecurringAnswerTest() {
    private fun useCase(
        runner: TransactionRunner = tx,
        pass: SyncRecurringUseCase = sync(),
    ) = RecordPeriodUseCase(repository, accounts, addTransaction, runner, clock, pass)

    private suspend fun record(
        periodId: String,
        date: LocalDate = today,
        amount: Long = 1_000_000,
        vararg confirmed: ConfirmReason,
    ) = useCase().invoke(periodId, amount, date, confirmed.toSet())

    private suspend fun openPeriod(plan: RecurringPlan = testPlan(start = today)) =
        testPeriod(plan.startDate, planId = plan.id).also {
            insert(plan)
            insert(it)
        }

    @Test
    fun `writes one row and pays the period`() =
        runTest {
            val period = openPeriod(testPlan(start = today, merchantName = "Fake merchant"))

            assertEquals(ok(), record(period.id, date = dec(8), amount = 1_200_000))

            val row = rows().single()
            assertEquals(TransactionSource.RECURRING, row.source)
            assertEquals(TransactionType.EXPENSE, row.type)
            assertEquals(1_200_000L, row.amount)
            assertEquals("Rent", row.note)
            assertEquals("Fake merchant", row.merchantName)
            assertEquals(noon(dec(8)), row.timestamp)
            assertEquals(START_BALANCE - 1_200_000, balance())
            val paid = reload(period)
            assertEquals(PAID, paid?.status)
            assertEquals(row.id, paid?.transactionId)
        }

    @Test
    fun `a second call is PeriodChanged and writes nothing`() =
        runTest {
            val period = openPeriod()
            record(period.id)

            assertEquals(err(RecurringError.PeriodChanged), record(period.id))
            assertEquals(1, rows().size)
        }

    @Test
    fun `a period answered just before the write is PeriodChanged`() =
        runTest {
            val period = openPeriod()
            val runner = after { repository.updatePeriod(period.copy(status = SKIPPED)) }

            val result = useCase(runner).invoke(period.id, 1_000_000, today)

            assertEquals(err(RecurringError.PeriodChanged), result)
            assertTrue(rows().isEmpty())
        }

    @Test
    fun `a missing period is NotFound`() =
        runTest {
            assertEquals(err(RecurringError.NotFound), record("missing"))
        }

    @Test
    fun `a matching row is linked instead`() =
        runTest {
            val period = openPeriod()
            ledger.add(testRow(dec(8)))

            assertEquals(ok(), record(period.id, amount = 900_000))

            assertEquals(listOf("row"), rows().map { it.id })
            assertEquals("row", reload(period)?.transactionId)
            assertEquals(PAID, reload(period)?.status)
        }

    @Test
    fun `an exact amount in the list asks first`() =
        runTest {
            val period = openPeriod()
            // Outside the match window, so it is only listed.
            ledger.add(testRow(dec(1), amount = 700_000))

            val refused = record(period.id, amount = 700_000)

            assertEquals(err(RecurringError.NeedsConfirmation(setOf(SameAmount("row")))), refused)
            assertEquals(1, rows().size)
            assertEquals(OPEN, reload(period)?.status)
            assertEquals(ok(), record(period.id, amount = 700_000, confirmed = arrayOf(SameAmount("row"))))
            assertEquals(2, rows().size)
        }

    @Test
    fun `a second row of the same amount asks again`() =
        runTest {
            val period = openPeriod()
            ledger.add(testRow(dec(1), amount = 700_000))
            val seen = record(period.id, amount = 700_000)
            ledger.add(testRow(dec(2), id = "second", amount = 700_000))

            val refused = record(period.id, amount = 700_000, confirmed = arrayOf(SameAmount("row")))

            assertEquals(err(RecurringError.NeedsConfirmation(setOf(SameAmount("row")))), seen)
            assertEquals(
                err(RecurringError.NeedsConfirmation(setOf(SameAmount("row"), SameAmount("second")))),
                refused,
            )
            assertEquals(2, rows().size)
            assertEquals(period, reload(period))
        }

    @Test
    fun `a transfer of the plan's amount out of its account asks before anything is written`() =
        runTest {
            val period = openPeriod()
            ledger.add(testRow(dec(8), type = TransactionType.TRANSFER, toAccountId = "bank"))
            val before = balance()

            assertEquals(err(RecurringError.NeedsConfirmation(setOf(SameAmount("row")))), record(period.id))
            assertEquals(listOf("row"), rows().map { it.id })
            assertEquals(before, balance())
            assertEquals(period, reload(period))

            assertEquals(ok(), record(period.id, confirmed = arrayOf(SameAmount("row"))))
            assertEquals(2, rows().size)
        }

    @Test
    fun `a transfer of the typed amount asks first too`() =
        runTest {
            val period = openPeriod()
            ledger.add(testRow(dec(8), amount = 1_350_000, type = TransactionType.TRANSFER, toAccountId = "bank"))

            val refused = record(period.id, amount = 1_350_000)

            assertEquals(err(RecurringError.NeedsConfirmation(setOf(SameAmount("row")))), refused)
            assertEquals(1, rows().size)
        }

    @Test
    fun `last month's row does not ask`() =
        runTest {
            insert(testPlan(start = nov(10)))
            insert(testPlan(id = "other", start = nov(20), createdAt = 2))
            ledger.add(testRow(nov(10), id = "own"))
            ledger.add(testRow(nov(20), id = "others"))
            val period = testPeriod(today)
            insert(
                testPeriod(nov(10), status = PAID, transactionId = "own"),
                testPeriod(nov(20), planId = "other", status = PAID, transactionId = "others"),
                period,
            )

            assertEquals(ok(), record(period.id))
            assertEquals(3, rows().size)
        }

    @Test
    fun `an adjustment after the date asks`() =
        runTest {
            val period = openPeriod()
            ledger.add(testRow(dec(9), id = "fix", type = TransactionType.ADJUSTMENT, amount = 5))

            assertEquals(
                err(RecurringError.NeedsConfirmation(setOf(AdjustedAfter))),
                record(period.id, date = dec(8)),
            )
            assertEquals(1, rows().size)
            assertEquals(ok(), record(period.id, date = dec(8), confirmed = arrayOf(AdjustedAfter)))
            assertEquals(2, rows().size)
        }

    @Test
    fun `every reason is asked until all are confirmed`() =
        runTest {
            val period = openPeriod()
            ledger.add(testRow(dec(1), amount = 700_000))
            ledger.add(testRow(dec(9), id = "fix", type = TransactionType.ADJUSTMENT, amount = 5))

            val refused = record(period.id, date = dec(8), amount = 700_000, confirmed = arrayOf(SameAmount("row")))

            assertEquals(err(RecurringError.NeedsConfirmation(setOf(SameAmount("row"), AdjustedAfter))), refused)
            assertEquals(2, rows().size)
        }

    @Test
    fun `a tracked account is TooEarly at + 3 and allowed at + 4`() =
        runTest {
            val period = openPeriod(testPlan(accountId = "bank", start = dec(7)))

            assertEquals(err(RecurringError.TooEarly), record(period.id, date = dec(7)))
            assertTrue(rows("bank").isEmpty())
            clock.now = afternoon(dec(11))
            assertEquals(ok(), record(period.id, date = dec(7)))
            assertEquals(1, rows("bank").size)
        }

    @Test
    fun `a transfer into a tracked account waits too`() =
        runTest {
            val plan = testPlan(type = TransactionType.TRANSFER, toAccountId = "bank", start = today)

            assertEquals(err(RecurringError.TooEarly), record(openPeriod(plan).id))
        }

    @Test
    fun `a pending log is StillReading on a tracked account only`() =
        runTest {
            val tracked = openPeriod(testPlan(accountId = "bank", start = dec(1)))
            val cash = openPeriod(testPlan(id = "cash-plan", start = dec(1), createdAt = 2))
            insertPendingLog()

            assertEquals(err(RecurringError.StillReading), record(tracked.id))
            assertTrue(rows("bank").isEmpty())
            assertEquals(ok(), record(cash.id))
        }

    @Test
    fun `TooEarly wins over a row that would match`() =
        runTest {
            val period = openPeriod(testPlan(accountId = "bank", start = dec(7)))
            ledger.add(testRow(dec(7), accountId = "bank"))

            assertEquals(err(RecurringError.TooEarly), record(period.id))
            assertEquals(period, reload(period))
        }

    @Test
    fun `StillReading wins over a row that would match`() =
        runTest {
            val period = openPeriod(testPlan(accountId = "bank", start = dec(1)))
            ledger.add(testRow(dec(1), accountId = "bank"))
            insertPendingLog()

            assertEquals(err(RecurringError.StillReading), record(period.id))
            assertEquals(period, reload(period))
        }

    @Test
    fun `a correction of the destination of a transfer asks too`() =
        runTest {
            dbRule.db.accountDao().insert(account(id = "wallet"))
            val period = openPeriod(testPlan(type = TransactionType.TRANSFER, toAccountId = "wallet", start = today))
            ledger.add(testRow(dec(9), id = "fix", type = TransactionType.ADJUSTMENT, accountId = "wallet"))

            assertEquals(
                err(RecurringError.NeedsConfirmation(setOf(AdjustedAfter))),
                record(period.id, date = dec(8)),
            )
            assertTrue(rows().isEmpty())
        }

    @Test
    fun `a future date is InvalidDate`() =
        runTest {
            val period = openPeriod()

            assertEquals(err(RecurringError.InvalidDate), record(period.id, date = dec(11)))
            assertTrue(rows().isEmpty())
        }

    @Test
    fun `an amount of zero is InvalidAmount`() =
        runTest {
            val period = openPeriod()

            assertEquals(err(RecurringError.InvalidAmount), record(period.id, amount = 0))
            assertTrue(rows().isEmpty())
        }

    @Test
    fun `a refusal of the ledger is an error and the period stays open`() =
        runTest {
            val period = openPeriod(testPlan(accountId = "old", start = today))

            val result = record(period.id)

            assertEquals(err(RecurringError.Ledger(TransactionError.AccountUnusable)), result)
            assertEquals(period, reload(period))
        }

    @Test
    fun `a paused plan can still be answered`() =
        runTest {
            val period = openPeriod(testPlan(start = dec(1), isActive = false))

            assertEquals(ok(), record(period.id))
            assertEquals(1, rows().size)
            assertEquals(PAID, reload(period)?.status)
        }

    @Test
    fun `a matching row of a paused plan is linked too`() =
        runTest {
            val period = openPeriod(testPlan(start = dec(1), isActive = false))
            ledger.add(testRow(dec(2)))

            assertEquals(ok(), record(period.id))
            assertEquals("row", reload(period)?.transactionId)
            assertEquals(1, rows().size)
        }

    @Test
    fun `the sync after the commit cancels the notification once`() =
        runTest {
            insert(testPlan(start = today))
            insert(testPeriod(today, remindedAt = 5))

            record("plan-$today")

            assertEquals(listOf("plan"), notifier.cancelled)
        }

    @Test
    fun `a failing sync after the commit still returns Ok`() =
        runTest {
            val period = openPeriod()

            val result =
                useCase(pass = sync(failingWith(StorageException(IllegalStateException()))))
                    .invoke(period.id, 1_000_000, today)

            assertEquals(Outcome.Ok(Unit), result)
            assertEquals(PAID, reload(period)?.status)
        }

    @Test
    fun `a cancelled sync stays cancelled`() =
        runTest {
            val period = openPeriod()
            val useCase = useCase(pass = sync(failingWith(CancellationException())))

            val thrown = runCatching { useCase.invoke(period.id, 1_000_000, today) }.exceptionOrNull()

            assertTrue(thrown is CancellationException)
        }
}
