package io.github.toanhp123.finote.ui.report

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.budget.GatedBudgets
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same-key rule: a reload failure keeps the rows on screen, a first-load failure is the error state. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReportListViewModelLoadFailureTest : ReportListViewModelTestBase() {
    private val filter = ReportFilter.ByCategory("cat-1")

    // A change of the category list makes the running source emit again, and storage fails on that emission.
    private fun TestScope.failReload() {
        categories.failObserve = StorageException(SQLiteException("disk"))
        categories.notifyChanged()
        advanceUntilIdle()
    }

    private fun TestScope.openWithRowA(): ReportListViewModel {
        transactions.transactionsFlow.value = listOf(row("a", 10_000))
        return open(filter)
    }

    @Test
    fun `reload failure with data keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = openWithRowA()

            vm.effects.test {
                failReload()

                assertEquals(
                    listOf("a"),
                    vm.state.value.rows
                        .map { it.transaction.id },
                )
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(ReportListEffect.LoadFailed, awaitItem())
                // One failure, one snackbar.
                expectNoEvents()
            }
        }

    @Test
    fun `snackbar retry after LoadFailed shows fresh data`() =
        runTest(mainRule.dispatcher) {
            val vm = openWithRowA()

            vm.effects.test {
                failReload()
                assertEquals(ReportListEffect.LoadFailed, awaitItem())

                categories.failObserve = null
                transactions.transactionsFlow.value += row("b", 5_000)
                vm.onIntent(ReportListIntent.RetryClicked)
                // The rows stay while the retry runs: no skeleton, no error state.
                assertFalse(vm.state.value.isLoading)
                assertFalse(vm.state.value.hasError)
                advanceUntilIdle()

                assertEquals(
                    setOf("a", "b"),
                    vm.state.value.rows
                        .map { it.transaction.id }
                        .toSet(),
                )
                assertEquals(15_000L, vm.state.value.total)
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `first-load failure shows the error state`() =
        runTest(mainRule.dispatcher) {
            transactions.failObserve = StorageException(SQLiteException("disk"))
            val vm = open(filter)

            vm.effects.test {
                assertTrue(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertTrue(
                    vm.state.value.rows
                        .isEmpty(),
                )
                expectNoEvents()
            }
        }

    @Test
    fun `snackbar retry that fails again keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = openWithRowA()

            vm.effects.test {
                failReload()
                assertEquals(ReportListEffect.LoadFailed, awaitItem())

                // Storage still fails: the retry subscribes again, the rows on screen stay.
                vm.onIntent(ReportListIntent.RetryClicked)
                advanceUntilIdle()

                assertEquals(
                    listOf("a"),
                    vm.state.value.rows
                        .map { it.transaction.id },
                )
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(ReportListEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `resume after an unused LoadFailed restarts the load and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            val vm = openWithRowA()

            vm.effects.test {
                failReload()
                assertEquals(ReportListEffect.LoadFailed, awaitItem())

                // A rotation or a locale change cancelled the snackbar; the user has pressed no Retry.
                categories.failObserve = null
                transactions.transactionsFlow.value += row("b", 5_000)
                vm.onIntent(ReportListIntent.Resumed)
                // The rows stay while the restart runs: no skeleton, no error state.
                assertFalse(vm.state.value.isLoading)
                assertFalse(vm.state.value.hasError)
                advanceUntilIdle()

                assertEquals(
                    setOf("a", "b"),
                    vm.state.value.rows
                        .map { it.transaction.id }
                        .toSet(),
                )
                assertEquals(15_000L, vm.state.value.total)
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `resume restart that fails again keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = openWithRowA()

            vm.effects.test {
                failReload()
                assertEquals(ReportListEffect.LoadFailed, awaitItem())

                vm.onIntent(ReportListIntent.Resumed)
                advanceUntilIdle()

                assertEquals(
                    listOf("a"),
                    vm.state.value.rows
                        .map { it.transaction.id },
                )
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(ReportListEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `resume with nothing failed restarts nothing`() =
        runTest(mainRule.dispatcher) {
            val vm = openWithRowA()

            vm.effects.test {
                vm.onIntent(ReportListIntent.Resumed)
                advanceUntilIdle()

                assertFalse(vm.state.value.isLoading)
                assertFalse(vm.state.value.hasError)
                expectNoEvents()
            }
        }

    // A budget of cat-1 for the viewed month, behind a source the test can fail.
    private fun budgetedRowA(): GatedBudgets {
        budgets.setUp += november
        budgets.stored["t1"] = testBudget("t1", november, categoryId = "cat-1", limit = 100_000)
        transactions.transactionsFlow.value = listOf(row("a", 10_000))
        return GatedBudgets(budgets)
    }

    private fun ReportListState.assertListWithoutBudget(
        ids: Set<String>,
        total: Long,
    ) {
        assertFalse(isLoading)
        assertFalse(hasError)
        assertEquals(ids, rows.map { it.transaction.id }.toSet())
        assertEquals(total, this.total)
        assertNotNull(category)
        assertNull(category?.budget)
    }

    @Test
    fun `a failing budget leaves the list and takes its bar away`() =
        runTest(mainRule.dispatcher) {
            val gated = budgetedRowA()
            val disk = StorageException(SQLiteException("disk"))

            // On the first load.
            gated.failures[november] = disk
            val failed = open(filter, gated)
            failed.effects.test {
                failed.state.value.assertListWithoutBudget(setOf("a"), 10_000)
                expectNoEvents()
            }

            // After an answer: the old "spent / limit" goes, and the list stays live.
            gated.failures.clear()
            val vm = open(filter, gated)
            assertNotNull(
                vm.state.value.category
                    ?.budget,
            )
            vm.effects.test {
                gated.failures[november] = disk
                budgets.update(testBudget("t1", november, categoryId = "cat-1", limit = 50_000))
                advanceUntilIdle()
                vm.state.value.assertListWithoutBudget(setOf("a"), 10_000)

                transactions.transactionsFlow.value += row("b", 5_000)
                advanceUntilIdle()
                vm.state.value.assertListWithoutBudget(setOf("a", "b"), 15_000)
                expectNoEvents()
            }
        }

    @Test
    fun `resuming loads a failed budget again`() =
        runTest(mainRule.dispatcher) {
            val gated = budgetedRowA()
            gated.failures[november] = StorageException(SQLiteException("disk"))
            val vm = open(filter, gated)
            val seen = mutableListOf<ReportListState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect(seen::add) }

            vm.effects.test {
                gated.failures.clear()
                vm.onIntent(ReportListIntent.Resumed)
                advanceUntilIdle()

                assertEquals(
                    "t1",
                    vm.state.value.category
                        ?.budget
                        ?.budget
                        ?.id,
                )
                // The rows stay on screen meanwhile.
                assertTrue(seen.all { !it.isLoading && !it.hasError && it.rows.size == 1 })
                expectNoEvents()
            }
        }

    @Test
    fun `a budget and a list that both fail send one LoadFailed and one resume brings both back`() =
        runTest(mainRule.dispatcher) {
            val gated = budgetedRowA()
            val vm = open(filter, gated)
            val perLoad = gated.subscriptions

            vm.effects.test {
                gated.failures[november] = StorageException(SQLiteException("disk"))
                budgets.update(testBudget("t1", november, categoryId = "cat-1", limit = 50_000))
                advanceUntilIdle()
                failReload()

                vm.state.value.assertListWithoutBudget(setOf("a"), 10_000)
                assertEquals(ReportListEffect.LoadFailed, awaitItem())
                expectNoEvents()

                gated.failures.clear()
                categories.failObserve = null
                val before = gated.subscriptions
                vm.onIntent(ReportListIntent.Resumed)
                advanceUntilIdle()

                assertNotNull(
                    vm.state.value.category
                        ?.budget,
                )
                assertEquals(1, vm.state.value.rows.size)
                assertEquals(perLoad, gated.subscriptions - before)
                expectNoEvents()
            }
        }
}
