package io.github.toanhp123.finote.domain.budget.usecase

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.budget.FakeBudgetRepository
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetAndBills
import io.github.toanhp123.finote.domain.budget.repository.BudgetRepository
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.category.repository.CategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.FakeRecurringRepository
import io.github.toanhp123.finote.domain.recurring.model.LedgerSnapshot
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.recurring.testZone
import io.github.toanhp123.finote.domain.recurring.usecase.ObserveRecurringUseCase
import io.github.toanhp123.finote.domain.report.usecase.ObserveReportInputUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class ObserveBudgetAndBillsUseCaseTest {
    private val october = YearMonth.of(2026, 10)
    private val november = YearMonth.of(2026, 11)
    private val disk = StorageException(SQLiteException("disk"))
    private val clock = Clock.fixed(Instant.parse("2026-11-15T05:00:00Z"), testZone)
    private val budgets = FakeBudgetRepository()
    private val categories = FakeCategoryRepository()
    private val transactions = FakeTransactionRepository()
    private val accounts =
        FakeAccountRepository().apply {
            stored["cash"] = testAccount(id = "cash")
            stored["bank"] = testAccount(id = "bank").copy(bankPackageName = "fake.bank")
        }
    private val repository = FakeRecurringRepository(transactions, accounts)

    private fun useCase(
        budgetSource: BudgetRepository = budgets,
        recurringSource: RecurringRepository = repository,
        categorySource: CategoryRepository = categories,
    ) = ObserveBudgetAndBillsUseCase(
        budgetSource,
        EnsureBudgetMonthUseCase(budgetSource, FakeTransactionRunner(), clock),
        recurringSource,
        categorySource,
        clock,
    )

    private fun date(
        month: Int,
        day: Int,
    ): LocalDate = LocalDate.of(2026, month, day)

    private fun observeMonth(today: LocalDate) = useCase()(today)

    private suspend fun recurringOf(today: LocalDate) = checkNotNull(observeMonth(today).first().recurring)

    // The total budget of 1.000.000 and a bill of 300.000 on the 20th.
    private suspend fun seedBudgetAndBill() {
        budgets.setUp += november
        budgets.stored["t1"] = testBudget("t1", november)
        repository.insertPlan(testPlan(amount = 300_000, start = date(11, 20)))
    }

    private fun payment() = testRow(date(11, 15), amount = 300_000)

    // Spent of the total budget and the bills still due.
    private fun BudgetAndBills.pair() = budget?.total?.spent to recurring?.dues?.total

    @Test
    fun `a payment changes the budget and the bills in the same emission`() =
        runTest {
            seedBudgetAndBill()

            observeMonth(date(11, 15)).test {
                assertEquals(0L to 300_000L, awaitItem().pair())

                transactions.transactionsFlow.value = listOf(payment())

                assertEquals(300_000L to 0L, awaitItem().pair())
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `budgets that cannot be read leave the bills live`() =
        runTest {
            seedBudgetAndBill()
            val failing =
                object : BudgetRepository by budgets {
                    override fun observeUpTo(month: YearMonth): Flow<List<Budget>> = flow { throw disk }
                }

            useCase(budgetSource = failing)(date(11, 15)).test {
                assertEquals(null to 300_000L, awaitItem().pair())

                transactions.transactionsFlow.value = listOf(payment())

                val next = awaitItem()
                assertNull(next.budget)
                assertEquals(0L, next.recurring?.dues?.total)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a failed copy forward leaves the bills live`() =
        runTest {
            seedBudgetAndBill()
            val failing =
                object : BudgetRepository by budgets {
                    override suspend fun isSetUp(month: YearMonth): Boolean = throw disk
                }

            val result = useCase(budgetSource = failing)(date(11, 15)).first()

            assertEquals(null to 300_000L, result.pair())
        }

    @Test
    fun `categories that cannot be read leave the bills live`() =
        runTest {
            seedBudgetAndBill()
            categories.failObserve = disk

            val result = observeMonth(date(11, 15)).first()

            assertEquals(null to 300_000L, result.pair())
        }

    @Test
    fun `plans that cannot be read leave the budget live`() =
        runTest {
            seedBudgetAndBill()
            val failing =
                object : RecurringRepository by repository {
                    override fun observeLedger(from: Long): Flow<LedgerSnapshot> =
                        repository.observeLedger(from).map { it.copy(plans = null) }
                }

            useCase(recurringSource = failing)(date(11, 15)).test {
                assertEquals(0L to null, awaitItem().pair())

                transactions.transactionsFlow.value = listOf(payment())

                assertEquals(300_000L to null, awaitItem().pair())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `rows that cannot be read fail the budget and the bills together`() =
        runTest {
            seedBudgetAndBill()
            transactions.failObserve = disk

            observeMonth(date(11, 15)).test {
                assertTrue(awaitError() is StorageException)
            }
        }

    @Test
    fun `a failure that is not of the storage is not swallowed`() =
        runTest {
            seedBudgetAndBill()
            categories.failObserve = IllegalStateException("bug")

            observeMonth(date(11, 15)).test {
                assertTrue(awaitError() is IllegalStateException)
            }
        }

    // The rows reach back before the month for the bills, and have no upper end; the budget counts its month only.
    @Test
    fun `rows outside the month do not change the budget`() =
        runTest {
            budgets.setUp += listOf(october, november)
            budgets.stored["o"] = testBudget("o", october, isRollover = true)
            budgets.stored["n"] = testBudget("n", november, isRollover = true)
            transactions.transactionsFlow.value =
                listOf(
                    testRow(date(9, 30), id = "september", amount = 1_000),
                    testRow(date(10, 10), id = "october", amount = 20_000),
                    testRow(date(11, 10), id = "november", amount = 300_000),
                    testRow(date(12, 2), id = "december", amount = 4_000_000),
                )
            val alone =
                ObserveBudgetMonthUseCase(
                    budgets,
                    EnsureBudgetMonthUseCase(budgets, FakeTransactionRunner(), clock),
                    ObserveReportInputUseCase(transactions, accounts, categories, clock),
                    clock,
                )

            val budget = observeMonth(date(11, 15)).first().budget

            assertNotNull(budget)
            assertEquals(alone(november).first(), budget)
            assertEquals(300_000L, budget?.total?.spent)
            assertEquals(980_000L, budget?.total?.carry)
        }

    @Test
    fun `the budgets are copied forward to the month of today`() =
        runTest {
            budgets.setUp += october
            budgets.stored["o"] = testBudget("o", october)

            val budget = observeMonth(date(11, 15)).first().budget

            assertEquals(november, budget?.total?.budget?.month)
        }

    @Test
    fun `questions equal those of the recurring page`() =
        runTest {
            listOf("late" to date(11, 13), "today" to date(11, 15), "later" to date(11, 20)).forEach { (id, due) ->
                repository.insertPlan(testPlan(id = id, name = id, start = due, nextDue = due.plusMonths(1)))
                repository.insertPeriods(listOf(testPeriod(due, planId = id)))
            }

            val month = recurringOf(date(11, 15))
            val page = ObserveRecurringUseCase(repository, accounts)(date(11, 15)).first()

            assertEquals(listOf("late", "today"), month.questions.map { it.plan.id })
            assertEquals(page.questions, month.questions)
        }

    @Test
    fun `a yearly bill of 28-11 paid on 28-10 is cleared on 01-12`() =
        runTest {
            val plan =
                testPlan(
                    accountId = "bank",
                    frequency = RecurrenceFrequency.YEARLY,
                    start = date(11, 28),
                    nextDue = date(11, 28).plusYears(1),
                )
            repository.insertPlan(plan)
            repository.insertPeriods(listOf(testPeriod(date(11, 28))))
            assertEquals(1, recurringOf(date(12, 1)).dues.count)

            transactions.transactionsFlow.value = listOf(testRow(date(10, 28), accountId = "bank"))

            assertEquals(0, recurringOf(date(12, 1)).dues.count)
        }

    @Test
    fun `a new row clears its bill while observed`() =
        runTest {
            repository.insertPlan(testPlan(start = date(11, 20)))

            observeMonth(date(11, 15)).test {
                assertEquals(1_000_000L, awaitItem().recurring?.dues?.total)

                transactions.transactionsFlow.value = listOf(testRow(date(11, 15)))

                assertEquals(0L, awaitItem().recurring?.dues?.total)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a paid period reaches the dues, so its date is not scheduled again`() =
        runTest {
            repository.insertPlan(testPlan(start = date(11, 20)))
            val row = testRow(date(11, 20), amount = 1)
            repository.insertPeriods(
                listOf(testPeriod(date(11, 20), status = PeriodStatus.PAID, transactionId = row.id)),
            )
            transactions.transactionsFlow.value = listOf(row)

            assertEquals(0, recurringOf(date(11, 15)).dues.count)
        }

    @Test
    fun `deleting a linked payment brings the bill back and restoring it clears it`() =
        runTest {
            repository.insertPlan(testPlan(start = date(11, 20)))
            val row = testRow(date(11, 20))
            repository.insertPeriods(
                listOf(testPeriod(date(11, 20), status = PeriodStatus.PAID, transactionId = row.id)),
            )
            transactions.transactionsFlow.value = listOf(row)

            observeMonth(date(11, 15)).test {
                assertEquals(0, awaitItem().recurring?.dues?.count)

                transactions.transactionsFlow.value = listOf(row.copy(deletedAt = 1L))
                assertEquals(1, awaitItem().recurring?.dues?.count)

                transactions.transactionsFlow.value = listOf(row)
                assertEquals(0, awaitItem().recurring?.dues?.count)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a payment dated after the month clears its bill`() =
        runTest {
            repository.insertPlan(testPlan(start = date(11, 28)))
            transactions.transactionsFlow.value = listOf(testRow(date(12, 2)))

            assertEquals(0, recurringOf(date(11, 15)).dues.count)
        }

    @Test
    fun `strings carry no name or amount`() =
        runTest {
            budgets.setUp += november
            budgets.stored["t1"] = testBudget("t1", november, limit = 7_654_321)
            repository.insertPlan(testPlan(name = "Secret", amount = 7_654_321, start = date(11, 13)))
            repository.insertPeriods(listOf(testPeriod(date(11, 13))))

            val result = observeMonth(date(11, 15)).first()
            val month = checkNotNull(result.recurring)
            val texts = listOf(result, month, month.dues, month.dues.bills.single()).map { it.toString() }

            texts.forEach { assertFalse(it, "Secret" in it || "7654321" in it) }
        }
}
