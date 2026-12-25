package io.github.toanhp123.finote.ui.analysis

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.category.repository.CategoryRepository
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.common.StorageException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which month the page is on: month moves, the clock passing into a new month, and answers that arrive late. */
@OptIn(ExperimentalCoroutinesApi::class)
class AnalysisViewModelMonthTest : AnalysisViewModelTestBase() {
    private val september = november.minusMonths(2)
    private val december = november.plusMonths(1)
    private val disk = StorageException(SQLiteException("disk"))

    @Test
    fun `a new month loads after the category read failed on a page that follows`() =
        runTest(mainRule.dispatcher) {
            val listed = FakeCategoryRepository()
            listed.failObserve = disk
            val vm = open(listedCategories = listed)
            assertTrue(vm.state.value.hasError)

            listed.failObserve = null
            passTo("2026-12-02T05:00:00Z")

            assertEquals(december, vm.state.value.month)
            assertEquals(december, vm.state.value.currentMonth)
            assertEquals(
                december,
                vm.state.value.report
                    ?.month,
            )
            assertFalse(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `a new month loads after a failure that kept the data`() =
        runTest(mainRule.dispatcher) {
            val listed = FakeCategoryRepository()
            val vm = open(listedCategories = listed)

            vm.effects.test {
                listed.failObserve = disk
                listed.notifyChanged()
                advanceUntilIdle()
                assertEquals(AnalysisEffect.LoadFailed, awaitItem())

                listed.failObserve = null
                passTo("2026-12-02T05:00:00Z")

                assertEquals(december, vm.state.value.month)
                assertEquals(
                    december,
                    vm.state.value.report
                        ?.month,
                )
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `moving back to the current month follows the clock again`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()
            vm.onIntent(AnalysisIntent.NextMonth)
            advanceUntilIdle()

            passTo("2026-12-02T05:00:00Z")

            assertEquals(december, vm.state.value.month)
            assertEquals(
                december,
                vm.state.value.report
                    ?.month,
            )
        }

    @Test
    fun `quick taps forward stop at the current month`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            vm.onIntent(AnalysisIntent.PreviousMonth)
            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            repeat(3) { vm.onIntent(AnalysisIntent.NextMonth) }
            advanceUntilIdle()

            assertEquals(november, vm.state.value.month)
            assertEquals(
                november,
                vm.state.value.report
                    ?.month,
            )
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `back and forth at once still loads`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.onIntent(AnalysisIntent.PreviousMonth)
            vm.onIntent(AnalysisIntent.NextMonth)
            advanceUntilIdle()

            assertEquals(november, vm.state.value.month)
            assertEquals(
                november,
                vm.state.value.report
                    ?.month,
            )
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `two quick taps back go two months`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.onIntent(AnalysisIntent.PreviousMonth)
            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(september, vm.state.value.month)
            assertEquals(
                september,
                vm.state.value.report
                    ?.month,
            )
        }

    @Test
    fun `a late answer of the month just left is dropped`() =
        runTest(mainRule.dispatcher) {
            val gate = CompletableDeferred<Unit>()
            var isHeld = false
            val held =
                object : CategoryRepository by categories {
                    override fun observeCategories() =
                        categories.observeCategories().onStart { if (isHeld) gate.await() }
                }
            val listed = FakeCategoryRepository()
            val vm = open(reportCategories = held, listedCategories = listed)
            isHeld = true
            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            // The list changes while October is held: November's report pairs with it once more.
            listed.stored["cat-1"] = testCategory("cat-1")
            listed.notifyChanged()
            advanceUntilIdle()

            assertEquals(october, vm.state.value.month)
            assertTrue(vm.state.value.isLoading)

            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(vm.state.value.isLoading)
            assertEquals(
                october,
                vm.state.value.report
                    ?.month,
            )
            assertEquals(setOf("cat-1"), vm.state.value.categoriesById.keys)
        }
}
