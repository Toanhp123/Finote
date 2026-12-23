package io.github.toanhp123.finote.ui.search

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.search.model.SearchTime
import io.github.toanhp123.finote.domain.search.usecase.ObserveSearchResultsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.testTag
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * The same-key rule: a reload failure of the filter on screen keeps its rows, a failure of a first or new filter is
 * the error state, and a Retry or a return to the screen loads again.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelLoadFailureTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-15T05:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    private val at = Instant.parse("2026-11-03T05:00:00Z").toEpochMilli()
    private val search = FlakySearchRepository()
    private val accounts = FakeAccountRepository().apply { stored[A] = testAccount(A) }
    private val categories = FakeCategoryRepository()
    private val tags = FakeTagRepository(listOf(testTag("tag-1", "Đà Lạt")))

    private fun disk() = StorageException(SQLiteException("disk"))

    private fun row(id: String): Transaction = tx(TransactionType.EXPENSE, 10_000, account = A, at = at).copy(id = id)

    // Opened from a tag, so the filter is not empty and the query runs at once.
    private fun TestScope.open(): SearchViewModel {
        val vm =
            SearchViewModel(
                tagId = "tag-1",
                observeResults = ObserveSearchResultsUseCase(search, categories, accounts, clock),
                observeTags = ObserveTagsUseCase(tags),
                observeCategories = ObserveCategoriesUseCase(categories),
                observeAccounts = ObserveAccountsUseCase(accounts),
                currentDay = CurrentDay(clock),
                isDebuggable = true,
            )
        advanceUntilIdle()
        return vm
    }

    private fun TestScope.openWithRows(vararg ids: String): SearchViewModel {
        search.rows = ids.map(::row)
        return open()
    }

    private fun TestScope.failReload() {
        search.failure = disk()
        search.notifyChanged()
        runCurrent()
    }

    private fun SearchViewModel.rowIds() =
        state.value.result
            ?.days
            .orEmpty()
            .flatMap { it.transactions }
            .map { it.id }

    @Test
    fun `retry after a load failure shows the data`() =
        runTest(mainRule.dispatcher) {
            search.failure = disk()
            val vm = open()
            assertTrue(vm.state.value.hasError)

            search.failure = null
            search.rows = listOf(row("r1"))
            vm.onIntent(SearchIntent.RetryClicked)
            runCurrent()

            assertEquals(listOf("r1"), vm.rowIds())
            assertFalse(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `reload failure of the filter on screen keeps the rows and sends one LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = openWithRows("r1")

            vm.effects.test {
                failReload()

                assertEquals(listOf("r1"), vm.rowIds())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(SearchEffect.LoadFailed, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `snackbar retry after LoadFailed subscribes again and shows fresh rows`() =
        runTest(mainRule.dispatcher) {
            val vm = openWithRows("r1")

            vm.effects.test {
                failReload()
                assertEquals(SearchEffect.LoadFailed, awaitItem())
                val subscriptions = search.subscriptions

                search.failure = null
                search.rows = listOf(row("r1"), row("r2"))
                vm.onIntent(SearchIntent.RetryClicked)
                runCurrent()

                assertTrue(search.subscriptions > subscriptions)
                assertEquals(listOf("r1", "r2"), vm.rowIds().sorted())
                assertFalse(vm.state.value.hasError)
            }
        }

    @Test
    fun `snackbar retry that fails again keeps the rows and sends LoadFailed`() =
        runTest(mainRule.dispatcher) {
            val vm = openWithRows("r1")

            vm.effects.test {
                failReload()
                assertEquals(SearchEffect.LoadFailed, awaitItem())

                vm.onIntent(SearchIntent.RetryClicked)
                runCurrent()

                assertEquals(listOf("r1"), vm.rowIds())
                assertFalse(vm.state.value.hasError)
                assertFalse(vm.state.value.isLoading)
                assertEquals(SearchEffect.LoadFailed, awaitItem())
            }
        }

    @Test
    fun `a failed query of another filter shows the error state, not the old rows`() =
        runTest(mainRule.dispatcher) {
            val vm = openWithRows("r1")

            vm.effects.test {
                search.failure = disk()
                vm.onIntent(SearchIntent.TimePicked(SearchTime.THIS_MONTH))
                runCurrent()

                assertTrue(vm.state.value.hasError)
                assertNull(vm.state.value.result)
                expectNoEvents()
            }
        }

    @Test
    fun `resume after LoadFailed subscribes again`() =
        runTest(mainRule.dispatcher) {
            val vm = openWithRows("r1")

            vm.effects.test {
                failReload()
                assertEquals(SearchEffect.LoadFailed, awaitItem())

                // A page over the screen cancelled the snackbar; the user comes back with no Retry pressed.
                search.failure = null
                search.rows = listOf(row("r1"), row("r2"))
                vm.onIntent(SearchIntent.Resumed)
                runCurrent()

                assertEquals(listOf("r1", "r2"), vm.rowIds().sorted())
                assertFalse(vm.state.value.hasError)
            }
        }

    @Test
    fun `resume without a failure does not subscribe again`() =
        runTest(mainRule.dispatcher) {
            val vm = openWithRows("r1")
            val subscriptions = search.subscriptions

            vm.onIntent(SearchIntent.Resumed)
            runCurrent()

            assertEquals(subscriptions, search.subscriptions)
        }
}
