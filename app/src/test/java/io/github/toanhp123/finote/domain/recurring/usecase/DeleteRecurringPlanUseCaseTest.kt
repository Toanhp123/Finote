package io.github.toanhp123.finote.domain.recurring.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.PAID
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeleteRecurringPlanUseCaseTest : RecurringAnswerTest() {
    private fun useCase(pass: SyncRecurringUseCase = sync()) =
        DeleteRecurringPlanUseCase(repository, notifier, tx, pass)

    @Test
    fun `rows stay, periods go, the notification is cancelled`() =
        runTest {
            insert(testPlan(start = today))
            ledger.add(testRow(today))
            insert(testPeriod(today, status = PAID, transactionId = "row"), testPeriod(dec(1)))
            val before = balance()

            assertEquals(ok(), useCase().invoke("plan"))

            assertNull(repository.getPlan("plan"))
            assertTrue(repository.getPeriods("plan").isEmpty())
            assertEquals(listOf("row"), rows().map { it.id })
            assertEquals(before, balance())
            assertEquals(listOf("plan"), notifier.cancelled)
            assertEquals(false, scheduler.isEnabled)
        }

    @Test
    fun `a delete cancels after the sync, so a reminder it posted is gone too`() =
        runTest {
            insert(testPlan(start = dec(15)))
            repository.insertPlan(testPlan(id = "other", start = today))

            assertEquals(ok(), useCase().invoke("plan"))

            assertEquals(listOf("notify other", "cancel plan"), notifier.events)
        }

    @Test
    fun `leaving the screen during the sync still cancels the notification`() =
        runTest {
            insert(testPlan(start = today))
            val useCase = useCase(sync(failingWith(CancellationException())))

            val thrown = runCatching { useCase.invoke("plan") }.exceptionOrNull()

            assertTrue(thrown is CancellationException)
            assertEquals(listOf("plan"), notifier.cancelled)
        }

    @Test
    fun `a missing plan is NotFound`() =
        runTest {
            assertEquals(err(RecurringError.NotFound), useCase().invoke("plan"))
            assertTrue(notifier.cancelled.isEmpty())
        }
}
