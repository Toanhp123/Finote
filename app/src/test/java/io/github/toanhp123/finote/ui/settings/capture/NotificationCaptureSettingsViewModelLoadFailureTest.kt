package io.github.toanhp123.finote.ui.settings.capture

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.notification.model.RuleUpdateCheck
import io.github.toanhp123.finote.domain.notification.model.RuleUpdateResult
import io.github.toanhp123.finote.domain.notification.testRule
import io.github.toanhp123.finote.domain.notification.usecase.CheckRulesNowUseCase
import io.github.toanhp123.finote.domain.notification.usecase.DeleteAdKeywordUseCase
import io.github.toanhp123.finote.domain.notification.usecase.FakeNotificationCaptureRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeParserRuleRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeRuleUpdateScheduler
import io.github.toanhp123.finote.domain.notification.usecase.FakeRuleUpdateSettingsRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeSettleScheduler
import io.github.toanhp123.finote.domain.notification.usecase.FakeUserKeywordRepository
import io.github.toanhp123.finote.domain.notification.usecase.ObserveAdKeywordsUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveParserRulesUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveRuleCheckingUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveRuleUpdateStatusUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ReparseFailedLogsUseCase
import io.github.toanhp123.finote.domain.notification.usecase.SetRuleAutoUpdateUseCase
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

/** A first-load failure is the error state; a reload failure keeps the settings (same-key rule) and offers a Retry. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotificationCaptureSettingsViewModelLoadFailureTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val settings = FakeRuleUpdateSettingsRepository()
    private val rules = FakeParserRuleRepository()
    private val scheduler = FakeRuleUpdateScheduler()
    private val keywordRepo = FakeUserKeywordRepository()

    private fun rule(packageName: String) =
        testRule(id = packageName, packageName = packageName, bankName = packageName)

    private fun TestScope.open(): NotificationCaptureSettingsViewModel {
        val reparse =
            ReparseFailedLogsUseCase(FakeNotificationCaptureRepository(), mainRule.dispatcher, FakeSettleScheduler())
        val vm =
            NotificationCaptureSettingsViewModel(
                ObserveRuleUpdateStatusUseCase(settings),
                ObserveParserRulesUseCase(rules),
                ObserveRuleCheckingUseCase(scheduler),
                ObserveAdKeywordsUseCase(keywordRepo),
                CheckRulesNowUseCase(scheduler),
                SetRuleAutoUpdateUseCase(settings, scheduler),
                DeleteAdKeywordUseCase(keywordRepo, FakeTransactionRunner(), reparse),
                isDebuggable = true,
            )
        runCurrent()
        return vm
    }

    private fun failStorage() {
        rules.observeFailure = StorageException(IllegalStateException("disk"))
    }

    // The fake emits on a new value, so a changed list stands in for the storage notifying a change.
    private fun TestScope.failReload(vararg packages: String) {
        failStorage()
        rules.stored.value = packages.map(::rule)
        runCurrent()
    }

    private fun NotificationCaptureSettingsViewModel.banks() =
        state.value.banks
            .map { it.packageName }
            .sorted()

    @Test
    fun `load failure shows the error state`() =
        runTest(mainRule.dispatcher) {
            failStorage()
            val vm = open()

            vm.effects.test {
                assertTrue(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertTrue(vm.banks().isEmpty())
                expectNoEvents()
            }
        }

    @Test
    fun `retry after a load failure shows the data`() =
        runTest(mainRule.dispatcher) {
            rules.stored.value = listOf(rule("a"))
            failStorage()
            val vm = open()

            rules.observeFailure = null
            vm.onIntent(NotificationCaptureSettingsIntent.RetryClicked)
            // The skeleton shows while the retry runs.
            assertTrue(vm.state.value.isLoading)
            assertFalse(vm.state.value.hasError)
            runCurrent()

            assertEquals(listOf("a"), vm.banks())
            assertFalse(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `reload failure with data keeps the settings and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            rules.stored.value = listOf(rule("a"))
            val vm = open()

            vm.effects.test {
                failReload("a", "b")

                assertEquals(listOf("a"), vm.banks())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(NotificationCaptureSettingsEffect.LoadFailed, awaitItem())
                // One failure, one snackbar.
                expectNoEvents()
            }
        }

    @Test
    fun `snackbar retry after LoadFailed shows fresh data`() =
        runTest(mainRule.dispatcher) {
            rules.stored.value = listOf(rule("a"))
            val vm = open()

            vm.effects.test {
                failReload("a", "b")
                assertEquals(NotificationCaptureSettingsEffect.LoadFailed, awaitItem())

                rules.observeFailure = null
                vm.onIntent(NotificationCaptureSettingsIntent.RetryClicked)
                // The settings stay while the retry runs: no skeleton, no error state.
                assertFalse(vm.state.value.isLoading)
                assertFalse(vm.state.value.hasError)
                runCurrent()

                assertEquals(listOf("a", "b"), vm.banks())
                assertFalse(vm.state.value.hasError)
            }
        }

    @Test
    fun `resume after an unused LoadFailed restarts the load and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            rules.stored.value = listOf(rule("a"))
            val vm = open()

            vm.effects.test {
                failReload("a", "b")
                assertEquals(NotificationCaptureSettingsEffect.LoadFailed, awaitItem())

                // A page over the screen cancelled the snackbar; the user pressed no Retry.
                rules.observeFailure = null
                vm.onIntent(NotificationCaptureSettingsIntent.Resumed)
                runCurrent()

                assertEquals(listOf("a", "b"), vm.banks())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }

    @Test
    fun `the switch and the last check still update after a reload failure`() =
        runTest(mainRule.dispatcher) {
            rules.stored.value = listOf(rule("a"))
            val vm = open()
            val check = RuleUpdateCheck(checkedAt = 1_000L, result = RuleUpdateResult.UpToDate)

            vm.effects.test {
                failReload("a", "b")
                assertEquals(NotificationCaptureSettingsEffect.LoadFailed, awaitItem())

                // The status comes from preferences: the failed storage chain does not stop it.
                settings.setAutoUpdateEnabled(false)
                settings.lastCheck.value = check
                runCurrent()

                assertFalse(vm.state.value.isAutoUpdateEnabled)
                assertEquals(check, vm.state.value.lastCheck)
            }
        }

    @Test
    fun `the status shows on a first-load failure`() =
        runTest(mainRule.dispatcher) {
            settings.setAutoUpdateEnabled(false)
            failStorage()
            val vm = open()

            assertTrue(vm.state.value.hasError)
            assertTrue(vm.state.value.isStatusLoaded)
            assertFalse(vm.state.value.isAutoUpdateEnabled)
        }

    @Test
    fun `a failed keyword delete sends ActionFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.effects.test {
                keywordRepo.removeFailure = StorageException(IllegalStateException("disk"))
                vm.onIntent(NotificationCaptureSettingsIntent.AdKeywordDeleteClicked("k"))
                runCurrent()

                assertEquals(NotificationCaptureSettingsEffect.ActionFailed, awaitItem())
            }
        }

    @Test
    fun `a failing keyword list also shows the error state on the first load`() =
        runTest(mainRule.dispatcher) {
            keywordRepo.observeFailure = StorageException(IllegalStateException("disk"))
            val vm = open()

            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
        }
}
