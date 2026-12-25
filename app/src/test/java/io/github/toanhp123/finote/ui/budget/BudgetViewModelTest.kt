package io.github.toanhp123.finote.ui.budget

import androidx.lifecycle.SavedStateHandle
import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.budget.FakeBudgetRepository
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.repository.BudgetRepository
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.budget.usecase.DeleteBudgetUseCase
import io.github.toanhp123.finote.domain.budget.usecase.EnsureBudgetMonthUseCase
import io.github.toanhp123.finote.domain.budget.usecase.ObserveBudgetAndBillsUseCase
import io.github.toanhp123.finote.domain.budget.usecase.ObserveBudgetMonthUseCase
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.repository.CategoryRepository
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.GatedCategories
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.FakeRecurringRepository
import io.github.toanhp123.finote.domain.recurring.model.LedgerSnapshot
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.report.usecase.ObserveReportInputUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import io.github.toanhp123.finote.ui.navigation.EditBudget
import io.github.toanhp123.finote.ui.navigation.ReportList
import io.github.toanhp123.finote.ui.navigation.ReportListKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val october = YearMonth.of(2026, 10)
    private val november = YearMonth.of(2026, 11)
    private val clock = MutableClock(Instant.parse("2026-11-15T05:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    private val currentDay = CurrentDay(clock)
    private val budgets = FakeBudgetRepository()
    private val categories = FakeCategoryRepository()
    private val transactions = FakeTransactionRepository()
    private val accounts = FakeAccountRepository().apply { stored["cash"] = testAccount(id = "cash") }
    private val recurring = FakeRecurringRepository(transactions, accounts)
    private var recurringFailure: StorageException? = null

    // Fails the plans alone, so the rows and periods of the same read still feed the budget.
    private val failingRecurring =
        object : RecurringRepository by recurring {
            override fun observeLedger(from: Long): Flow<LedgerSnapshot> =
                recurring.observeLedger(from).map { if (recurringFailure != null) it.copy(plans = null) else it }
        }

    private var budgetFailure: StorageException? = null

    // Fails the budget read alone, so the bills read stays good.
    private val failingBudgets =
        object : BudgetRepository by budgets {
            override fun observeUpTo(month: YearMonth): Flow<List<Budget>> =
                budgets.observeUpTo(month).onEach { budgetFailure?.let { failure -> throw failure } }
        }

    private fun TestScope.open(
        handle: SavedStateHandle = SavedStateHandle(),
        categoryRepository: CategoryRepository = categories,
    ): BudgetViewModel {
        val reportInput =
            ObserveReportInputUseCase(transactions, FakeAccountRepository(), categoryRepository, clock)
        return BudgetViewModel(
            savedStateHandle = handle,
            observeBudgetMonth =
                ObserveBudgetMonthUseCase(
                    failingBudgets,
                    EnsureBudgetMonthUseCase(failingBudgets, FakeTransactionRunner(), clock),
                    reportInput,
                    clock,
                ),
            observeCategories = ObserveCategoriesUseCase(categoryRepository),
            deleteBudget = DeleteBudgetUseCase(budgets, FakeTransactionRunner(), clock),
            observeBudgetAndBills =
                ObserveBudgetAndBillsUseCase(
                    failingBudgets,
                    EnsureBudgetMonthUseCase(failingBudgets, FakeTransactionRunner(), clock),
                    failingRecurring,
                    categoryRepository,
                    clock,
                ),
            currentDay = currentDay,
            isDebuggable = true,
        ).also { advanceUntilIdle() }
    }

    private fun setUp(
        month: YearMonth,
        vararg rows: Pair<String, String?>,
    ) {
        budgets.setUp += month
        rows.forEach { (id, category) -> budgets.stored[id] = testBudget(id, month, category) }
    }

    @Test
    fun `rows open the report of their bucket`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val vm = open()

            vm.effects.test {
                vm.onIntent(BudgetIntent.RowClicked("food"))
                assertEquals(
                    BudgetEffect.OpenReport(ReportList("2026-11", ReportListKind.CATEGORY, "food")),
                    awaitItem(),
                )
            }
            assertEquals(
                listOf("food"),
                vm.state.value.rows
                    .map { it.category.id },
            )
        }

    @Test
    fun `total opens all spending`() =
        runTest(mainRule.dispatcher) {
            setUp(november, "t" to null)
            val vm = open()

            vm.effects.test {
                vm.onIntent(BudgetIntent.TotalClicked)
                assertEquals(
                    BudgetEffect.OpenReport(ReportList("2026-11", ReportListKind.ALL_SPENDING)),
                    awaitItem(),
                )
            }
        }

    @Test
    fun `edit and add open the editor`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.effects.test {
                vm.onIntent(BudgetIntent.EditClicked("b1"))
                assertEquals(BudgetEffect.OpenEditor(EditBudget("b1")), awaitItem())
                vm.onIntent(BudgetIntent.AddClicked)
                assertEquals(BudgetEffect.OpenEditor(EditBudget()), awaitItem())
            }
        }

    @Test
    fun `delete asks first and only a yes deletes`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val vm = open()

            vm.onIntent(BudgetIntent.DeleteClicked("b1"))
            assertEquals("b1", vm.state.value.deletingId)
            vm.onIntent(BudgetIntent.DeleteDismissed)
            advanceUntilIdle()
            assertEquals(null, vm.state.value.deletingId)
            assertTrue("b1" in budgets.stored)

            vm.onIntent(BudgetIntent.DeleteClicked("b1"))
            vm.onIntent(BudgetIntent.DeleteConfirmed)
            advanceUntilIdle()
            assertEquals(null, vm.state.value.deletingId)
            assertFalse("b1" in budgets.stored)
        }

    @Test
    fun `an empty current month can add a budget`() =
        runTest(mainRule.dispatcher) {
            val state = open().state.value

            assertFalse(state.isLoading)
            assertTrue(state.isAddEnabled)
        }

    @Test
    fun `add stays on while a shown expense category has no budget and goes off when all have one`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            categories.stored["pay"] = testCategory("pay", type = CategoryType.INCOME)
            categories.stored["hidden"] = testCategory("hidden").copy(isHidden = true)
            categories.stored["sub"] = testCategory("sub", parentId = "food")
            setUp(november, "t" to null)
            assertTrue(open().state.value.isAddEnabled)

            budgets.stored["b1"] = testBudget("b1", november, "food")
            assertFalse(open().state.value.isAddEnabled)
        }

    @Test
    fun `past month hides add and edit`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            assertTrue(vm.state.value.isAddEnabled)

            vm.onIntent(BudgetIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(october, vm.state.value.month)
            assertFalse(vm.state.value.isAddEnabled)
            assertFalse(vm.state.value.isCurrentMonth)
        }

    @Test
    fun `next month is refused at the current month`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.onIntent(BudgetIntent.NextMonth)
            advanceUntilIdle()
            assertEquals(november, vm.state.value.month)

            vm.onIntent(BudgetIntent.PreviousMonth)
            vm.onIntent(BudgetIntent.NextMonth)
            advanceUntilIdle()
            assertEquals(november, vm.state.value.month)
        }

    @Test
    fun `month survives process death`() =
        runTest(mainRule.dispatcher) {
            val handle = SavedStateHandle()
            open(handle).onIntent(BudgetIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(october, open(handle).state.value.month)
        }

    @Test
    fun `retry after a storage error shows the data`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            transactions.failObserve = StorageException(SQLiteException("disk"))
            val vm = open()
            assertTrue(vm.state.value.hasError)

            transactions.failObserve = null
            vm.onIntent(BudgetIntent.RetryClicked)
            advanceUntilIdle()

            assertFalse(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
            assertEquals(1, vm.state.value.rows.size)
        }

    @Test
    fun `retry while storage still fails keeps the error state`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            transactions.failObserve = StorageException(SQLiteException("disk"))
            val vm = open()

            vm.onIntent(BudgetIntent.RetryClicked)
            advanceUntilIdle()
            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)

            transactions.failObserve = null
            vm.onIntent(BudgetIntent.RetryClicked)
            advanceUntilIdle()
            assertFalse(vm.state.value.hasError)
            assertEquals(1, vm.state.value.rows.size)
        }

    @Test
    fun `retry after the category list fails restarts the whole chain`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            categories.failObserve = StorageException(SQLiteException("disk"))
            val vm = open()
            assertTrue(vm.state.value.hasError)

            categories.failObserve = null
            vm.onIntent(BudgetIntent.RetryClicked)
            advanceUntilIdle()

            assertFalse(vm.state.value.hasError)
            assertEquals(1, vm.state.value.rows.size)
        }

    // The day rolls on inside the same month, so the new day subscribes the month again and storage fails.
    private fun TestScope.failSameMonthReload() {
        transactions.failObserve = StorageException(SQLiteException("disk"))
        clock.now = Instant.parse("2026-11-16T05:00:00Z")
        currentDay.refresh()
        advanceUntilIdle()
    }

    @Test
    fun `a failed reload after the month ends does not leave Add on the past month`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val vm = open()
            assertTrue(vm.state.value.isAddEnabled)

            transactions.failObserve = StorageException(SQLiteException("disk"))
            clock.now = Instant.parse("2026-12-01T05:00:00Z")
            currentDay.refresh()
            advanceUntilIdle()

            assertEquals(1, vm.state.value.rows.size)
            assertFalse(vm.state.value.isAddEnabled)
        }

    @Test
    fun `failed load of a new month shows the error state, not the old month`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val vm = open()
            assertEquals(1, vm.state.value.rows.size)

            transactions.failObserve = StorageException(SQLiteException("disk"))
            vm.onIntent(BudgetIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(october, vm.state.value.month)
            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
            assertTrue(
                vm.state.value.rows
                    .isEmpty(),
            )
            vm.effects.test { expectNoEvents() }
        }

    @Test
    fun `same-month reload failure keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val vm = open()

            vm.effects.test {
                failSameMonthReload()

                assertEquals(1, vm.state.value.rows.size)
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(BudgetEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `categories flow failure after data keeps the rows`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val vm = open()

            vm.effects.test {
                categories.failObserve = StorageException(SQLiteException("disk"))
                categories.notifyChanged()
                advanceUntilIdle()

                assertEquals(1, vm.state.value.rows.size)
                assertFalse(vm.state.value.hasError)
                assertEquals(BudgetEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `snackbar retry after LoadFailed re-subscribes and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val vm = open()

            vm.effects.test {
                failSameMonthReload()
                assertEquals(1, vm.state.value.rows.size)
                assertEquals(BudgetEffect.LoadFailed, awaitItem())
                val subscriptions = transactions.observedAccountIds.size

                transactions.failObserve = null
                categories.stored["rent"] = testCategory("rent")
                budgets.stored["b2"] = testBudget("b2", november, "rent")
                vm.onIntent(BudgetIntent.RetryClicked)
                advanceUntilIdle()

                assertTrue(transactions.observedAccountIds.size > subscriptions)
                assertEquals(2, vm.state.value.rows.size)
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `snackbar retry that fails again keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val vm = open()

            vm.effects.test {
                failSameMonthReload()
                assertEquals(BudgetEffect.LoadFailed, awaitItem())

                // Storage still fails: the Retry runs again, and the rows on screen must stay.
                vm.onIntent(BudgetIntent.RetryClicked)
                advanceUntilIdle()

                assertEquals(1, vm.state.value.rows.size)
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(BudgetEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `resume after an unused LoadFailed restarts the load and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val vm = open()

            vm.effects.test {
                failSameMonthReload()
                assertEquals(BudgetEffect.LoadFailed, awaitItem())

                // A page opened over the screen cancelled the snackbar; the user comes back with no Retry pressed.
                transactions.failObserve = null
                categories.stored["rent"] = testCategory("rent")
                budgets.stored["b2"] = testBudget("b2", november, "rent")
                vm.onIntent(BudgetIntent.Resumed)
                advanceUntilIdle()

                assertEquals(2, vm.state.value.rows.size)
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `resume restart that fails again keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val vm = open()

            vm.effects.test {
                failSameMonthReload()
                assertEquals(BudgetEffect.LoadFailed, awaitItem())

                // Storage still fails when the user comes back.
                vm.onIntent(BudgetIntent.Resumed)
                advanceUntilIdle()

                assertEquals(1, vm.state.value.rows.size)
                assertFalse(vm.state.value.hasError)
                assertEquals(BudgetEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `moving to another month after a kept-data failure shows that month, not the old rows`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            categories.stored["rent"] = testCategory("rent")
            setUp(november, "b1" to "food")
            setUp(october, "b2" to "rent")
            val vm = open()

            vm.effects.test {
                categories.failObserve = StorageException(SQLiteException("disk"))
                categories.notifyChanged()
                advanceUntilIdle()
                assertEquals(BudgetEffect.LoadFailed, awaitItem())

                categories.failObserve = null
                vm.onIntent(BudgetIntent.PreviousMonth)
                advanceUntilIdle()

                assertEquals(october, vm.state.value.month)
                assertFalse(vm.state.value.isLoading)
                assertFalse(vm.state.value.hasError)
                assertEquals(
                    listOf("rent"),
                    vm.state.value.rows
                        .map { it.category.id },
                )
            }
        }

    @Test
    fun `moving to another month after a failed first load shows that month`() =
        runTest(mainRule.dispatcher) {
            categories.stored["rent"] = testCategory("rent")
            setUp(october, "b2" to "rent")
            categories.failObserve = StorageException(SQLiteException("disk"))
            val vm = open()
            assertTrue(vm.state.value.hasError)

            categories.failObserve = null
            vm.onIntent(BudgetIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(october, vm.state.value.month)
            assertFalse(vm.state.value.isLoading)
            assertFalse(vm.state.value.hasError)
            assertEquals(
                listOf("rent"),
                vm.state.value.rows
                    .map { it.category.id },
            )
        }

    @Test
    fun `a new attempt that fails after an unused LoadFailed sends LoadFailed again`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val vm = open()

            vm.effects.test {
                failSameMonthReload()
                assertEquals(BudgetEffect.LoadFailed, awaitItem())

                // The snackbar timed out: no Retry. The next day re-subscribes the month and storage still fails.
                clock.now = Instant.parse("2026-11-17T05:00:00Z")
                currentDay.refresh()
                advanceUntilIdle()

                assertEquals(BudgetEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `one failure that reaches both catches sends LoadFailed once`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val gated = GatedCategories(categories)
            val vm = open(categoryRepository = gated)
            // [0] is the screen's own list, [1] the one read inside the budget month.
            assertEquals(2, gated.failures.size)

            vm.effects.test {
                // The budget month fails first and the screen's list after it: the order that used to send two.
                gated.failures[1].complete(Unit)
                advanceUntilIdle()
                gated.failures[0].complete(Unit)
                advanceUntilIdle()

                assertEquals(BudgetEffect.LoadFailed, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `a categories change after LoadFailed keeps the snackbar retry working`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            val vm = open()

            vm.effects.test {
                failSameMonthReload()
                assertEquals(BudgetEffect.LoadFailed, awaitItem())

                categories.stored["rent"] = testCategory("rent")
                categories.notifyChanged()
                advanceUntilIdle()
                transactions.failObserve = null
                budgets.stored["b2"] = testBudget("b2", november, "rent")
                vm.onIntent(BudgetIntent.RetryClicked)
                advanceUntilIdle()

                assertEquals(2, vm.state.value.rows.size)
            }
        }

    @Test
    fun `a new day moves the current month`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            assertEquals(LocalDate.of(2026, 11, 15), vm.state.value.today)

            clock.now = Instant.parse("2026-12-01T05:00:00Z")
            currentDay.refresh()
            advanceUntilIdle()

            assertEquals(YearMonth.of(2026, 12), vm.state.value.currentMonth)
            assertEquals(LocalDate.of(2026, 12, 1), vm.state.value.today)
        }

    @Test
    fun `the month on screen does not jump on a new day`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            clock.now = Instant.parse("2026-12-01T05:00:00Z")
            currentDay.refresh()
            advanceUntilIdle()

            assertEquals(november, vm.state.value.month)
            assertEquals(YearMonth.of(2026, 12), vm.state.value.currentMonth)
            assertFalse(vm.state.value.isAddEnabled)
        }

    @Test
    fun `the bills reach the state`() =
        runTest(mainRule.dispatcher) {
            recurring.insertPlan(testPlan(start = LocalDate.of(2026, 11, 20)))

            val dues = open().state.value.dues

            assertEquals(november, dues?.month)
            assertEquals(1_000_000L, dues?.total)
        }

    @Test
    fun `a failed budget read takes the bills away until Retry brings both back`() =
        runTest(mainRule.dispatcher) {
            setUp(november, "t" to null)
            recurring.insertPlan(testPlan(start = LocalDate.of(2026, 11, 20)))
            val vm = open()
            assertEquals(
                1_000_000L,
                vm.state.value.dues
                    ?.total,
            )

            budgetFailure = StorageException(SQLiteException("disk"))
            budgets.update(testBudget("t", november, threshold = 81))
            advanceUntilIdle()
            categories.notifyChanged() // A re-pair of the kept rows must not bring the line back.
            advanceUntilIdle()

            assertEquals(null, vm.state.value.dues)

            budgetFailure = null
            vm.onIntent(BudgetIntent.RetryClicked)
            advanceUntilIdle()

            assertEquals(
                1_000_000L,
                vm.state.value.dues
                    ?.total,
            )
        }

    @Test
    fun `a bills error is silent and the list stays`() =
        runTest(mainRule.dispatcher) {
            categories.stored["food"] = testCategory("food")
            setUp(november, "b1" to "food")
            recurringFailure = StorageException(SQLiteException("disk"))
            val vm = open()

            assertEquals(null, vm.state.value.dues)
            assertEquals(1, vm.state.value.rows.size)
            assertFalse(vm.state.value.hasError)
            vm.effects.test { expectNoEvents() }
        }

    @Test
    fun `a return after a bills error reads the bills again`() =
        runTest(mainRule.dispatcher) {
            recurring.insertPlan(testPlan(start = LocalDate.of(2026, 11, 20)))
            recurringFailure = StorageException(SQLiteException("disk"))
            val vm = open()

            recurringFailure = null
            vm.onIntent(BudgetIntent.Resumed)
            advanceUntilIdle()

            assertEquals(
                1_000_000L,
                vm.state.value.dues
                    ?.total,
            )
        }

    @Test
    fun `a new day reads the bills again`() =
        runTest(mainRule.dispatcher) {
            recurring.insertPlan(testPlan(start = LocalDate.of(2026, 12, 5)))
            val vm = open()
            assertEquals(
                0L,
                vm.state.value.dues
                    ?.total,
            )

            clock.now = Instant.parse("2026-12-01T05:00:00Z")
            currentDay.refresh()
            advanceUntilIdle()
            // Only the current month carries bills, and the screen stays on the month it showed.
            vm.onIntent(BudgetIntent.NextMonth)
            advanceUntilIdle()

            assertEquals(
                YearMonth.of(2026, 12),
                vm.state.value.dues
                    ?.month,
            )
            assertEquals(
                1_000_000L,
                vm.state.value.dues
                    ?.total,
            )
        }

    @Test
    fun `a bills error does not stop the read of the next day`() =
        runTest(mainRule.dispatcher) {
            recurringFailure = StorageException(SQLiteException("disk"))
            val vm = open()

            recurringFailure = null
            clock.now = Instant.parse("2026-11-16T05:00:00Z")
            currentDay.refresh()
            advanceUntilIdle()

            assertEquals(
                november,
                vm.state.value.dues
                    ?.month,
            )
        }

    @Test
    fun `a payment moves the spent amount and the bills in one state`() =
        runTest(mainRule.dispatcher) {
            setUp(november, "t" to null)
            recurring.insertPlan(testPlan(amount = 300_000, start = LocalDate.of(2026, 11, 20)))
            val vm = open()
            val seen = mutableListOf<Pair<Long?, Long?>>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                vm.state.collect { seen += it.total?.spent to it.dues?.total }
            }

            transactions.transactionsFlow.value = listOf(testRow(LocalDate.of(2026, 11, 15), amount = 300_000))
            advanceUntilIdle()

            assertEquals(listOf(0L to 300_000L, 300_000L to 0L), seen.distinct())
        }
}
