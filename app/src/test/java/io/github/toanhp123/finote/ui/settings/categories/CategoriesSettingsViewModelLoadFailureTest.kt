package io.github.toanhp123.finote.ui.settings.categories

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.category.usecase.ReorderCategoriesUseCase
import io.github.toanhp123.finote.domain.category.usecase.SetCategoryHiddenUseCase
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.StorageException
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
class CategoriesSettingsViewModelLoadFailureTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.ofEpochMilli(5_000L), ZoneOffset.UTC)
    private val categories = FakeCategoryRepository()

    private fun TestScope.open(vararg ids: String): CategoriesSettingsViewModel {
        ids.forEach { categories.stored[it] = testCategory(id = it) }
        val vm =
            CategoriesSettingsViewModel(
                ObserveCategoriesUseCase(categories),
                SetCategoryHiddenUseCase(categories, FakeTransactionRunner(), clock),
                ReorderCategoriesUseCase(categories, FakeTransactionRunner(), clock),
                isDebuggable = true,
            )
        runCurrent()
        return vm
    }

    private fun failStorage() {
        categories.failObserve = StorageException(IllegalStateException("disk"))
    }

    private fun TestScope.failReload() {
        failStorage()
        categories.notifyChanged()
        runCurrent()
    }

    private fun CategoriesSettingsViewModel.shownIds() =
        state.value.tree.shown
            .map { it.category.id }

    @Test
    fun `load failure shows the error state`() =
        runTest(mainRule.dispatcher) {
            failStorage()
            val vm = open("food")

            vm.effects.test {
                assertTrue(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertTrue(vm.shownIds().isEmpty())
                expectNoEvents()
            }
        }

    @Test
    fun `retry after a load failure shows the data`() =
        runTest(mainRule.dispatcher) {
            failStorage()
            val vm = open("food")

            categories.failObserve = null
            vm.onIntent(CategoriesSettingsIntent.RetryClicked)
            // The skeleton shows while the retry runs.
            assertTrue(vm.state.value.isLoading)
            assertFalse(vm.state.value.hasError)
            runCurrent()

            assertEquals(listOf("food"), vm.shownIds())
            assertFalse(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `reload failure with data keeps the list and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = open("food")

            vm.effects.test {
                failReload()

                assertEquals(listOf("food"), vm.shownIds())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(CategoriesSettingsEffect.LoadFailed, awaitItem())
                // One failure, one snackbar.
                expectNoEvents()
            }
        }

    @Test
    fun `snackbar retry after LoadFailed shows fresh data`() =
        runTest(mainRule.dispatcher) {
            val vm = open("food")

            vm.effects.test {
                failReload()
                assertEquals(CategoriesSettingsEffect.LoadFailed, awaitItem())

                categories.failObserve = null
                categories.stored["rent"] = testCategory(id = "rent")
                vm.onIntent(CategoriesSettingsIntent.RetryClicked)
                // The list stays while the retry runs: no skeleton, no error state.
                assertFalse(vm.state.value.isLoading)
                assertFalse(vm.state.value.hasError)
                runCurrent()

                assertEquals(setOf("food", "rent"), vm.shownIds().toSet())
                assertFalse(vm.state.value.hasError)
            }
        }

    @Test
    fun `resume after an unused LoadFailed restarts the load and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            val vm = open("food")

            vm.effects.test {
                failReload()
                assertEquals(CategoriesSettingsEffect.LoadFailed, awaitItem())

                // A page over the screen cancelled the snackbar; the user pressed no Retry.
                categories.failObserve = null
                categories.stored["rent"] = testCategory(id = "rent")
                vm.onIntent(CategoriesSettingsIntent.Resumed)
                runCurrent()

                assertEquals(setOf("food", "rent"), vm.shownIds().toSet())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }
}
