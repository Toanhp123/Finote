package io.github.toanhp123.finote.ui.overview

import androidx.sqlite.SQLiteException
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.repository.BudgetRepository
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** While a bill is paid, no state may set the budget of one ledger against the bills of another. */
@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModelPaymentTest : OverviewViewModelTestBase() {
    private val payment = testRow(LocalDate.of(2026, 11, 15), amount = 300_000)

    // Spent and bills still due, before and after the payment.
    private val before = 0L to 300_000L
    private val after = 300_000L to 0L

    // A manual bill of 300.000 on the 20th, against the total budget of 1.000.000.
    private suspend fun seed() {
        budgets.setUp += november
        budgets.stored["t1"] = testBudget("t1", november)
        accounts.stored["cash"] = testAccount(id = "cash")
        recurring.insertPlan(testPlan(amount = 300_000, start = LocalDate.of(2026, 11, 20)))
    }

    private fun pairs(states: List<OverviewState>) =
        states.mapNotNull { it.hero }.map { (it.budget as BudgetUi.Loaded).total?.spent to it.dues?.total }.distinct()

    @Test
    fun `a payment moves the spent amount and the bills in one state`() =
        runTest(mainRule.dispatcher) {
            seed()
            val vm = open()
            val seen = record(vm)

            transactions.transactionsFlow.value = listOf(payment)
            advanceUntilIdle()

            assertEquals(listOf(before, after), pairs(seen))
        }

    @Test
    fun `a budget read that fails on the payment leaves a consistent hero`() =
        runTest(mainRule.dispatcher) {
            seed()
            val failing =
                object : BudgetRepository by budgets {
                    override fun observeUpTo(month: YearMonth): Flow<List<Budget>> =
                        combine(budgets.observeUpTo(month), transactions.transactionsFlow) { list, rows ->
                            if (rows.isNotEmpty()) throw StorageException(SQLiteException("disk"))
                            list
                        }
                }
            val vm = open(budgetSource = failing)
            val seen = record(vm)

            transactions.transactionsFlow.value = listOf(payment)
            advanceUntilIdle()

            assertEquals(emptyList<Any>(), pairs(seen) - setOf(before, after))
        }
}
