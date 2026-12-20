package io.github.toanhp123.finote.ui.networth

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.common.StorageException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.YearMonth

/** The same-key rule: a reload failure keeps the series on screen, a first or new-month failure is the error state. */
@OptIn(ExperimentalCoroutinesApi::class)
class NetWorthViewModelLoadFailureTest : NetWorthViewModelTestBase() {
    // A write changes the snapshots, so the running source emits again, and storage fails on that emission.
    private fun TestScope.failReload() {
        accounts.observeFailure = StorageException(SQLiteException("disk"))
        seed(4)
        advanceUntilIdle()
    }

    private fun TestScope.openWith3Months(): NetWorthViewModel {
        seed(3)
        return viewModel().also { advanceUntilIdle() }
    }

    @Test
    fun `reload failure with data keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = openWith3Months()

            vm.effects.test {
                failReload()

                assertEquals(3, vm.state.value.months.size)
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(NetWorthEffect.LoadFailed, awaitItem())
                // One failure, one snackbar.
                expectNoEvents()
            }
        }

    @Test
    fun `snackbar retry after LoadFailed shows fresh data`() =
        runTest(mainRule.dispatcher) {
            val vm = openWith3Months()

            vm.effects.test {
                failReload()
                assertEquals(NetWorthEffect.LoadFailed, awaitItem())

                accounts.observeFailure = null
                seed(5)
                vm.onIntent(NetWorthIntent.RetryClicked)
                // The data stays while the retry runs: no skeleton, no error state.
                assertFalse(vm.state.value.isLoading)
                assertFalse(vm.state.value.hasError)
                advanceUntilIdle()

                assertEquals(5, vm.state.value.months.size)
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `first-load failure shows the error state`() =
        runTest(mainRule.dispatcher) {
            seed(3)
            accounts.observeFailure = StorageException(SQLiteException("disk"))
            val vm = viewModel()

            vm.effects.test {
                advanceUntilIdle()

                assertTrue(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertTrue(
                    vm.state.value.months
                        .isEmpty(),
                )
                expectNoEvents()
            }
        }

    @Test
    fun `snackbar retry that fails again keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = openWith3Months()

            vm.effects.test {
                failReload()
                assertEquals(NetWorthEffect.LoadFailed, awaitItem())

                // Storage still fails: the retry subscribes again, the series on screen stays.
                vm.onIntent(NetWorthIntent.RetryClicked)
                advanceUntilIdle()

                assertEquals(3, vm.state.value.months.size)
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(NetWorthEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `resume after an unused LoadFailed restarts the load and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            val vm = openWith3Months()

            vm.effects.test {
                failReload()
                assertEquals(NetWorthEffect.LoadFailed, awaitItem())

                // A page opened over the screen cancelled the snackbar; the user comes back with no Retry pressed.
                accounts.observeFailure = null
                seed(5)
                vm.onIntent(NetWorthIntent.Resumed)
                advanceUntilIdle()

                assertEquals(5, vm.state.value.months.size)
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `resume restart that fails again keeps the data and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = openWith3Months()

            vm.effects.test {
                failReload()
                assertEquals(NetWorthEffect.LoadFailed, awaitItem())

                vm.onIntent(NetWorthIntent.Resumed)
                advanceUntilIdle()

                assertEquals(3, vm.state.value.months.size)
                assertFalse(vm.state.value.hasError)
                assertEquals(NetWorthEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `a new month after a kept-data failure shows that month, not the old series`() =
        runTest(mainRule.dispatcher) {
            val vm = openWith3Months()

            vm.effects.test {
                failReload()
                assertEquals(NetWorthEffect.LoadFailed, awaitItem())

                accounts.observeFailure = null
                clock.now = Instant.parse("2026-12-01T05:00:00Z")
                vm.onIntent(NetWorthIntent.Resumed)
                advanceUntilIdle()

                assertEquals(
                    YearMonth.of(2026, 12),
                    vm.state.value.latest
                        ?.month,
                )
                assertFalse(vm.state.value.hasError)
            }
        }

    @Test
    fun `failed load of a new month shows the error state, not the old series`() =
        runTest(mainRule.dispatcher) {
            val vm = openWith3Months()

            vm.effects.test {
                accounts.observeFailure = StorageException(SQLiteException("disk"))
                clock.now = Instant.parse("2026-12-01T05:00:00Z")
                vm.onIntent(NetWorthIntent.Resumed)
                advanceUntilIdle()

                assertTrue(vm.state.value.hasError)
                assertTrue(
                    vm.state.value.months
                        .isEmpty(),
                )
                expectNoEvents()
            }
        }
}
