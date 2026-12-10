package io.github.toanhp123.finote.ui.networth

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class NetWorthViewModelTest : NetWorthViewModelTestBase() {
    @Test
    fun `shows the last 12 months by default`() =
        runTest(mainRule.dispatcher) {
            seed(30)
            val vm = viewModel()
            advanceUntilIdle()

            val state = vm.state.value
            assertFalse(state.isLoading)
            assertEquals(30, state.months.size)
            assertEquals(NetWorthRange.LAST_12, state.range)
            assertEquals(12, state.shownMonths.size)
            assertEquals(YearMonth.of(2026, 11), state.shownMonths.last().month)
            assertEquals(30L, state.latest?.total)
        }

    @Test
    fun `toggle hidden at 12 months or fewer`() =
        runTest(mainRule.dispatcher) {
            seed(12)
            val vm = viewModel()
            advanceUntilIdle()
            assertFalse(vm.state.value.isRangeToggleVisible)

            seed(13)
            advanceUntilIdle()
            assertTrue(vm.state.value.isRangeToggleVisible)
        }

    @Test
    fun `RangeSelected ALL shows every month`() =
        runTest(mainRule.dispatcher) {
            seed(30)
            val vm = viewModel()
            advanceUntilIdle()

            vm.onIntent(NetWorthIntent.RangeSelected(NetWorthRange.ALL))

            assertEquals(30, vm.state.value.shownMonths.size)
            vm.onIntent(NetWorthIntent.RangeSelected(NetWorthRange.LAST_12))
            assertEquals(12, vm.state.value.shownMonths.size)
        }

    @Test
    fun `resume after the month ends shows the new month carried with change 0`() =
        runTest(mainRule.dispatcher) {
            seed(2)
            val vm = viewModel()
            advanceUntilIdle()
            assertEquals(
                YearMonth.of(2026, 11),
                vm.state.value.latest
                    ?.month,
            )

            clock.now = Instant.parse("2026-12-01T05:00:00Z")
            vm.onIntent(NetWorthIntent.Resumed)
            advanceUntilIdle()

            val latest = vm.state.value.latest
            assertEquals(YearMonth.of(2026, 12), latest?.month)
            assertEquals(2L, latest?.total)
            assertEquals(0L, latest?.change)
        }

    @Test
    fun `storage error sets hasError`() =
        runTest(mainRule.dispatcher) {
            accounts.observeFailure = StorageException(IllegalStateException("disk"))
            val vm = viewModel()
            advanceUntilIdle()

            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `retry after a storage error shows the data`() =
        runTest(mainRule.dispatcher) {
            seed(3)
            accounts.observeFailure = StorageException(IllegalStateException("disk"))
            val vm = viewModel()
            advanceUntilIdle()
            assertTrue(vm.state.value.hasError)

            accounts.observeFailure = null
            vm.onIntent(NetWorthIntent.RetryClicked)
            advanceUntilIdle()

            val state = vm.state.value
            assertFalse(state.hasError)
            assertFalse(state.isLoading)
            assertEquals(3, state.months.size)
        }

    @Test
    fun `retry while storage still fails keeps the error state`() =
        runTest(mainRule.dispatcher) {
            seed(3)
            accounts.observeFailure = StorageException(IllegalStateException("disk"))
            val vm = viewModel()
            advanceUntilIdle()

            vm.onIntent(NetWorthIntent.RetryClicked)
            advanceUntilIdle()
            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)

            accounts.observeFailure = null
            vm.onIntent(NetWorthIntent.RetryClicked)
            advanceUntilIdle()
            assertFalse(vm.state.value.hasError)
            assertEquals(3, vm.state.value.months.size)
        }

    @Test
    fun `Back closes the screen`() =
        runTest(mainRule.dispatcher) {
            val vm = viewModel()
            vm.effects.test {
                vm.onIntent(NetWorthIntent.Back)
                assertEquals(NetWorthEffect.Close, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `toString hides amounts and months`() {
        val state =
            NetWorthState(isLoading = false, months = listOf(NetWorthMonth(YearMonth.of(2026, 11), 123_456_789, 5)))
        assertFalse(state.toString().contains("123456789"))
        assertFalse(state.toString().contains("2026"))
    }
}
