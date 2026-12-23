package io.github.toanhp123.finote.domain.recurring.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.OPEN
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency.DAILY
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency.WEEKLY
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class SetRecurringPlanActiveUseCaseTest : RecurringAnswerTest() {
    private fun useCase(
        runner: TransactionRunner = tx,
        pass: SyncRecurringUseCase = sync(),
    ) = SetRecurringPlanActiveUseCase(repository, notifier, runner, clock, pass)

    private suspend fun pause() = assertEquals(ok(), useCase().invoke("plan", false))

    private suspend fun resume() = assertEquals(ok(), useCase().invoke("plan", true))

    private suspend fun dueDates() = repository.getPeriods("plan").map { it.dueDate }

    private suspend fun plan() = checkNotNull(repository.getPlan("plan"))

    @Test
    fun `pausing removes the periods after today, keeps the others and cancels the notification`() =
        runTest {
            insert(testPlan(frequency = WEEKLY, start = dec(3)))
            insert(
                testPeriod(dec(3)),
                testPeriod(today),
                testPeriod(dec(17)),
                testPeriod(dec(24), isWriteBlocked = true),
            )

            pause()

            assertFalse(plan().isActive)
            assertEquals(listOf(dec(3), today, dec(24)), dueDates())
            assertEquals(listOf("plan"), notifier.cancelled)
            assertEquals(false, scheduler.isEnabled)
        }

    @Test
    fun `a pause cancels after the sync, so a reminder it posted is gone too`() =
        runTest {
            insert(testPlan(start = dec(15)))
            repository.insertPlan(testPlan(id = "other", start = today))

            pause()

            assertEquals(listOf("notify other", "cancel plan"), notifier.events)
        }

    @Test
    fun `a pause keeps an edit made just before it`() =
        runTest {
            insert(testPlan(start = dec(15)))
            val edited = after { repository.updatePlan(plan().copy(amount = 2_000_000)) }

            assertEquals(ok(), useCase(edited).invoke("plan", false))

            assertEquals(2_000_000L, plan().amount)
            assertFalse(plan().isActive)
        }

    @Test
    fun `a resume with the clock set back opens the free date and keeps the open period once`() =
        runTest {
            repository.insertPlan(testPlan(frequency = DAILY, start = dec(1), nextDue = dec(9), isActive = false))
            resume()
            pause()
            assertEquals(listOf(today), dueDates())
            repository.insertPlan(testPlan(id = "other", start = dec(9)))
            clock.now = afternoon(dec(9))

            resume()

            assertEquals(listOf(dec(9), today), dueDates())
            assertEquals(dec(11), plan().nextDueDate)
            assertEquals(listOf(dec(9)), repository.getPeriods("other").map { it.dueDate })
        }

    @Test
    fun `resume runs the sync`() =
        runTest {
            insert(testPlan(start = dec(15), isActive = false))

            resume()

            assertTrue(plan().isActive)
            assertEquals(true, scheduler.isEnabled)
            assertTrue(notifier.cancelled.isEmpty())
        }

    @Test
    fun `resume on the due day keeps the one period`() =
        runTest {
            repository.insertPlan(testPlan(start = today, shouldAutoCreate = false))
            sync().invoke()

            pause()
            resume()

            assertEquals(listOf(today), dueDates())
            assertEquals(1, notifier.sent.size)
            assertEquals(LocalDate.of(2027, 1, 10), plan().nextDueDate)
            assertEquals(true, scheduler.isEnabled)
        }

    @Test
    fun `dates inside the pause are not made up and late periods are not written`() =
        runTest {
            val start = nov(5)
            repository.insertPlan(
                testPlan(
                    frequency = WEEKLY,
                    start = start,
                    nextDue = nov(12),
                    shouldAutoCreate = true,
                    isActive = false,
                ),
            )
            insert(testPeriod(start))

            resume()

            assertEquals(listOf(start, dec(10)), dueDates())
            // A row of today carries the time of writing.
            assertEquals(listOf(clock.millis()), rows().map { it.timestamp })
            assertEquals(OPEN, repository.getPeriods("plan").first().status)
            assertEquals(today, plan().autoWriteFrom)
        }

    @Test
    fun `a blocked period survives a pause and is not written`() =
        runTest {
            insert(testPlan(frequency = WEEKLY, start = dec(17), shouldAutoCreate = true))
            insert(testPeriod(dec(17), isWriteBlocked = true))

            pause()
            resume()
            assertEquals(dec(24), plan().nextDueDate)
            clock.now = afternoon(dec(17))
            sync().invoke()

            assertEquals(listOf(dec(17)), dueDates())
            assertEquals(OPEN, repository.getPeriods("plan").single().status)
            assertTrue(rows().isEmpty())
        }

    @Test
    fun `resuming an active plan changes nothing`() =
        runTest {
            insert(testPlan(start = dec(1)))
            val before = plan()

            resume()

            assertEquals(before, plan())
        }

    @Test
    fun `a missing plan is NotFound`() =
        runTest {
            assertEquals(err(RecurringError.NotFound), useCase().invoke("plan", false))
            assertTrue(notifier.cancelled.isEmpty())
        }

    @Test
    fun `leaving the screen during a pause still cancels the notification`() =
        runTest {
            insert(testPlan(start = today))
            val useCase = useCase(pass = sync(failingWith(CancellationException())))

            val thrown = runCatching { useCase.invoke("plan", false) }.exceptionOrNull()

            assertTrue(thrown is CancellationException)
            assertEquals(listOf("plan"), notifier.cancelled)
        }
}
