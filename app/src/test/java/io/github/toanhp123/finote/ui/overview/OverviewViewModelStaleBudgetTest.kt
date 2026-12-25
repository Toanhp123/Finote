package io.github.toanhp123.finote.ui.overview

import androidx.sqlite.SQLiteException
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.repository.BudgetRepository
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.model.LedgerSnapshot
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.ui.common.format.freeOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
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
import java.time.YearMonth

/** A budget read that fails after an answer leaves an old budget, which must not be set against live bills. */
@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModelStaleBudgetTest : OverviewViewModelTestBase() {
    private var isFailing = false

    private val flakyBudgets =
        object : BudgetRepository by budgets {
            override fun observeUpTo(month: YearMonth): Flow<List<Budget>> =
                budgets.observeUpTo(month).onEach {
                    if (isFailing) throw StorageException(SQLiteException("disk"))
                }
        }

    private val billDay = LocalDate.of(2026, 11, 20)
    private val payment = testRow(LocalDate.of(2026, 11, 15), amount = 300_000)

    // A manual bill of 300.000 on the 20th; [category] null is the total budget of 1.000.000.
    private suspend fun seed(category: String? = null) {
        budgets.setUp += november
        budgets.stored["t1"] = testBudget("t1", november, category)
        accounts.stored["cash"] = testAccount(id = "cash")
        recurring.insertPlan(testPlan(amount = 300_000, start = billDay))
    }

    // The budget changes and the read of it fails.
    private suspend fun TestScope.failBudget(category: String? = null) {
        isFailing = true
        budgets.update(testBudget("t1", november, category, threshold = 81))
        advanceUntilIdle()
    }

    private fun TestScope.pay() {
        transactions.transactionsFlow.value = listOf(payment)
        advanceUntilIdle()
    }

    private fun hero(vm: OverviewViewModel) = checkNotNull(vm.state.value.hero)

    private fun total(vm: OverviewViewModel) = checkNotNull((hero(vm).budget as BudgetUi.Loaded).total)

    @Test
    fun `a bill paid after the budget read failed leaves the free amount, until a good read`() =
        runTest(mainRule.dispatcher) {
            seed()
            val vm = open(budgetSource = flakyBudgets)
            vm.onIntent(OverviewIntent.DuesClicked)
            failBudget()
            val frozen = hero(vm)

            pay()

            assertEquals(frozen, hero(vm))
            assertEquals(700_000L, freeOf(total(vm), hero(vm).dues))
            // The last bill is paid, so the sheet closed; opened again it lists the frozen card's bill, not nothing.
            assertFalse(vm.state.value.isDuesOpen)
            vm.onIntent(OverviewIntent.DuesClicked)
            assertEquals(1, hero(vm).dues?.count)

            isFailing = false
            resume(vm)

            assertEquals(300_000L, total(vm).spent)
            assertEquals(0L, hero(vm).dues?.total)
            assertEquals(700_000L, freeOf(total(vm), hero(vm).dues))
        }

    @Test
    fun `a budget that fails before the bills answer gives a hero without it, which stays live`() =
        runTest(mainRule.dispatcher) {
            seed()
            val gate = CompletableDeferred<Unit>()
            recurringSource =
                object : RecurringRepository by recurring {
                    override fun observeLedger(from: Long): Flow<LedgerSnapshot> =
                        recurring.observeLedger(from).onStart { gate.await() }
                }
            val vm = open(budgetSource = flakyBudgets)
            failBudget()
            assertNull(vm.state.value.hero)

            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(BudgetUi.Failed, hero(vm).budget)

            pay()

            assertEquals(300_000L, hero(vm).report.expense)
        }

    @Test
    fun `without a total budget a failed budget read does not freeze the spent figure`() =
        runTest(mainRule.dispatcher) {
            seed(category = "food")
            val vm = open(budgetSource = flakyBudgets)
            failBudget(category = "food")

            pay()

            assertNull((hero(vm).budget as BudgetUi.Loaded).total)
            assertEquals(300_000L, hero(vm).report.expense)
            assertTrue(hero(vm).dues?.count == 0)
        }
}
