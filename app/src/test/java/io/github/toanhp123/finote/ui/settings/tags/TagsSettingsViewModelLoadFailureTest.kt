package io.github.toanhp123.finote.ui.settings.tags

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.tag.usecase.ArchiveTagUseCase
import io.github.toanhp123.finote.domain.tag.usecase.DeleteTagUseCase
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.SaveTagUseCase
import io.github.toanhp123.finote.domain.tag.usecase.testTag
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

/** A first-load failure is the error state; a reload failure keeps the tags (same-key rule) and offers a Retry. */
@OptIn(ExperimentalCoroutinesApi::class)
class TagsSettingsViewModelLoadFailureTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.ofEpochMilli(5_000L), ZoneOffset.UTC)
    private val tags = FakeTagRepository(listOf(testTag(id = "a", name = "Anh")))

    private fun TestScope.open(): TagsSettingsViewModel {
        val tx = FakeTransactionRunner()
        val vm =
            TagsSettingsViewModel(
                ObserveTagsUseCase(tags),
                SaveTagUseCase(tags, tx, clock),
                ArchiveTagUseCase(tags, tx, clock),
                DeleteTagUseCase(tags, tx, clock),
                isDebuggable = true,
            )
        runCurrent()
        return vm
    }

    private fun failStorage() {
        tags.observeFailure = StorageException(IllegalStateException("disk"))
    }

    // A write notifies the fake's observers, so a tag added while it fails stands in for a failing reload.
    private suspend fun TestScope.failReload() {
        failStorage()
        tags.insert(testTag(id = "b", name = "Bay"))
        runCurrent()
    }

    private fun TagsSettingsViewModel.ids() =
        state.value.tags
            .map { it.id }
            .sorted()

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
            failStorage()
            val vm = open()

            tags.observeFailure = null
            vm.onIntent(TagsSettingsIntent.RetryClicked)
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
            val vm = open()

            vm.effects.test {
                failReload()

                assertEquals(listOf("a"), vm.ids())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(TagsSettingsEffect.LoadFailed, awaitItem())
                // One failure, one snackbar.
                expectNoEvents()
            }
        }

    @Test
    fun `snackbar retry after LoadFailed shows fresh data`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.effects.test {
                failReload()
                assertEquals(TagsSettingsEffect.LoadFailed, awaitItem())

                tags.observeFailure = null
                vm.onIntent(TagsSettingsIntent.RetryClicked)
                // The tags stay while the retry runs: no skeleton, no error state.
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
            val vm = open()

            vm.effects.test {
                failReload()
                assertEquals(TagsSettingsEffect.LoadFailed, awaitItem())

                // A page over the screen cancelled the snackbar; the user pressed no Retry.
                tags.observeFailure = null
                vm.onIntent(TagsSettingsIntent.Resumed)
                runCurrent()

                assertEquals(listOf("a", "b"), vm.ids())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }
}
