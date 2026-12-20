package io.github.toanhp123.finote.ui.settings.logs

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.notification.testLog
import io.github.toanhp123.finote.domain.notification.usecase.FakeNotificationCaptureRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeParserRuleRepository
import io.github.toanhp123.finote.domain.notification.usecase.ObserveNotificationLogsUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveParserRulesUseCase
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A first-load failure is the error state; a reload failure keeps the list (same-key rule) and offers a Retry. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotificationLogsViewModelLoadFailureTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val captureRepo = FakeNotificationCaptureRepository()

    private fun TestScope.open(): NotificationLogsViewModel {
        val vm =
            NotificationLogsViewModel(
                ObserveNotificationLogsUseCase(captureRepo),
                ObserveParserRulesUseCase(FakeParserRuleRepository()),
                isDebuggable = true,
            )
        runCurrent()
        return vm
    }

    private fun failStorage() {
        captureRepo.observeFailure = StorageException(IllegalStateException("disk"))
    }

    // The fake emits on a new value, so a changed list stands in for the storage notifying a change.
    private fun TestScope.failReload(vararg ids: String) {
        failStorage()
        captureRepo.recentLogs.value = ids.map { testLog(id = it) }
        runCurrent()
    }

    private fun NotificationLogsViewModel.ids() = state.value.logs.map { it.id }

    @Test
    fun `load failure shows the error state`() =
        runTest(mainRule.dispatcher) {
            failStorage()
            val vm = open()

            vm.effects.test {
                assertTrue(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertTrue(vm.ids().isEmpty())
                expectNoEvents()
            }
        }

    @Test
    fun `retry after a load failure shows the data`() =
        runTest(mainRule.dispatcher) {
            captureRepo.recentLogs.value = listOf(testLog(id = "a"))
            failStorage()
            val vm = open()

            captureRepo.observeFailure = null
            vm.onIntent(NotificationLogsIntent.RetryClicked)
            // The skeleton shows while the retry runs.
            assertTrue(vm.state.value.isLoading)
            assertFalse(vm.state.value.hasError)
            runCurrent()

            assertEquals(listOf("a"), vm.ids())
            assertFalse(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `reload failure with data keeps the list and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            captureRepo.recentLogs.value = listOf(testLog(id = "a"))
            val vm = open()

            vm.effects.test {
                failReload("a", "b")

                assertEquals(listOf("a"), vm.ids())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(NotificationLogsEffect.LoadFailed, awaitItem())
                // One failure, one snackbar.
                expectNoEvents()
            }
        }

    @Test
    fun `snackbar retry after LoadFailed shows fresh data`() =
        runTest(mainRule.dispatcher) {
            captureRepo.recentLogs.value = listOf(testLog(id = "a"))
            val vm = open()

            vm.effects.test {
                failReload("a", "b")
                assertEquals(NotificationLogsEffect.LoadFailed, awaitItem())

                captureRepo.observeFailure = null
                vm.onIntent(NotificationLogsIntent.RetryClicked)
                // The list stays while the retry runs: no skeleton, no error state.
                assertFalse(vm.state.value.isLoading)
                assertFalse(vm.state.value.hasError)
                runCurrent()

                assertEquals(listOf("a", "b"), vm.ids())
                assertFalse(vm.state.value.hasError)
            }
        }

    @Test
    fun `resume after an unused LoadFailed restarts the load and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            captureRepo.recentLogs.value = listOf(testLog(id = "a"))
            val vm = open()

            vm.effects.test {
                failReload("a", "b")
                assertEquals(NotificationLogsEffect.LoadFailed, awaitItem())

                // A page over the screen cancelled the snackbar; the user pressed no Retry.
                captureRepo.observeFailure = null
                vm.onIntent(NotificationLogsIntent.Resumed)
                runCurrent()

                assertEquals(listOf("a", "b"), vm.ids())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }
}
