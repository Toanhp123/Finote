package io.github.toanhp123.finote.domain.recurring.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.PAID
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.SKIPPED
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SkipPeriodUseCaseTest : RecurringAnswerTest() {
    private fun useCase(runner: TransactionRunner = tx) = SkipPeriodUseCase(repository, runner, clock, sync())

    @Test
    fun `skips the period, writes nothing and lets the sync cancel`() =
        runTest {
            insert(testPlan(start = today, shouldAutoCreate = true))
            val period = testPeriod(today, remindedAt = 5)
            insert(period)

            assertEquals(ok(), useCase().invoke(period.id))

            assertEquals(SKIPPED, reload(period)?.status)
            assertTrue(rows().isEmpty())
            assertEquals(listOf("plan"), notifier.cancelled)
        }

    @Test
    fun `a period paid just before the write is PeriodChanged`() =
        runTest {
            insert(testPlan(start = today))
            val period = testPeriod(today)
            insert(period)
            ledger.add(testRow(today))
            val paid = period.copy(status = PAID, transactionId = "row")

            val result = useCase(after { repository.updatePeriod(paid) }).invoke(period.id)

            assertEquals(err(RecurringError.PeriodChanged), result)
            assertEquals(paid, reload(period))
            assertEquals(err(RecurringError.NotFound), useCase().invoke("missing"))
        }
}
