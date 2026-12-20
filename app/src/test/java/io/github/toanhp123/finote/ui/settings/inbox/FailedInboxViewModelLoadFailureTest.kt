package io.github.toanhp123.finote.ui.settings.inbox

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.notification.model.FailedInboxItem
import io.github.toanhp123.finote.domain.notification.usecase.DeleteAdKeywordUseCase
import io.github.toanhp123.finote.domain.notification.usecase.DismissInboxItemUseCase
import io.github.toanhp123.finote.domain.notification.usecase.FakeFailedInboxRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeInboxMarkerRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeNotificationCaptureRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeParserRuleRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeSettleScheduler
import io.github.toanhp123.finote.domain.notification.usecase.FakeUserKeywordRepository
import io.github.toanhp123.finote.domain.notification.usecase.LearnAdKeywordUseCase
import io.github.toanhp123.finote.domain.notification.usecase.MarkInboxSeenUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveAdKeywordsUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveFailedInboxUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveParserRulesUseCase
import io.github.toanhp123.finote.domain.notification.usecase.PreviewAdKeywordUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ReparseFailedLogsUseCase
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
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** A first-load failure is the error state; a reload failure keeps the list (same-key rule) and offers a Retry. */
@OptIn(ExperimentalCoroutinesApi::class)
class FailedInboxViewModelLoadFailureTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val inbox = FakeFailedInboxRepository()
    private val keywordRepo = FakeUserKeywordRepository()

    private fun item(id: String) =
        FailedInboxItem(
            id = id,
            logIds = listOf(id),
            packageName = "com.test.bank",
            title = "title $id",
            content = "content $id",
            postTime = 1_000L,
            receivedAt = 1_000L,
            reason = "no_rule_matched",
            parsed = null,
            isHidden = false,
            isKeywordHidden = false,
        )

    private fun TestScope.open(): FailedInboxViewModel {
        val reparse =
            ReparseFailedLogsUseCase(FakeNotificationCaptureRepository(), mainRule.dispatcher, FakeSettleScheduler())
        val vm =
            FailedInboxViewModel(
                ObserveFailedInboxUseCase(inbox),
                ObserveParserRulesUseCase(FakeParserRuleRepository()),
                ObserveAdKeywordsUseCase(keywordRepo),
                MarkInboxSeenUseCase(FakeInboxMarkerRepository()),
                DismissInboxItemUseCase(inbox),
                DeleteAdKeywordUseCase(keywordRepo, FakeTransactionRunner(), reparse),
                PreviewAdKeywordUseCase(keywordRepo),
                LearnAdKeywordUseCase(
                    keywordRepo,
                    FakeTransactionRunner(),
                    Clock.fixed(Instant.parse("2026-11-23T00:00:00Z"), ZoneOffset.UTC),
                ),
                isDebuggable = true,
            )
        runCurrent()
        return vm
    }

    private fun failStorage() {
        inbox.observeFailure = StorageException(IllegalStateException("disk"))
    }

    // The fake emits on a new value, so a changed list stands in for the storage notifying a change.
    private fun TestScope.failReload(vararg ids: String) {
        failStorage()
        inbox.items.value = ids.map(::item)
        runCurrent()
    }

    private fun FailedInboxViewModel.ids() = state.value.items.map { it.id }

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
            inbox.items.value = listOf(item("a"))
            failStorage()
            val vm = open()

            inbox.observeFailure = null
            vm.onIntent(FailedInboxIntent.RetryClicked)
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
            inbox.items.value = listOf(item("a"))
            val vm = open()

            vm.effects.test {
                failReload("a", "b")

                assertEquals(listOf("a"), vm.ids())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(FailedInboxEffect.LoadFailed, awaitItem())
                // One failure, one snackbar.
                expectNoEvents()
            }
        }

    @Test
    fun `snackbar retry after LoadFailed shows fresh data`() =
        runTest(mainRule.dispatcher) {
            inbox.items.value = listOf(item("a"))
            val vm = open()

            vm.effects.test {
                failReload("a", "b")
                assertEquals(FailedInboxEffect.LoadFailed, awaitItem())

                inbox.observeFailure = null
                vm.onIntent(FailedInboxIntent.RetryClicked)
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
            inbox.items.value = listOf(item("a"))
            val vm = open()

            vm.effects.test {
                failReload("a", "b")
                assertEquals(FailedInboxEffect.LoadFailed, awaitItem())

                // A page over the screen cancelled the snackbar; the user pressed no Retry.
                inbox.observeFailure = null
                vm.onIntent(FailedInboxIntent.Resumed)
                runCurrent()

                assertEquals(listOf("a", "b"), vm.ids())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }
}
