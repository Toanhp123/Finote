package io.github.toanhp123.finote.ui.settings.recurringedit

import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.budget.FakeNotificationPromptRepository
import io.github.toanhp123.finote.domain.budget.model.PromptTopic
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.FakeRecurringNotifier
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.recurring.usecase.DeleteRecurringPlanUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.ObserveRecurringPlanUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.SaveRecurringPlanUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.SetRecurringPlanActiveUseCase
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import io.github.toanhp123.finote.ui.settings.recurring.RecurringFixture
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerIntent
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditDraft
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditError
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditMessage
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.toEditDraft
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RecurringEditViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val fixture = RecurringFixture()
    private val categories = FakeCategoryRepository()
    private val prompt = FakeNotificationPromptRepository()
    private val notifier = FakeRecurringNotifier()
    private var writeFailure: StorageException? = null

    private val tx =
        object : TransactionRunner {
            override suspend fun <T, E> write(block: suspend () -> Outcome<T, E>): Outcome<T, E> =
                writeFailure?.let { throw it } ?: fixture.tx.write(block)
        }

    private fun TestScope.viewModel(id: String? = null): RecurringEditViewModel {
        val viewModel =
            RecurringEditViewModel(
                id,
                ObserveRecurringPlanUseCase(fixture.repository, fixture.ledger),
                ObserveAccountsUseCase(fixture.accounts),
                ObserveCategoriesUseCase(categories),
                SaveRecurringPlanUseCase(
                    fixture.repository,
                    fixture.accounts,
                    categories,
                    prompt,
                    notifier,
                    tx,
                    fixture.clock,
                    fixture.sync,
                ),
                SetRecurringPlanActiveUseCase(fixture.repository, notifier, tx, fixture.clock, fixture.sync),
                DeleteRecurringPlanUseCase(fixture.repository, notifier, tx, fixture.sync),
                fixture.actions,
                fixture.currentDay,
                isDebuggable = true,
            )
        runCurrent()
        return viewModel
    }

    private val RecurringEditViewModel.draft: RecurringEditDraft get() = checkNotNull(state.value.draft)

    private fun TestScope.change(
        viewModel: RecurringEditViewModel,
        change: RecurringEditDraft.() -> RecurringEditDraft,
    ) {
        viewModel.onIntent(RecurringEditIntent.DraftChanged(viewModel.draft.change()))
        runCurrent()
    }

    private fun TestScope.fill(viewModel: RecurringEditViewModel) =
        change(viewModel) { copy(name = "Rent", amountText = "1000000", accountId = "cash") }

    private fun TestScope.send(
        viewModel: RecurringEditViewModel,
        intent: RecurringEditIntent,
    ) {
        viewModel.onIntent(intent)
        runCurrent()
    }

    private suspend fun plans() = fixture.repository.getPlans()

    @Test
    fun `a new plan starts today with an empty form`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()

            assertEquals(RecurringEditDraft(startDate = fixture.day(1, 10)), viewModel.draft)
            assertEquals(fixture.day(1, 10), viewModel.state.value.today)
            assertNull(viewModel.state.value.detail)
            assertEquals(
                listOf("bank", "cash"),
                viewModel.state.value.accounts
                    .map { it.id },
            )
        }

    @Test
    fun `the first save asks for the permission, and the answer closes with the next due date`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            fill(viewModel)

            viewModel.effects.test {
                send(viewModel, RecurringEditIntent.SaveClicked)
                assertEquals(RecurringEditEffect.AskNotificationPermission, awaitItem())
                expectNoEvents()

                send(viewModel, RecurringEditIntent.PermissionAnswered)
                assertEquals(
                    RecurringEditEffect.Close(RecurringEditMessage.Saved(fixture.day(1, 10))),
                    awaitItem(),
                )
            }
            assertEquals("Rent", plans().single().name)
        }

    @Test
    fun `a later create closes without asking`() =
        runTest(mainRule.dispatcher) {
            prompt.asked += PromptTopic.RECURRING
            val viewModel = viewModel()
            fill(viewModel)

            viewModel.effects.test {
                send(viewModel, RecurringEditIntent.SaveClicked)
                assertEquals(
                    RecurringEditEffect.Close(RecurringEditMessage.Saved(fixture.day(1, 10))),
                    awaitItem(),
                )
            }
        }

    @Test
    fun `the next due date is shown after a create or a schedule edit, not after another edit`() =
        runTest(mainRule.dispatcher) {
            prompt.asked += PromptTopic.RECURRING
            fixture.store(testPlan())

            val renamed = viewModel("plan")
            change(renamed) { copy(name = "Flat") }
            renamed.effects.test {
                send(renamed, RecurringEditIntent.SaveClicked)
                assertEquals(RecurringEditEffect.Close(null), awaitItem())
            }

            val moved = viewModel("plan")
            change(moved) { copy(startDate = fixture.day(1, 20)) }
            moved.effects.test {
                send(moved, RecurringEditIntent.SaveClicked)
                assertEquals(
                    RecurringEditEffect.Close(RecurringEditMessage.Saved(fixture.day(1, 20))),
                    awaitItem(),
                )
            }
        }

    @Test
    fun `a schedule edit needs a first date from today, another edit keeps an old one`() =
        runTest(mainRule.dispatcher) {
            prompt.asked += PromptTopic.RECURRING
            fixture.store(testPlan())
            val viewModel = viewModel("plan")

            change(viewModel) { copy(intervalText = "2") }
            send(viewModel, RecurringEditIntent.SaveClicked)

            assertEquals(RecurringEditError.START_DATE, viewModel.state.value.error)
            assertFalse(viewModel.state.value.isBusy)
            assertEquals(1, plans().single().intervalCount)

            change(viewModel) { copy(intervalText = "1", name = "Flat") }
            assertNull(viewModel.state.value.error)
            send(viewModel, RecurringEditIntent.SaveClicked)
            assertEquals("Flat", plans().single().name)
        }

    @Test
    fun `refusals of the save show on their field or the form`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            fill(viewModel)

            change(viewModel) { copy(intervalText = "0") }
            send(viewModel, RecurringEditIntent.SaveClicked)
            assertEquals(RecurringEditError.INTERVAL, viewModel.state.value.error)

            change(viewModel) { copy(intervalText = "1", categoryId = "gone") }
            send(viewModel, RecurringEditIntent.SaveClicked)
            assertEquals(RecurringEditError.CATEGORY, viewModel.state.value.error)

            change(viewModel) { copy(categoryId = null) }
            fixture.accounts.stored["cash"] = testAccount(id = "cash").copy(isArchived = true)
            send(viewModel, RecurringEditIntent.SaveClicked)
            assertEquals(RecurringEditError.ACCOUNT, viewModel.state.value.error)
            assertTrue(plans().isEmpty())
        }

    @Test
    fun `an unfilled form does not save`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()

            send(viewModel, RecurringEditIntent.SaveClicked)

            assertFalse(viewModel.state.value.isBusy)
            assertNull(viewModel.state.value.error)
        }

    @Test
    fun `turning automatic writing on moves a reminder of 0 days to 1`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            change(viewModel) { copy(accountId = "cash", remindDaysBefore = 0) }

            change(viewModel) { copy(shouldAutoCreate = true) }

            assertEquals(1, viewModel.draft.remindDaysBefore)
        }

    @Test
    fun `leaving a tracked account with automatic writing moves a reminder of 0 days to 1`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            change(viewModel) { copy(accountId = "bank", shouldAutoCreate = true, remindDaysBefore = 0) }
            assertEquals(0, viewModel.draft.remindDaysBefore)

            change(viewModel) { copy(accountId = "cash") }

            assertEquals(1, viewModel.draft.remindDaysBefore)
        }

    @Test
    fun `save, pause and delete are blocked while one of them runs`() =
        runTest(mainRule.dispatcher) {
            fixture.store(testPlan())
            val viewModel = viewModel("plan")
            change(viewModel) { copy(name = "Flat") }

            viewModel.onIntent(RecurringEditIntent.SaveClicked)
            assertTrue(viewModel.state.value.isBusy)
            viewModel.onIntent(RecurringEditIntent.ActiveToggled)
            viewModel.onIntent(RecurringEditIntent.DeleteClicked)
            viewModel.onIntent(RecurringEditIntent.DeleteConfirmed)
            viewModel.onIntent(RecurringEditIntent.SaveClicked)

            assertFalse(viewModel.state.value.isDeleteAsked)
            runCurrent()
            assertTrue(plans().single().isActive)
            assertEquals("Flat", plans().single().name)
        }

    @Test
    fun `a second save of a new plan adds nothing`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            fill(viewModel)

            viewModel.onIntent(RecurringEditIntent.SaveClicked)
            viewModel.onIntent(RecurringEditIntent.SaveClicked)
            runCurrent()

            assertEquals(1, plans().size)
        }

    @Test
    fun `pause and resume`() =
        runTest(mainRule.dispatcher) {
            fixture.store(testPlan())
            val viewModel = viewModel("plan")

            send(viewModel, RecurringEditIntent.ActiveToggled)
            assertFalse(plans().single().isActive)
            assertFalse(checkNotNull(viewModel.state.value.detail).plan.isActive)
            assertFalse(viewModel.state.value.isBusy)

            send(viewModel, RecurringEditIntent.ActiveToggled)
            assertTrue(plans().single().isActive)
        }

    @Test
    fun `delete asks first, then closes without a message`() =
        runTest(mainRule.dispatcher) {
            fixture.store(testPlan())
            val viewModel = viewModel("plan")

            viewModel.effects.test {
                send(viewModel, RecurringEditIntent.DeleteConfirmed)
                assertEquals(1, plans().size)

                send(viewModel, RecurringEditIntent.DeleteClicked)
                assertTrue(viewModel.state.value.isDeleteAsked)
                send(viewModel, RecurringEditIntent.DeleteConfirmed)

                assertEquals(RecurringEditEffect.Close(null), awaitItem())
                expectNoEvents()
            }
            assertTrue(plans().isEmpty())
        }

    @Test
    fun `a plan deleted elsewhere closes the screen`() =
        runTest(mainRule.dispatcher) {
            fixture.store(testPlan())
            val viewModel = viewModel("plan")

            viewModel.effects.test {
                fixture.repository.deletePlan("plan")
                runCurrent()

                assertEquals(RecurringEditEffect.Close(RecurringEditMessage.Gone), awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `a failed save keeps the form and says so`() =
        runTest(mainRule.dispatcher) {
            val viewModel = viewModel()
            fill(viewModel)
            writeFailure = StorageException(SQLiteException("disk"))

            send(viewModel, RecurringEditIntent.SaveClicked)

            assertEquals(RecurringEditError.FAILED, viewModel.state.value.error)
            assertFalse(viewModel.state.value.isBusy)
            assertEquals("Rent", viewModel.draft.name)
        }

    @Test
    fun `a failed load offers a retry`() =
        runTest(mainRule.dispatcher) {
            fixture.accounts.observeFailure = StorageException(SQLiteException("disk"))
            val viewModel = viewModel()
            assertTrue(viewModel.state.value.hasError)
            assertNull(viewModel.state.value.draft)

            fixture.accounts.observeFailure = null
            send(viewModel, RecurringEditIntent.RetryClicked)

            assertFalse(viewModel.state.value.hasError)
            assertNotNull(viewModel.state.value.draft)
        }

    @Test
    fun `an open plan shows its last 12 periods, newest first`() =
        runTest(mainRule.dispatcher) {
            val periods = (1..14).map { testPeriod(fixture.day(1, it), status = PeriodStatus.SKIPPED) }
            fixture.store(testPlan(), *periods.toTypedArray())

            val detail = checkNotNull(viewModel("plan").state.value.detail)

            assertEquals((14 downTo 3).map { fixture.day(1, it) }, detail.periods.map { it.dueDate })
        }

    @Test
    fun `not this one is offered on a paid period, not on a row the app wrote`() =
        runTest(mainRule.dispatcher) {
            fixture.addRow(testRow(fixture.day(1, 1), id = "mine"))
            fixture.addRow(testRow(fixture.day(1, 2), id = "app", source = TransactionSource.RECURRING))
            fixture.store(
                testPlan(),
                testPeriod(fixture.day(1, 1), PeriodStatus.PAID, transactionId = "mine"),
                testPeriod(fixture.day(1, 2), PeriodStatus.PAID, transactionId = "app"),
                testPeriod(fixture.day(1, 3), PeriodStatus.SKIPPED),
            )

            val detail = checkNotNull(viewModel("plan").state.value.detail)

            assertEquals(setOf("plan-${fixture.day(1, 1)}"), detail.unlinkable)
        }

    @Test
    fun `reopen opens a skipped period again`() =
        runTest(mainRule.dispatcher) {
            val period = testPeriod(fixture.day(1, 3), PeriodStatus.SKIPPED)
            fixture.store(testPlan(), period)
            val viewModel = viewModel("plan")

            send(viewModel, RecurringEditIntent.ReopenClicked(period.id))

            assertEquals(PeriodStatus.OPEN, fixture.repository.getPeriod(period.id)?.status)
            assertFalse(viewModel.state.value.isBusy)
        }

    @Test
    fun `an open period opens the answer sheet, and skip answers it`() =
        runTest(mainRule.dispatcher) {
            val period = testPeriod(fixture.day(1, 10))
            fixture.store(testPlan(), period)
            val viewModel = viewModel("plan")

            send(viewModel, RecurringEditIntent.PeriodClicked(period.id))
            assertEquals(
                period.id,
                viewModel.state.value.sheet
                    ?.period
                    ?.id,
            )
            assertTrue(checkNotNull(viewModel.state.value.sheet).isRecordable)

            send(viewModel, RecurringEditIntent.Answer(AnswerIntent.SkipClicked))
            assertNull(viewModel.state.value.sheet)
            assertEquals(PeriodStatus.SKIPPED, fixture.repository.getPeriod(period.id)?.status)
        }

    @Test
    fun `record is hidden before the question is due on a tracked account`() =
        runTest(mainRule.dispatcher) {
            val period = testPeriod(fixture.day(1, 10))
            fixture.store(testPlan(accountId = "bank"), period)
            val viewModel = viewModel("plan")

            send(viewModel, RecurringEditIntent.PeriodClicked(period.id))

            val sheet = checkNotNull(viewModel.state.value.sheet)
            assertNotNull(sheet.candidates)
            assertFalse(sheet.isRecordable)
        }

    @Test
    fun `a period that is not open opens no sheet`() =
        runTest(mainRule.dispatcher) {
            val period = testPeriod(fixture.day(1, 3), PeriodStatus.SKIPPED)
            fixture.store(testPlan(), period)
            val viewModel = viewModel("plan")

            send(viewModel, RecurringEditIntent.PeriodClicked(period.id))

            assertNull(viewModel.state.value.sheet)
        }

    @Test
    fun `a transfer keeps its destination through an edit`() =
        runTest(mainRule.dispatcher) {
            fixture.accounts.stored["save"] = testAccount(id = "save")
            fixture.store(testPlan(type = TransactionType.TRANSFER, toAccountId = "save"))

            val viewModel = viewModel("plan")

            assertEquals(plans().single().toEditDraft(), viewModel.draft)
        }
}
