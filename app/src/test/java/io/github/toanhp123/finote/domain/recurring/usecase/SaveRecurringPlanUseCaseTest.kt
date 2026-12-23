package io.github.toanhp123.finote.domain.recurring.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.category.repository.CategoryRepositoryImpl
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.category
import io.github.toanhp123.finote.domain.budget.FakeNotificationPromptRepository
import io.github.toanhp123.finote.domain.budget.model.PromptTopic
import io.github.toanhp123.finote.domain.budget.service.BudgetRules
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.OPEN
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.PAID
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency.MONTHLY
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency.WEEKLY
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlanDraft
import io.github.toanhp123.finote.domain.recurring.model.SaveRecurringResult
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class SaveRecurringPlanUseCaseTest : RecurringAnswerTest() {
    private val prompt = FakeNotificationPromptRepository()
    private val categories by lazy { CategoryRepositoryImpl(dbRule.db) }

    private suspend fun save(
        draft: RecurringPlanDraft,
        runner: TransactionRunner = tx,
    ) = SaveRecurringPlanUseCase(repository, accounts, categories, prompt, notifier, runner, clock, sync())
        .invoke(draft)

    private fun draft(
        plan: RecurringPlan = testPlan(start = today),
        id: String? = null,
    ) = RecurringPlanDraft(
        id = id,
        name = plan.name,
        amount = plan.amount,
        type = plan.type,
        accountId = plan.accountId,
        toAccountId = plan.toAccountId,
        categoryId = plan.categoryId,
        merchantName = plan.merchantName,
        frequency = plan.frequency,
        intervalCount = plan.intervalCount,
        startDate = plan.startDate,
        remindDaysBefore = plan.remindDaysBefore,
        shouldAutoCreate = plan.shouldAutoCreate,
    )

    private fun edit(plan: RecurringPlan) = draft(plan, id = plan.id)

    private fun refused(error: RecurringError): Outcome<SaveRecurringResult, RecurringError> = Outcome.Err(error)

    private fun Outcome<SaveRecurringResult, RecurringError>.due(): LocalDate = (this as Outcome.Ok).value.nextDueDate

    private suspend fun stored() = repository.getPlans().single()

    private suspend fun dueDates(planId: String = "plan") = repository.getPeriods(planId).map { it.dueDate }

    private suspend fun insertCategories() {
        val dao = dbRule.db.categoryDao()
        dao.insert(category(id = "food"))
        dao.insert(category(id = "pay").copy(type = CategoryType.INCOME))
        dao.insert(category(id = "gone", deletedAt = 1L))
    }

    @Test
    fun `a new plan is stored as given`() =
        runTest {
            insertCategories()
            val plan =
                testPlan(start = dec(20), categoryId = "food", merchantName = " Fake shop ", name = " Rent ")

            assertEquals(dec(20), save(draft(plan)).due())

            val saved = stored()
            assertEquals("Rent", saved.name)
            assertEquals("Fake shop", saved.merchantName)
            assertEquals("food", saved.categoryId)
            assertEquals(dec(20), saved.startDate)
            assertEquals(dec(20), saved.nextDueDate)
            assertEquals(today, saved.autoWriteFrom)
            assertTrue(saved.isActive)
            assertEquals(clock.millis(), saved.createdAt)
            assertEquals(true, scheduler.isEnabled)
        }

    @Test
    fun `a sync that breaks after the commit still returns Ok`() =
        runTest {
            notifier.failure = IllegalStateException()

            val result = save(draft())

            assertTrue(result is Outcome.Ok)
            assertEquals(1, repository.getPlans().size)
        }

    @Test
    fun `a plan due today is written on save`() =
        runTest {
            val draft = draft(testPlan(start = today, shouldAutoCreate = true))

            save(draft)
            assertEquals(1, rows().size)

            assertTrue(save(draft.copy(id = stored().id)) is Outcome.Ok)
            assertEquals(1, rows().size)
            assertEquals(1, repository.getPlans().size)
        }

    @Test
    fun `a plan due today returns today`() =
        runTest {
            assertEquals(today, save(draft()).due())

            assertEquals(LocalDate.of(2027, 1, 10), stored().nextDueDate)
        }

    @Test
    fun `a past first date is InvalidSchedule, on create and on a schedule edit`() =
        runTest {
            assertEquals(refused(RecurringError.InvalidSchedule), save(draft(testPlan(start = dec(9)))))
            assertTrue(repository.getPlans().isEmpty())

            val plan = testPlan(start = dec(1))
            insert(plan)

            listOf(
                edit(plan).copy(startDate = dec(9)),
                edit(plan).copy(frequency = WEEKLY),
                edit(plan).copy(intervalCount = 2),
            ).forEach { assertEquals(refused(RecurringError.InvalidSchedule), save(it)) }
            assertEquals(dec(1), stored().startDate)
            assertEquals(MONTHLY, stored().frequency)
            assertEquals(1, stored().intervalCount)

            assertTrue(save(edit(plan).copy(name = "Flat")) is Outcome.Ok)
            assertEquals("Flat", stored().name)
        }

    @Test
    fun `each value error stores nothing`() =
        runTest {
            insertCategories()
            val base = draft()
            val transfer = base.copy(type = TransactionType.TRANSFER, toAccountId = "bank")
            val unsupported = RecurringError.Ledger(TransactionError.UnsupportedType)
            val cases =
                listOf(
                    base.copy(name = "  ") to RecurringError.InvalidName,
                    base.copy(amount = 0) to RecurringError.InvalidAmount,
                    base.copy(amount = BudgetRules.MAX_LIMIT + 1) to RecurringError.InvalidAmount,
                    base.copy(intervalCount = 0) to RecurringError.InvalidSchedule,
                    base.copy(intervalCount = 100) to RecurringError.InvalidSchedule,
                    base.copy(remindDaysBefore = 2) to RecurringError.InvalidSchedule,
                    base.copy(type = TransactionType.ADJUSTMENT) to unsupported,
                    base.copy(type = TransactionType.REFUND) to unsupported,
                    base.copy(toAccountId = "bank") to RecurringError.InvalidTransfer,
                    transfer.copy(toAccountId = null) to RecurringError.InvalidTransfer,
                    transfer.copy(toAccountId = "cash") to RecurringError.InvalidTransfer,
                    transfer.copy(categoryId = "food") to RecurringError.InvalidTransfer,
                    transfer.copy(toAccountId = "old") to RecurringError.AccountUnusable,
                    base.copy(accountId = "old") to RecurringError.AccountUnusable,
                    base.copy(accountId = "missing") to RecurringError.AccountUnusable,
                    base.copy(categoryId = "missing") to RecurringError.InvalidCategory,
                    base.copy(categoryId = "gone") to RecurringError.InvalidCategory,
                    base.copy(categoryId = "pay") to RecurringError.InvalidCategory,
                    base.copy(type = TransactionType.INCOME, categoryId = "food") to RecurringError.InvalidCategory,
                    base.copy(id = "missing") to RecurringError.NotFound,
                )

            cases.forEach { (draft, error) -> assertEquals("$draft $error", refused(error), save(draft)) }

            assertTrue(repository.getPlans().isEmpty())
            assertFalse(PromptTopic.RECURRING in prompt.asked)
        }

    @Test
    fun `the limits themselves are saved`() =
        runTest {
            insertCategories()
            val drafts =
                listOf(
                    draft().copy(amount = BudgetRules.MAX_LIMIT, intervalCount = 99, remindDaysBefore = 7),
                    draft().copy(amount = 1, remindDaysBefore = 3),
                    draft().copy(type = TransactionType.INCOME, categoryId = "pay"),
                    draft().copy(type = TransactionType.TRANSFER, toAccountId = "bank"),
                )

            drafts.forEach { assertTrue(save(it) is Outcome.Ok) }
        }

    @Test
    fun `an automatic plan with 0 days is InvalidSchedule`() =
        runTest {
            val automatic = draft().copy(shouldAutoCreate = true, remindDaysBefore = 0)

            assertEquals(refused(RecurringError.InvalidSchedule), save(automatic))
            // The app never writes on a tracked account, and an ask-first plan writes nothing either.
            assertTrue(save(automatic.copy(accountId = "bank")) is Outcome.Ok)
            assertTrue(save(automatic.copy(shouldAutoCreate = false)) is Outcome.Ok)
        }

    @Test
    fun `an account deleted while the form was open is AccountUnusable`() =
        runTest {
            val delete = after { dbRule.db.accountDao().update(account(id = "cash", deletedAt = 1L)) }

            assertEquals(refused(RecurringError.AccountUnusable), save(draft(), delete))

            assertTrue(repository.getPlans().isEmpty())
        }

    @Test
    fun `a category deleted or a plan deleted while the form was open is refused`() =
        runTest {
            insertCategories()
            val delete = after { dbRule.db.categoryDao().softDeleteAll(listOf("food"), 1L) }
            assertEquals(refused(RecurringError.InvalidCategory), save(draft().copy(categoryId = "food"), delete))

            val plan = testPlan(start = today)
            insert(plan)

            val result = save(edit(plan), after { repository.deletePlan(plan.id) })

            assertEquals(refused(RecurringError.NotFound), result)
            assertTrue(repository.getPlans().isEmpty())
            assertTrue(notifier.cancelled.isEmpty())
        }

    @Test
    fun `turning automatic on writes no late period`() =
        runTest {
            val plan = testPlan(start = dec(1))
            insert(plan)
            insert(testPeriod(dec(1)))

            save(edit(plan).copy(shouldAutoCreate = true))

            assertTrue(rows().isEmpty())
            assertEquals(OPEN, repository.getPeriods("plan").single().status)
            assertEquals(today, stored().autoWriteFrom)
        }

    @Test
    fun `changing the account writes no late period`() =
        runTest {
            val plan = testPlan(accountId = "bank", start = dec(1), shouldAutoCreate = true)
            insert(plan)
            insert(testPeriod(dec(1)))

            save(edit(plan).copy(accountId = "cash"))

            assertTrue(rows().isEmpty())
            assertEquals(today, stored().autoWriteFrom)
        }

    @Test
    fun `changing the destination writes no late period`() =
        runTest {
            dbRule.db.accountDao().insert(account(id = "wallet"))
            val plan =
                testPlan(
                    type = TransactionType.TRANSFER,
                    toAccountId = "bank",
                    start = dec(1),
                    shouldAutoCreate = true,
                )
            insert(plan)
            insert(testPeriod(dec(1)))

            save(edit(plan).copy(toAccountId = "wallet"))

            assertTrue(rows().isEmpty())
            assertEquals(today, stored().autoWriteFrom)
        }

    @Test
    fun `an edit keeps the automatic start, the creation time and a pause`() =
        runTest {
            val plan = testPlan(start = dec(1), shouldAutoCreate = true, isActive = false, createdAt = 7)
            insert(plan)

            save(edit(plan).copy(amount = 5, name = "Flat", merchantName = "  "))

            val saved = stored()
            assertNull(saved.merchantName)
            assertEquals(dec(1), saved.autoWriteFrom)
            assertEquals(7L, saved.createdAt)
            assertEquals(clock.millis(), saved.updatedAt)
            assertEquals(LocalDate.of(2027, 6, 1), saved.nextDueDate)
            assertFalse(saved.isActive)
        }

    @Test
    fun `moving the date by a day after an early payment writes nothing`() =
        runTest {
            clock.now = afternoon(dec(6))
            val plan = testPlan(start = dec(5), shouldAutoCreate = true)
            insert(plan)
            ledger.add(testRow(dec(4)))
            insert(testPeriod(dec(5), status = PAID, transactionId = "row"))

            val result = save(edit(plan).copy(startDate = dec(6)))

            assertEquals(LocalDate.of(2027, 1, 6), result.due())
            assertEquals(1, rows().size)
            assertEquals(listOf(dec(5)), dueDates())
        }

    @Test
    fun `a schedule edit removes open periods from today on and keeps late and blocked ones`() =
        runTest {
            val plan = testPlan(frequency = WEEKLY, start = dec(3))
            insert(plan)
            insert(
                testPeriod(dec(3)),
                testPeriod(today),
                testPeriod(dec(17)),
                testPeriod(dec(24), isWriteBlocked = true),
            )

            val result = save(edit(plan).copy(startDate = dec(12)))

            assertEquals(listOf(dec(3), dec(24)), dueDates())
            // Clear of the window of the blocked period.
            assertEquals(LocalDate.of(2027, 1, 2), result.due())
        }

    @Test
    fun `a schedule edit cancels the notification before the sync sends the new one`() =
        runTest {
            val plan = testPlan(start = dec(11))
            insert(plan)

            save(edit(plan).copy(startDate = today))

            assertEquals(listOf("cancel plan", "notify plan"), notifier.events)
        }

    @Test
    fun `an amount edit changes later rows only`() =
        runTest {
            save(draft(testPlan(start = today, shouldAutoCreate = true)))
            val plan = stored()

            save(edit(plan).copy(amount = 2_000_000))
            clock.now = afternoon(LocalDate.of(2027, 1, 10))
            sync().invoke()

            assertEquals(listOf(1_000_000L, 2_000_000L), rows().map { it.amount })
            assertTrue(notifier.cancelled.isEmpty())
        }

    @Test
    fun `the permission is asked once, apart from budgets`() =
        runTest {
            prompt.markAsked(PromptTopic.BUDGET)

            val first = save(draft()) as Outcome.Ok
            val second = save(draft()) as Outcome.Ok

            assertTrue(first.value.shouldAskNotificationPermission)
            assertFalse(second.value.shouldAskNotificationPermission)
            assertTrue(PromptTopic.RECURRING in prompt.asked)
        }

    @Test
    fun `a draft prints no name, amount or merchant`() {
        val text = draft(testPlan(name = "Secret name", amount = 7_654_321, merchantName = "Secret shop")).toString()

        assertFalse("Secret" in text)
        assertFalse("7654321" in text)
    }
}
