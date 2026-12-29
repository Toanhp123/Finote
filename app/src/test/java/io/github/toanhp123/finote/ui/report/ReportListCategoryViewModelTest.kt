package io.github.toanhp123.finote.ui.report

import io.github.toanhp123.finote.domain.budget.GatedBudgets
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.report.model.CategoryPart
import io.github.toanhp123.finote.domain.report.model.MonthAmount
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** The blocks above a category's rows: its months, parts and budget. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReportListCategoryViewModelTest : ReportListViewModelTestBase() {
    private val filter = ReportFilter.ByCategory("cat-1")
    private val october = november.minusMonths(1)

    private fun seed() {
        categories.stored["sub"] = testCategory("sub", name = "Coffee", parentId = "cat-1")
        transactions.transactionsFlow.value =
            listOf(
                row("o", 7_000).copy(timestamp = Instant.parse("2026-10-03T05:00:00Z").toEpochMilli()),
                row("a", 10_000),
                row("b", 5_000, category = "sub"),
            )
        budgets.setUp += november
        budgets.stored["total"] = testBudget("total", november, limit = 900_000)
        budgets.stored["other"] = testBudget("other", november, categoryId = "cat-2", limit = 200_000)
        budgets.stored["t1"] = testBudget("t1", november, categoryId = "cat-1", limit = 100_000)
    }

    private val ReportListViewModel.blocks get() = checkNotNull(state.value.category)

    private fun ReportListViewModel.assertPartsAddUp() =
        assertEquals(state.value.total, blocks.parts.sumOf { it.amount })

    @Test
    fun `a category page carries its months, parts and budget`() =
        runTest(mainRule.dispatcher) {
            seed()

            val vm = open(filter)

            assertEquals(15_000L, vm.state.value.total)
            assertEquals(
                listOf(MonthAmount(october, 7_000, true), MonthAmount(november, 15_000, true)),
                vm.blocks.months,
            )
            assertEquals(listOf(CategoryPart("cat-1", 10_000), CategoryPart("sub", 5_000)), vm.blocks.parts)
            assertEquals(
                "t1",
                vm.blocks.budget
                    ?.budget
                    ?.id,
            )
            assertEquals(15_000L, vm.blocks.budget?.spent)
            assertNull(vm.state.value.selectedMonth)
        }

    @Test
    fun `the page stays loading until the budget answers`() =
        runTest(mainRule.dispatcher) {
            seed()
            val gated = GatedBudgets(budgets)
            val gate = CompletableDeferred<Unit>().also { gated.gates[november] = it }
            val vm = open(filter, gated)
            val seen = mutableListOf<ReportListState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect(seen::add) }

            assertTrue(vm.state.value.isLoading)
            assertTrue(
                vm.state.value.rows
                    .isEmpty(),
            )
            assertNull(vm.state.value.category)

            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(vm.state.value.isLoading)
            assertNotNull(vm.blocks.budget)
            // Rows and blocks arrive in one state: nothing slides in above a row.
            assertTrue(seen.all { it.rows.isEmpty() == (it.category?.budget == null) })
        }

    @Test
    fun `the parts add up to the list total, also after a row changes`() =
        runTest(mainRule.dispatcher) {
            seed()
            val vm = open(filter)
            vm.assertPartsAddUp()

            transactions.transactionsFlow.value +=
                row("r", 2_000, category = "sub", type = TransactionType.REFUND)
            advanceUntilIdle()

            assertEquals(13_000L, vm.state.value.total)
            vm.assertPartsAddUp()
        }

    @Test
    fun `a category without a budget has none`() =
        runTest(mainRule.dispatcher) {
            seed()
            budgets.stored.remove("t1")

            val vm = open(filter)

            assertNull(vm.blocks.budget)
            assertEquals(15_000L, vm.state.value.total)
        }

    @Test
    fun `another list loads no blocks`() =
        runTest(mainRule.dispatcher) {
            seed()
            val gated = GatedBudgets(budgets)
            val others =
                listOf(
                    ReportFilter.ByMerchant("Shop"),
                    ReportFilter.Uncategorized,
                    ReportFilter.TransferFees,
                    ReportFilter.AllSpending,
                    ReportFilter.IncomeByCategory("cat-1"),
                    ReportFilter.UncategorizedIncome,
                )

            others.forEach {
                val vm = open(it, gated)

                assertFalse(vm.state.value.isLoading)
                assertNull(vm.state.value.category)
            }
            assertEquals(0, gated.subscriptions)
        }

    @Test
    fun `the picked month is kept through a reload`() =
        runTest(mainRule.dispatcher) {
            seed()
            val vm = open(filter)

            vm.onIntent(ReportListIntent.ColumnSelected(october))
            transactions.transactionsFlow.value += row("c", 1_000)
            advanceUntilIdle()

            assertEquals(16_000L, vm.state.value.total)
            assertEquals(october, vm.state.value.selectedMonth)
        }

    @Test
    fun `state strings carry no amount`() =
        runTest(mainRule.dispatcher) {
            seed()
            val vm = open(filter)
            val text = "${vm.state.value} ${vm.blocks}"

            listOf("15000", "10000", "5000", "7000", "100000").forEach { assertFalse(it, it in text) }
        }
}
