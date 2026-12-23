package io.github.toanhp123.finote.domain.recurring.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.OPEN
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.PAID
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.SKIPPED
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReopenPeriodUseCaseTest : RecurringAnswerTest() {
    private fun useCase() = ReopenPeriodUseCase(repository, ledger, tx, clock, sync())

    @Test
    fun `not this one keeps the row, blocks writing and matches the real row next day`() =
        runTest {
            insert(testPlan(start = today, shouldAutoCreate = true))
            ledger.add(testRow(dec(9), id = "wrong"))
            val period = testPeriod(today, status = PAID, transactionId = "wrong", rejectedTransactionIds = setOf("x"))
            insert(period)

            assertEquals(ok(), useCase().invoke(period.id))

            val open = reload(period)
            assertEquals(OPEN, open?.status)
            assertNull(open?.transactionId)
            assertEquals(true, open?.isWriteBlocked)
            assertEquals(setOf("x", "wrong"), open?.rejectedTransactionIds)
            assertEquals(0L, open?.remindedAt)
            assertEquals(0L, open?.askedAt)
            assertEquals(listOf("wrong"), rows().map { it.id })

            clock.now = afternoon(dec(11))
            ledger.add(testRow(dec(11), id = "real"))
            sync().invoke()

            assertEquals(PAID, reload(period)?.status)
            assertEquals("real", reload(period)?.transactionId)
            assertEquals(2, rows().size)
        }

    @Test
    fun `the sync runs after the commit`() =
        runTest {
            insert(testPlan(start = today))
            ledger.add(testRow(dec(9), id = "wrong"))
            ledger.add(testRow(dec(8), id = "right"))
            val period = testPeriod(today, status = PAID, transactionId = "wrong")
            insert(period)

            useCase().invoke(period.id)

            assertEquals("right", reload(period)?.transactionId)
        }

    @Test
    fun `a RECURRING row is refused`() =
        runTest {
            repository.insertPlan(testPlan(start = today, shouldAutoCreate = true))
            sync().invoke()
            val paid = repository.getPeriods("plan").single()
            assertEquals(PAID, paid.status)

            assertEquals(err(RecurringError.PeriodChanged), useCase().invoke(paid.id))
            assertEquals(paid, reload(paid))
        }

    @Test
    fun `a skipped period opens and is not written`() =
        runTest {
            insert(testPlan(start = today, shouldAutoCreate = true))
            val period = testPeriod(today, status = SKIPPED)
            insert(period)

            assertEquals(ok(), useCase().invoke(period.id))

            assertEquals(OPEN, reload(period)?.status)
            assertEquals(true, reload(period)?.isWriteBlocked)
            assertEquals(emptySet<String>(), reload(period)?.rejectedTransactionIds)
            assertTrue(rows().isEmpty())
        }

    @Test
    fun `an open period is PeriodChanged`() =
        runTest {
            insert(testPlan(start = today))
            val period = testPeriod(today)
            insert(period)

            assertEquals(err(RecurringError.PeriodChanged), useCase().invoke(period.id))
            assertEquals(period, reload(period))
            assertEquals(err(RecurringError.NotFound), useCase().invoke("missing"))
        }
}
