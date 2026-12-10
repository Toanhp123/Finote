package io.github.toanhp123.finote.ui.settings.keywordrules

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.category.model.KeywordRule
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.FakeKeywordRuleRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.category.usecase.ObserveKeywordRulesUseCase
import io.github.toanhp123.finote.domain.category.usecase.SetSystemRuleActiveUseCase
import io.github.toanhp123.finote.domain.category.usecase.testRule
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

/** A first-load failure is the error state; a reload failure keeps the rules (same-key rule) and offers a Retry. */
@OptIn(ExperimentalCoroutinesApi::class)
class KeywordRulesViewModelLoadFailureTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.ofEpochMilli(5_000L), ZoneOffset.UTC)
    private val categories = FakeCategoryRepository().apply { stored["food"] = testCategory(id = "food") }
    private val rules = FakeKeywordRuleRepository(listOf(rule("u-1")))

    private fun rule(id: String): KeywordRule = testRule(id = id, keyword = "k-$id", categoryId = "food")

    private fun TestScope.open(): KeywordRulesViewModel {
        val vm =
            KeywordRulesViewModel(
                ObserveKeywordRulesUseCase(rules),
                ObserveCategoriesUseCase(categories),
                SetSystemRuleActiveUseCase(rules, clock),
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

    private fun KeywordRulesViewModel.userIds() =
        state.value.user
            .map { it.rule.id }

    @Test
    fun `load failure shows the error state`() =
        runTest(mainRule.dispatcher) {
            failStorage()
            val vm = open()

            vm.effects.test {
                assertTrue(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertTrue(vm.userIds().isEmpty())
                expectNoEvents()
            }
        }

    @Test
    fun `retry after a load failure shows the data`() =
        runTest(mainRule.dispatcher) {
            failStorage()
            val vm = open()

            categories.failObserve = null
            vm.onIntent(KeywordRulesIntent.RetryClicked)
            // The skeleton shows while the retry runs.
            assertTrue(vm.state.value.isLoading)
            assertFalse(vm.state.value.hasError)
            runCurrent()

            assertEquals(listOf("u-1"), vm.userIds())
            assertFalse(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `reload failure with data keeps the rules and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.effects.test {
                failReload()

                assertEquals(listOf("u-1"), vm.userIds())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(KeywordRulesEffect.LoadFailed, awaitItem())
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
                assertEquals(KeywordRulesEffect.LoadFailed, awaitItem())

                categories.failObserve = null
                rules.upsertUserRule(rule("u-2"))
                vm.onIntent(KeywordRulesIntent.RetryClicked)
                // The rules stay while the retry runs: no skeleton, no error state.
                assertFalse(vm.state.value.isLoading)
                assertFalse(vm.state.value.hasError)
                runCurrent()

                assertEquals(setOf("u-1", "u-2"), vm.userIds().toSet())
                assertFalse(vm.state.value.hasError)
            }
        }

    @Test
    fun `resume after an unused LoadFailed restarts the load and shows fresh data`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.effects.test {
                failReload()
                assertEquals(KeywordRulesEffect.LoadFailed, awaitItem())

                // A page over the screen cancelled the snackbar; the user pressed no Retry.
                categories.failObserve = null
                rules.upsertUserRule(rule("u-2"))
                vm.onIntent(KeywordRulesIntent.Resumed)
                runCurrent()

                assertEquals(setOf("u-1", "u-2"), vm.userIds().toSet())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
            }
        }
}
