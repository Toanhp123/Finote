package io.github.toanhp123.finote.ui.report

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ReportListViewModelTest : ReportListViewModelTestBase() {
    @Test
    fun `shows rows and total of the filter`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value =
                listOf(
                    row("a", 10_000),
                    row("refund", 2_000, type = TransactionType.REFUND),
                    row("other", 5_000, category = "cat-2"),
                )

            val state = open(ReportFilter.ByCategory("cat-1")).state.value

            assertFalse(state.isLoading)
            assertEquals(
                mapOf("a" to 10_000L, "refund" to -2_000L),
                state.rows.associate {
                    it.transaction.id to
                        it.amount
                },
            )
            assertEquals(8_000L, state.total)
            assertEquals(november, state.month)
            assertEquals(setOf("cat-1", "cat-2"), state.categoriesById.keys)
        }

    @Test
    fun `state carries today and days`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(row("a", 10_000), row("b", 5_000))

            val state = open(ReportFilter.ByCategory("cat-1")).state.value

            assertEquals(LocalDate.of(2026, 12, 7), state.today)
            assertEquals(listOf(LocalDate.of(2026, 11, 3)), state.days.map { it.date })
            assertEquals(state.rows, state.days.single().rows)
        }

    @Test
    fun `fee list shows the fee as the row amount`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value =
                listOf(row("t", 500_000, type = TransactionType.TRANSFER, fee = 7_000))

            val state = open(ReportFilter.TransferFees).state.value

            assertEquals(listOf(7_000L), state.rows.map { it.amount })
            assertEquals(7_000L, state.total)
        }

    @Test
    fun `rows moved away leave an empty list with total zero`() =
        runTest(mainRule.dispatcher) {
            val a = row("a", 10_000)
            transactions.transactionsFlow.value = listOf(a)
            val vm = open(ReportFilter.ByCategory("cat-1"))
            assertEquals(10_000L, vm.state.value.total)

            transactions.transactionsFlow.value = listOf(a.copy(categoryId = "cat-2"))
            advanceUntilIdle()

            assertTrue(
                vm.state.value.rows
                    .isEmpty(),
            )
            assertEquals(0L, vm.state.value.total)
            assertFalse(vm.state.value.hasError)
        }

    @Test
    fun `storage error sets hasError`() =
        runTest(mainRule.dispatcher) {
            transactions.failObserve = StorageException(SQLiteException("disk"))

            val state = open(ReportFilter.Uncategorized).state.value

            assertTrue(state.hasError)
            assertFalse(state.isLoading)
        }

    @Test
    fun `retry after a load failure shows the data`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(row("a", 10_000))
            transactions.failObserve = StorageException(SQLiteException("disk"))
            val vm = open(ReportFilter.ByCategory("cat-1"))
            assertTrue(vm.state.value.hasError)

            transactions.failObserve = null
            vm.onIntent(ReportListIntent.RetryClicked)
            advanceUntilIdle()

            val state = vm.state.value
            assertFalse(state.hasError)
            assertFalse(state.isLoading)
            assertEquals(listOf("a"), state.rows.map { it.transaction.id })
        }

    @Test
    fun `row of an archived account does not open`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(row("archived", 10_000, account = B))
            val vm = open(ReportFilter.ByCategory("cat-1"))

            vm.effects.test {
                vm.onIntent(ReportListIntent.RowClicked("archived"))
                runCurrent()
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `openable row sends OpenEditor`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(row("live", 10_000))
            val vm = open(ReportFilter.ByCategory("cat-1"))

            vm.effects.test {
                vm.onIntent(ReportListIntent.RowClicked("live"))
                assertEquals(ReportListEffect.OpenEditor("live"), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a new day shows without Resumed`() =
        runTest(mainRule.dispatcher) {
            val vm = open(ReportFilter.AllSpending)

            clock.now = Instant.parse("2026-12-08T05:00:00Z")
            currentDay.refresh()
            advanceUntilIdle()

            assertEquals(LocalDate.of(2026, 12, 8), vm.state.value.today)
        }
}
