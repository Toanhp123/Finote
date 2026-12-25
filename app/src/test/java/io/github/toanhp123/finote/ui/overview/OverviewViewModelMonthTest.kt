package io.github.toanhp123.finote.ui.overview

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.category.repository.CategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.model.LedgerSnapshot
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.testPlan
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Overview is always the month of today: the clock passing into a new month moves it. */
@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModelMonthTest : OverviewViewModelTestBase() {
    private val december = november.plusMonths(1)
    private val disk = StorageException(SQLiteException("disk"))

    private fun TestScope.passToDecember() = passTo("2026-12-02T05:00:00Z")

    private fun seedBothMonths() {
        transactions.transactionsFlow.value =
            listOf(
                expense("n", 10_000, "2026-11-03T05:00:00Z"),
                expense("d", 4_000, "2026-12-01T05:00:00Z"),
            )
    }

    @Test
    fun `a new month moves Overview`() =
        runTest(mainRule.dispatcher) {
            budgets.setUp += listOf(november, december)
            budgets.stored["t1"] = testBudget("t1", november)
            budgets.stored["t2"] = testBudget("t2", december)
            seedBothMonths()
            accounts.stored["cash"] = testAccount(id = "cash")
            recurring.insertPlan(testPlan(start = LocalDate.of(2026, 11, 20)))
            val vm = open()
            assertEquals(
                november,
                vm.state.value.hero
                    ?.month,
            )
            assertEquals(
                november,
                vm.state.value.hero
                    ?.dues
                    ?.month,
            )
            vm.onIntent(OverviewIntent.DuesClicked)

            passToDecember()

            val state = vm.state.value
            assertEquals(december, state.month)
            assertEquals(LocalDate.of(2026, 12, 2), state.today)
            assertFalse(state.isLoading)
            assertEquals(december, state.report?.month)
            assertEquals(4_000L, state.report?.expense)
            assertEquals(december, state.hero?.month)
            assertEquals(4_000L, state.hero?.report?.expense)
            val budget = state.hero?.budget as BudgetUi.Loaded
            assertEquals(december, budget.total?.budget?.month)
            val dues = checkNotNull(state.hero.dues)
            assertEquals(december, dues.month)
            assertEquals(listOf(LocalDate.of(2026, 12, 20)), dues.bills.single().dates)
            // The sheet of last month's bills does not come back over the new month.
            assertFalse(state.isDuesOpen)
        }

    @Test
    fun `the new month's hero waits for the new month's bills`() =
        runTest(mainRule.dispatcher) {
            budgets.setUp += listOf(november, december)
            budgets.stored["t1"] = testBudget("t1", november)
            budgets.stored["t2"] = testBudget("t2", december)
            seedBothMonths()
            var gate: CompletableDeferred<Unit>? = null
            recurringSource =
                object : RecurringRepository by recurring {
                    override fun observeLedger(from: Long): Flow<LedgerSnapshot> =
                        recurring.observeLedger(from).onStart { gate?.await() }
                }
            val vm = open()
            val held = CompletableDeferred<Unit>().also { gate = it }

            passToDecember()

            // The report and the budget of December are in; November's bills are not the answer for it.
            assertEquals(
                december,
                vm.state.value.report
                    ?.month,
            )
            assertNull(vm.state.value.hero)

            held.complete(Unit)
            advanceUntilIdle()

            assertEquals(
                december,
                vm.state.value.hero
                    ?.dues
                    ?.month,
            )
        }

    @Test
    fun `a failed read of the new month shows the error, not last month`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("n", 10_000, "2026-11-03T05:00:00Z"))
            val vm = open()

            vm.effects.test {
                transactions.failObserve = disk
                passToDecember()

                val state = vm.state.value
                assertEquals(december, state.month)
                assertTrue(state.hasError)
                assertFalse(state.isLoading)
                assertNull(state.report)
                assertNull(state.hero)
                expectNoEvents()
            }
        }

    @Test
    fun `a new month loads after the old one ended on an error`() =
        runTest(mainRule.dispatcher) {
            // The screen's category list ends the whole combine, so no month would load without a restart.
            seedBothMonths()
            val listed = FakeCategoryRepository()
            listed.failObserve = disk
            val vm = open(listedCategories = listed)
            assertTrue(vm.state.value.hasError)

            listed.failObserve = null
            passToDecember()

            assertEquals(december, vm.state.value.month)
            assertEquals(
                4_000L,
                vm.state.value.report
                    ?.expense,
            )
            assertFalse(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `a new month loads after a failure that kept the data`() =
        runTest(mainRule.dispatcher) {
            seedBothMonths()
            val listed = FakeCategoryRepository()
            // The screen's category list ends the whole combine, so no month would load without a restart.
            val vm = open(listedCategories = listed)

            vm.effects.test {
                listed.failObserve = disk
                listed.notifyChanged()
                advanceUntilIdle()
                assertEquals(OverviewEffect.LoadFailed, awaitItem())

                listed.failObserve = null
                passToDecember()

                assertEquals(december, vm.state.value.month)
                assertEquals(
                    4_000L,
                    vm.state.value.report
                        ?.expense,
                )
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `a late answer of the month just left is dropped`() =
        runTest(mainRule.dispatcher) {
            seedBothMonths()
            val gate = CompletableDeferred<Unit>()
            var isHeld = false
            val held =
                object : CategoryRepository by categories {
                    override fun observeCategories() =
                        categories.observeCategories().onStart { if (isHeld) gate.await() }
                }
            val vm = open(reportCategories = held)
            isHeld = true

            // December's budget answers while its report is held: November's report pairs with it once more.
            passToDecember()

            assertEquals(december, vm.state.value.month)
            assertTrue(vm.state.value.isLoading)
            assertNull(vm.state.value.report)

            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(vm.state.value.isLoading)
            assertEquals(
                december,
                vm.state.value.report
                    ?.month,
            )
        }
}
