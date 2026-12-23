package io.github.toanhp123.finote.ui.settings.recurring

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.error.ConfirmReason
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerError
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerIntent
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerMessage
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerSheetState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecurringViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val fixture = RecurringFixture()
    private val failure = StorageException(SQLiteException("disk"))

    private fun day(
        month: Int,
        day: Int,
    ) = fixture.day(month, day)

    private fun TestScope.loaded(): RecurringViewModel = fixture.viewModel().also { runCurrent() }

    /** A plan on cash whose period of Jan 1 is a question today, Jan 10. */
    private suspend fun storeLate(accountId: String = "cash") =
        fixture.store(testPlan(accountId = accountId, start = day(1, 1)), testPeriod(day(1, 1)))

    private val periodId = "plan-2027-01-01"

    private fun TestScope.opened(): RecurringViewModel {
        val vm = loaded()
        vm.onIntent(RecurringIntent.QuestionClicked(periodId))
        runCurrent()
        return vm
    }

    private fun TestScope.answer(
        vm: RecurringViewModel,
        intent: AnswerIntent,
    ) {
        vm.onIntent(RecurringIntent.Answer(intent))
        runCurrent()
    }

    private val RecurringViewModel.sheet: AnswerSheetState get() = checkNotNull(state.value.sheet)

    private suspend fun status() = fixture.repository.getPeriod(periodId)?.status

    @Test
    fun `opening the screen runs the sync`() =
        runTest(mainRule.dispatcher) {
            fixture.repository.insertPlan(testPlan(start = day(1, 10)))

            val vm = loaded()

            assertEquals(
                listOf(day(1, 10)),
                vm.state.value.overview.questions
                    .map { it.period.dueDate },
            )
        }

    @Test
    fun `a new day regroups`() =
        runTest(mainRule.dispatcher) {
            fixture.store(testPlan(start = day(1, 11)), testPeriod(day(1, 11)))
            val vm = loaded()
            assertTrue(
                vm.state.value.overview.questions
                    .isEmpty(),
            )

            fixture.goTo(day(1, 11))
            runCurrent()

            assertEquals(
                1,
                vm.state.value.overview.questions.size,
            )
        }

    @Test
    fun `a load error shows and retry loads again`() =
        runTest(mainRule.dispatcher) {
            storeLate()
            fixture.accounts.observeFailure = failure

            val vm = loaded()

            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)

            fixture.accounts.observeFailure = null
            vm.onIntent(RecurringIntent.RetryClicked)
            runCurrent()

            assertFalse(vm.state.value.hasError)
            assertEquals(
                1,
                vm.state.value.overview.questions.size,
            )
        }

    @Test
    fun `a reload failure keeps the list and offers a retry`() =
        runTest(mainRule.dispatcher) {
            storeLate()
            val vm = loaded()

            vm.effects.test {
                fixture.accounts.observeFailure = failure
                fixture.accounts.notifyChanged()
                runCurrent()

                assertEquals(RecurringEffect.LoadFailed, awaitItem())
                assertFalse(vm.state.value.hasError)
                assertEquals(
                    1,
                    vm.state.value.overview.questions.size,
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `plus and a tap on a plan ask for the form`() =
        runTest(mainRule.dispatcher) {
            val vm = loaded()

            vm.effects.test {
                vm.onIntent(RecurringIntent.AddClicked)
                vm.onIntent(RecurringIntent.PlanClicked("plan"))
                runCurrent()

                assertEquals(RecurringEffect.OpenPlan(null), awaitItem())
                assertEquals(RecurringEffect.OpenPlan("plan"), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the sheet loads the candidates and prefills the plan`() =
        runTest(mainRule.dispatcher) {
            storeLate()
            fixture.addRow("row", day(1, 8))

            val vm = opened()

            assertEquals(listOf("row"), vm.sheet.candidates?.map { it.candidate.transaction.id })
            assertEquals(
                day(1, 8),
                vm.sheet.candidates
                    ?.single()
                    ?.date,
            )
            assertEquals("1000000", vm.sheet.amountText)
            assertEquals(day(1, 1), vm.sheet.date)
            assertTrue(vm.sheet.isRecordable)
        }

    @Test
    fun `a due date ahead prefills today`() {
        val sheet = AnswerSheetState(testPlan(start = day(2, 1)), testPeriod(day(2, 1)), today = day(1, 10))

        assertEquals(day(1, 10), sheet.date)
    }

    @Test
    fun `the amount keeps digits and the date never passes today`() =
        runTest(mainRule.dispatcher) {
            storeLate()
            val vm = opened()

            answer(vm, AnswerIntent.AmountChanged("1.200a"))
            answer(vm, AnswerIntent.DatePicked(day(1, 20)))

            assertEquals("1200", vm.sheet.amountText)
            assertEquals(day(1, 10), vm.sheet.date)
        }

    @Test
    fun `record writes the typed amount and date and closes the sheet`() =
        runTest(mainRule.dispatcher) {
            storeLate()
            val vm = opened()

            answer(vm, AnswerIntent.AmountChanged("1200000"))
            answer(vm, AnswerIntent.DatePicked(day(1, 9)))
            answer(vm, AnswerIntent.RecordClicked)

            assertNull(vm.state.value.sheet)
            assertEquals(
                1_200_000L,
                fixture.ledger.stored.values
                    .single()
                    .amount,
            )
            assertEquals(PeriodStatus.PAID, status())
        }

    @Test
    fun `record asks to confirm a row of the same amount, then writes`() =
        runTest(mainRule.dispatcher) {
            storeLate()
            // Ten days from the due date: no match, but the same amount.
            fixture.addRow("old", fixture.day(1, 1).minusDays(10))
            val vm = opened()

            answer(vm, AnswerIntent.RecordClicked)

            assertEquals(setOf(ConfirmReason.SameAmount("old")), vm.sheet.confirm)
            assertEquals(1, fixture.ledger.stored.size)

            answer(vm, AnswerIntent.ConfirmAccepted)

            assertNull(vm.state.value.sheet)
            assertEquals(2, fixture.ledger.stored.size)
        }

    @Test
    fun `another row of the same amount shows the dialog again`() =
        runTest(mainRule.dispatcher) {
            storeLate()
            fixture.addRow("old", fixture.day(1, 1).minusDays(10))
            val vm = opened()
            answer(vm, AnswerIntent.RecordClicked)
            fixture.addRow("new", fixture.day(1, 1).minusDays(12))

            answer(vm, AnswerIntent.ConfirmAccepted)

            assertEquals(
                setOf(ConfirmReason.SameAmount("old"), ConfirmReason.SameAmount("new")),
                vm.sheet.confirm,
            )
            assertEquals(2, vm.sheet.candidates?.size)
            assertEquals(2, fixture.ledger.stored.size)
        }

    @Test
    fun `a dismissed dialog writes nothing`() =
        runTest(mainRule.dispatcher) {
            storeLate()
            fixture.addRow("old", fixture.day(1, 1).minusDays(10))
            val vm = opened()
            answer(vm, AnswerIntent.RecordClicked)

            answer(vm, AnswerIntent.ConfirmDismissed)

            assertNull(vm.sheet.confirm)
            assertEquals(1, fixture.ledger.stored.size)
        }

    @Test
    fun `a period that changed closes the sheet with a message`() =
        runTest(mainRule.dispatcher) {
            storeLate()
            val vm = opened()
            fixture.repository.updatePeriod(testPeriod(day(1, 1), status = PeriodStatus.SKIPPED))

            vm.effects.test {
                answer(vm, AnswerIntent.SkipClicked)

                assertNull(vm.state.value.sheet)
                assertEquals(RecurringEffect.Answered(AnswerMessage.PERIOD_CHANGED), awaitItem())
            }
        }

    @Test
    fun `record says that the account cannot be used`() =
        runTest(mainRule.dispatcher) {
            // Usable for the list, but the ledger does not take the row: it changed under the open sheet.
            fixture.accounts.stored["closed"] = testAccount(id = "closed")
            storeLate(accountId = "closed")
            val vm = opened()

            answer(vm, AnswerIntent.RecordClicked)

            assertEquals(AnswerError.ACCOUNT_UNUSABLE, vm.sheet.error)
            assertFalse(vm.sheet.isSaving)
            assertTrue(fixture.ledger.stored.isEmpty())
        }

    @Test
    fun `record says that notifications are still being read`() =
        runTest(mainRule.dispatcher) {
            storeLate(accountId = "bank")
            fixture.repository.isNotificationPending = true
            val vm = opened()

            answer(vm, AnswerIntent.RecordClicked)

            assertEquals(AnswerError.STILL_READING, vm.sheet.error)
            assertFalse(vm.sheet.isSaving)
            assertTrue(fixture.ledger.stored.isEmpty())
        }

    @Test
    fun `record is not offered and refused while the notification may come`() =
        runTest(mainRule.dispatcher) {
            fixture.goTo(day(1, 2))
            fixture.store(testPlan(accountId = "bank", start = day(1, 1)), testPeriod(day(1, 1)))
            val vm = loaded()
            // Not a question yet: the form opens this sheet (Task 10). The list has no line to tap.
            val sheet =
                fixture.actions.load(
                    AnswerSheetState(testPlan(accountId = "bank"), testPeriod(day(1, 1)), day(1, 2)),
                )

            assertFalse(sheet.isRecordable)
            val result = fixture.actions.save(sheet, AnswerIntent.RecordClicked)

            assertEquals(AnswerError.TOO_EARLY, result.sheet?.error)
            assertNull(vm.state.value.sheet)
        }

    @Test
    fun `a second tap while saving does nothing`() =
        runTest(mainRule.dispatcher) {
            storeLate()
            val vm = opened()

            vm.effects.test {
                vm.onIntent(RecurringIntent.Answer(AnswerIntent.SkipClicked))
                vm.onIntent(RecurringIntent.Answer(AnswerIntent.SkipClicked))
                runCurrent()

                assertEquals(PeriodStatus.SKIPPED, status())
                assertNull(vm.state.value.sheet)
                // A second skip would have found the period closed and said so.
                expectNoEvents()
            }
        }

    @Test
    fun `an answer that comes after the sheet was closed does not open it again`() =
        runTest(mainRule.dispatcher) {
            storeLate(accountId = "bank")
            fixture.repository.isNotificationPending = true
            val vm = opened()

            vm.onIntent(RecurringIntent.Answer(AnswerIntent.RecordClicked))
            answer(vm, AnswerIntent.Dismissed)

            assertNull(vm.state.value.sheet)
        }

    @Test
    fun `a failed save says so in the sheet`() =
        runTest(mainRule.dispatcher) {
            storeLate()
            val vm = opened()
            fixture.ledger.failWrite = failure

            answer(vm, AnswerIntent.RecordClicked)

            assertEquals(AnswerError.FAILED, vm.sheet.error)
            assertFalse(vm.sheet.isSaving)
        }

    @Test
    fun `moving a link on an automatic plan says the app writes the next period`() =
        runTest(mainRule.dispatcher) {
            storeMovable(shouldAutoCreate = true)
            val vm = opened()

            vm.effects.test {
                answer(vm, AnswerIntent.RowPicked("row"))

                assertEquals(RecurringEffect.Answered(AnswerMessage.NEXT_PERIOD_WRITTEN), awaitItem())
                assertNull(vm.state.value.sheet)
                assertEquals(PeriodStatus.PAID, status())
            }
        }

    @Test
    fun `moving a link on a plan that asks says nothing`() =
        runTest(mainRule.dispatcher) {
            storeMovable(shouldAutoCreate = false)
            val vm = opened()

            vm.effects.test {
                answer(vm, AnswerIntent.RowPicked("row"))

                assertEquals(PeriodStatus.PAID, status())
                expectNoEvents()
            }
        }

    // Due Jan 1, paid Jan 5, matched to the period of Feb 1. Jan 1 is from before automatic writing was on.
    private suspend fun storeMovable(shouldAutoCreate: Boolean) {
        fixture.store(
            testPlan(start = day(1, 1), shouldAutoCreate = shouldAutoCreate, autoWriteFrom = day(1, 2)),
            testPeriod(day(1, 1)),
            testPeriod(day(2, 1), status = PeriodStatus.PAID, transactionId = "row"),
        )
        fixture.addRow("row", day(1, 5))
    }

    @Test
    fun `reopen says something only when refused`() =
        runTest(mainRule.dispatcher) {
            fixture.store(testPlan(start = day(1, 1)), testPeriod(day(1, 1), status = PeriodStatus.SKIPPED))

            assertNull(fixture.actions.reopen(periodId))
            assertEquals(PeriodStatus.OPEN, status())
            assertEquals(AnswerMessage.PERIOD_CHANGED, fixture.actions.reopen(periodId))
        }

    @Test
    fun `the state and the intents hide names and amounts`() =
        runTest(mainRule.dispatcher) {
            storeLate()
            fixture.addRow("row", day(1, 8))
            val vm = opened()
            val typed = RecurringIntent.Answer(AnswerIntent.AmountChanged("7654321"))

            val text = vm.state.value.toString() + typed

            assertFalse(text, text.contains("Rent"))
            assertFalse(text, text.contains("1000000"))
            assertFalse(text, text.contains("7654321"))
        }
}
