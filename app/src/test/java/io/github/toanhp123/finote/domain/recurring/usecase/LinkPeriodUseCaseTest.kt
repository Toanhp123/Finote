package io.github.toanhp123.finote.domain.recurring.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.database.tag
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.OPEN
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.PAID
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LinkPeriodUseCaseTest : RecurringAnswerTest() {
    private fun useCase(runner: TransactionRunner = tx) =
        LinkPeriodUseCase(repository, accounts, updateTransaction, runner, clock, sync())

    private suspend fun link(
        periodId: String,
        transactionId: String = "row",
    ) = useCase().invoke(periodId, transactionId)

    private val period = testPeriod(dec(10))

    /** A transfer plan from the tracked bank to [to], with its period of today. */
    private suspend fun insertTransfer(to: String = "cash") {
        insert(testPlan(type = TransactionType.TRANSFER, accountId = "bank", toAccountId = to, start = today))
        insert(period)
    }

    private fun expense(id: String = "row") = testRow(dec(9), id = id, accountId = "bank")

    private fun income() = testRow(dec(9), id = "income", type = TransactionType.INCOME)

    @Test
    fun `another amount pays the period`() =
        runTest {
            insert(testPlan(start = today))
            insert(period)
            ledger.add(testRow(dec(2), amount = 1_100_000))

            assertEquals(ok(), link(period.id))

            assertEquals(PAID, reload(period)?.status)
            assertEquals("row", reload(period)?.transactionId)
            assertEquals(1, rows().size)
        }

    @Test
    fun `a second call is PeriodChanged`() =
        runTest {
            insert(testPlan(start = today))
            insert(period)
            ledger.add(testRow(dec(2), amount = 1_100_000))
            ledger.add(testRow(dec(3), id = "second", amount = 1_100_000))
            link(period.id)

            assertEquals(err(RecurringError.PeriodChanged), link(period.id, "second"))
            assertEquals("row", reload(period)?.transactionId)
        }

    @Test
    fun `a row taken just before the write is refused`() =
        runTest {
            insert(testPlan(start = today))
            insert(testPlan(id = "other", start = today, createdAt = 2))
            val other = testPeriod(today, planId = "other")
            insert(period, other)
            ledger.add(testRow(dec(2), amount = 1_100_000))
            val runner = after { repository.updatePeriod(other.copy(status = PAID, transactionId = "row")) }

            val result = useCase(runner).invoke(period.id, "row")

            assertEquals(err(RecurringError.PeriodChanged), result)
            assertEquals(period, reload(period))
            assertEquals("row", reload(other)?.transactionId)
        }

    @Test
    fun `moving a link reopens the next period`() =
        runTest {
            insert(testPlan(frequency = RecurrenceFrequency.WEEKLY, start = dec(1)))
            ledger.add(testRow(dec(5)))
            val first = testPeriod(dec(1))
            val next = testPeriod(dec(8), status = PAID, transactionId = "row", remindedAt = 5)
            insert(first, next)

            assertEquals(ok(), link(first.id))

            assertEquals(PAID, reload(first)?.status)
            assertEquals("row", reload(first)?.transactionId)
            val reopened = reload(next)
            assertEquals(next.copy(status = OPEN, transactionId = null, updatedAt = clock.millis()), reopened)
        }

    @Test
    fun `a row of the period after next is refused`() =
        runTest {
            insert(testPlan(frequency = RecurrenceFrequency.WEEKLY, start = dec(1)))
            ledger.add(testRow(dec(5)))
            val first = testPeriod(dec(1))
            val later = testPeriod(dec(15), status = PAID, transactionId = "row")
            insert(first, testPeriod(dec(8)), later)

            assertEquals(err(RecurringError.PeriodChanged), link(first.id))
            assertEquals(later, reload(later))
        }

    @Test
    fun `an expense becomes a transfer`() =
        runTest {
            insertTransfer()
            dbRule.db.tagDao().insert(tag())
            ledger.add(expense().copy(amount = 1_200_000, note = "Fake note", postBalance = 5_000_000))
            tags.replaceTransactionTags("row", setOf("tag-1"))
            assertEquals(START_BALANCE - 1_200_000, balance("bank"))
            assertEquals(START_BALANCE, balance())

            assertEquals(ok(), link(period.id))

            val row = rows("bank").single()
            assertEquals("row", row.id)
            assertEquals(TransactionType.TRANSFER, row.type)
            assertEquals("cash", row.toAccountId)
            assertEquals(1_200_000L, row.amount)
            assertEquals("Fake note", row.note)
            assertEquals(noon(dec(9)), row.timestamp)
            assertEquals(5_000_000L, row.postBalance)
            assertEquals(setOf("tag-1"), tags.getTransactionTagIds("row"))
            assertEquals(START_BALANCE - 1_200_000, balance("bank"))
            assertEquals(START_BALANCE + 1_200_000, balance())
            assertEquals("row", reload(period)?.transactionId)
            assertEquals(PAID, reload(period)?.status)
        }

    @Test
    fun `a half whose other side arrived meanwhile is refused`() =
        runTest {
            insertTransfer()
            ledger.add(expense())

            val result = useCase(after { ledger.add(income()) }).invoke(period.id, "row")

            assertEquals(err(RecurringError.PeriodChanged), result)
            assertEquals(TransactionType.EXPENSE, rows("bank").single().type)
            assertEquals(period, reload(period))
            assertEquals(START_BALANCE + 1_000_000, balance())
        }

    @Test
    fun `an income linked by another plan blocks the conversion`() =
        runTest {
            insertTransfer()
            insert(testPlan(id = "salary", type = TransactionType.INCOME, start = dec(9), createdAt = 2))
            ledger.add(expense())
            ledger.add(income())
            insert(testPeriod(dec(9), planId = "salary", status = PAID, transactionId = "income"))

            assertEquals(err(RecurringError.PeriodChanged), link(period.id))
            assertEquals(TransactionType.EXPENSE, rows("bank").single().type)
            assertEquals(period, reload(period))
        }

    @Test
    fun `a NOTE candidate is refused`() =
        runTest {
            insertTransfer()
            ledger.add(income())

            assertEquals(err(RecurringError.PeriodChanged), link(period.id, "income"))
            assertEquals(period, reload(period))
            assertEquals(TransactionType.INCOME, rows().single().type)
        }

    @Test
    fun `an expense is refused once the destination was corrected after it`() =
        runTest {
            insertTransfer()
            ledger.add(expense())
            ledger.add(testRow(dec(10), id = "fix", type = TransactionType.ADJUSTMENT, amount = 5))

            assertEquals(err(RecurringError.PeriodChanged), link(period.id))
            assertEquals(TransactionType.EXPENSE, rows("bank").single().type)
            assertEquals(START_BALANCE - 1_000_000, balance("bank"))
            assertEquals(START_BALANCE + 5, balance())
            assertEquals(period, reload(period))
        }

    @Test
    fun `an expense into a tracked account is refused`() =
        runTest {
            insert(testPlan(type = TransactionType.TRANSFER, toAccountId = "bank", start = today))
            insert(period)
            ledger.add(testRow(dec(9)))

            assertEquals(err(RecurringError.PeriodChanged), link(period.id))
            assertEquals(TransactionType.EXPENSE, rows().single().type)
            assertEquals(period, reload(period))
        }

    @Test
    fun `the next period of an automatic plan is written once after its row moved away`() =
        runTest {
            insert(
                testPlan(frequency = RecurrenceFrequency.WEEKLY, start = dec(1), shouldAutoCreate = true),
            )
            ledger.add(testRow(dec(5)))
            val first = testPeriod(dec(1))
            val next = testPeriod(dec(8), status = PAID, transactionId = "row")
            insert(first, next)

            assertEquals(ok(), link(first.id))
            sync().invoke()

            val written = rows().single { it.id != "row" }
            assertEquals(noon(dec(8)), written.timestamp)
            assertEquals(written.id, reload(next)?.transactionId)
            assertEquals("row", reload(first)?.transactionId)
        }

    @Test
    fun `a refused conversion is an error and nothing changes`() =
        runTest {
            insertTransfer(to = "old")
            ledger.add(expense())

            val result = link(period.id)

            assertEquals(err(RecurringError.Ledger(TransactionError.AccountUnusable)), result)
            assertEquals(TransactionType.EXPENSE, rows("bank").single().type)
            assertEquals(period, reload(period))
        }

    @Test
    fun `the sync after the commit cancels the notification once`() =
        runTest {
            insert(testPlan(start = today))
            insert(period.copy(remindedAt = 5))
            ledger.add(testRow(dec(2), amount = 1_100_000))

            link(period.id)

            assertEquals(listOf("plan"), notifier.cancelled)
        }
}
