package io.github.toanhp123.finote.domain.recurring.usecase

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.recurring.FakeRecurringRepository
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.PlanItemState
import io.github.toanhp123.finote.domain.recurring.model.RecurringOverview
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ObserveRecurringUseCaseTest {
    private val repository = FakeRecurringRepository()
    private val accounts =
        FakeAccountRepository().apply {
            stored["cash"] = testAccount(id = "cash")
            stored["bank"] = testAccount(id = "bank").copy(bankPackageName = "fake.bank")
            stored["card"] = testAccount(id = "card").copy(bankPackageName = "fake.card")
            stored["old"] = testAccount(id = "old").copy(isArchived = true)
        }

    private fun day(
        month: Int,
        day: Int,
    ): LocalDate = LocalDate.of(2027, month, day)

    private suspend fun store(
        plan: RecurringPlan,
        vararg periods: RecurringPeriod,
    ) {
        repository.insertPlan(plan)
        repository.insertPeriods(periods.toList())
    }

    private suspend fun overview(today: LocalDate): RecurringOverview {
        var latest: RecurringOverview? = null
        ObserveRecurringUseCase(repository, accounts)(today).test {
            latest = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        return checkNotNull(latest)
    }

    private fun RecurringOverview.asked() = questions.map { it.plan.id to it.daysLate }

    @Test
    fun `an untracked question is listed from its due date`() =
        runTest {
            store(testPlan(start = day(1, 10), nextDue = day(2, 10)), testPeriod(day(1, 10)))

            assertEquals(emptyList<Any>(), overview(day(1, 9)).questions)
            assertEquals(listOf("plan" to 0), overview(day(1, 10)).asked())
            assertEquals(listOf("plan" to 2), overview(day(1, 12)).asked())
        }

    @Test
    fun `a tracked question starts after the window and waits before`() =
        runTest {
            val plan = testPlan(accountId = "bank", start = day(1, 6), nextDue = day(2, 6))
            store(plan, testPeriod(day(1, 6)))

            val waiting = overview(day(1, 9))
            assertEquals(emptyList<Any>(), waiting.questions)
            assertEquals(day(1, 6), waiting.upcoming.single().dueDate)
            assertEquals(PlanItemState.WAITING_FOR_BANK, waiting.upcoming.single().state)

            val asking = overview(day(1, 10))
            assertEquals(listOf("plan" to 4), asking.asked())
            // The asked period is in the first group, so the plan's line moves on to the next date.
            assertEquals(day(2, 6), asking.upcoming.single().dueDate)
        }

    @Test
    fun `a late period of a paused plan is still asked, and the plan is listed as paused`() =
        runTest {
            val plan = testPlan(start = day(1, 1), nextDue = day(2, 1), isActive = false)
            store(plan, testPeriod(day(1, 1)))

            val overview = overview(day(1, 5))

            assertEquals(listOf("plan" to 4), overview.asked())
            assertEquals(emptyList<Any>(), overview.upcoming)
            assertEquals(PlanItemState.PAUSED, overview.paused.single().state)
            assertNull(overview.paused.single().dueDate)
        }

    @Test
    fun `a plan with an unusable account says so`() =
        runTest {
            val plan = testPlan(accountId = "old", start = day(1, 1), nextDue = day(2, 1), shouldAutoCreate = true)
            store(plan, testPeriod(day(1, 1)))

            val overview = overview(day(1, 2))

            assertEquals(PlanItemState.ACCOUNT_UNUSABLE, overview.upcoming.single().state)
            // Record is refused there, so nothing is asked.
            assertEquals(emptyList<Any>(), overview.questions)
        }

    @Test
    fun `reopened periods of an ignored account are no questions until it is usable`() =
        runTest {
            accounts.stored["cash"] = testAccount(id = "cash").copy(isIgnored = true)
            val periods = (0L until 24).map { testPeriod(day(1, 1).plusMonths(it), isWriteBlocked = true) }
            val after = LocalDate.of(2029, 1, 1)
            store(testPlan(start = day(1, 1), nextDue = after), *periods.toTypedArray())

            val ignored = overview(after)

            assertEquals(emptyList<Any>(), ignored.questions)
            assertEquals(
                listOf(Triple("plan", PlanItemState.ACCOUNT_UNUSABLE, after)),
                ignored.upcoming.map { Triple(it.plan.id, it.state, it.dueDate) },
            )
            assertEquals(emptyList<Any>(), ignored.paused)

            accounts.stored["cash"] = testAccount(id = "cash")

            assertEquals(periods.map { it.id }, overview(after).questions.map { it.period.id })
        }

    @Test
    fun `an automatic plan says it writes, and its due period is not a question`() =
        runTest {
            val auto = testPlan(id = "auto", start = day(1, 1), nextDue = day(2, 1), shouldAutoCreate = true)
            val later = testPlan(id = "later", name = "Gym", start = day(3, 1), shouldAutoCreate = true)
            val asks = testPlan(id = "asks", name = "Net", start = day(3, 2))
            store(auto, testPeriod(day(1, 1), planId = "auto"))
            store(later)
            store(asks)

            val overview = overview(day(1, 1))

            assertEquals(emptyList<Any>(), overview.questions)
            assertEquals(
                listOf(
                    "auto" to PlanItemState.WILL_WRITE,
                    "later" to PlanItemState.WILL_WRITE,
                    "asks" to PlanItemState.WILL_ASK,
                ),
                overview.upcoming.map { it.plan.id to it.state },
            )
        }

    @Test
    fun `a write-blocked period of an automatic plan is asked`() =
        runTest {
            val plan = testPlan(start = day(1, 1), nextDue = day(2, 1), shouldAutoCreate = true)
            store(plan, testPeriod(day(1, 1), isWriteBlocked = true))

            assertEquals(listOf("plan" to 0), overview(day(1, 1)).asked())
        }

    @Test
    fun `a closed period is not listed`() =
        runTest {
            store(
                testPlan(start = day(1, 1), nextDue = day(3, 1)),
                testPeriod(day(1, 1), status = PeriodStatus.SKIPPED),
                testPeriod(day(2, 1), status = PeriodStatus.PAID, transactionId = "row"),
            )

            val overview = overview(day(2, 5))

            assertEquals(emptyList<Any>(), overview.questions)
            assertEquals(day(3, 1), overview.upcoming.single().dueDate)
        }

    @Test
    fun `a waiting line carries the tracked account, the source when both are`() =
        runTest {
            fun transfer(
                id: String,
                from: String,
                to: String,
            ) = testPlan(id = id, name = id, type = TransactionType.TRANSFER, accountId = from, toAccountId = to)
            store(transfer("a", from = "bank", to = "cash"))
            store(transfer("b", from = "cash", to = "card"))
            store(transfer("c", from = "card", to = "bank"))
            store(transfer("d", from = "bank", to = "card"))

            val named = overview(day(1, 1)).upcoming.associate { it.plan.id to it.bankAccount?.id }

            assertEquals(mapOf("a" to "bank", "b" to "card", "c" to "card", "d" to "bank"), named)
        }

    @Test
    fun `a line does not print names or amounts`() =
        runTest {
            store(testPlan(accountId = "bank"))

            val text = overview(day(1, 1)).upcoming.single().toString()

            assertFalse(text, text.contains("Rent") || text.contains("Test account") || text.contains("1000000"))
        }

    @Test
    fun `lines are ordered by due date then name`() =
        runTest {
            fun plan(
                id: String,
                start: LocalDate,
            ) = testPlan(id = id, name = id, start = start, nextDue = start.plusMonths(1))
            listOf("c" to day(1, 1), "b" to day(1, 3), "a" to day(1, 3)).forEach { (id, start) ->
                store(plan(id, start), testPeriod(start, planId = id))
            }

            val overview = overview(day(1, 5))

            assertEquals(listOf("c", "a", "b"), overview.questions.map { it.plan.id })
            assertEquals(listOf("c", "a", "b"), overview.upcoming.map { it.plan.id })
        }
}
