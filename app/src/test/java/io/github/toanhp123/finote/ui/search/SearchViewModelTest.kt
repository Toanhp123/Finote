package io.github.toanhp123.finote.ui.search

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.adjustment
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.search.model.SearchCriteria
import io.github.toanhp123.finote.domain.search.model.SearchTime
import io.github.toanhp123.finote.domain.search.repository.SearchRepository
import io.github.toanhp123.finote.domain.search.service.SearchText
import io.github.toanhp123.finote.domain.search.usecase.FakeSearchRepository
import io.github.toanhp123.finote.domain.search.usecase.ObserveSearchResultsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.testTag
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-15T05:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    private val currentDay = CurrentDay(clock)
    private val at = Instant.parse("2026-11-03T05:00:00Z").toEpochMilli()
    private val search = FakeSearchRepository()
    private val accounts = FakeAccountRepository()
    private val categories = FakeCategoryRepository()
    private val tags = FakeTagRepository(listOf(testTag("tag-1", "Đà Lạt")))

    init {
        accounts.stored[A] = testAccount(A)
        accounts.stored[B] = testAccount(B).copy(isArchived = true)
    }

    private fun TestScope.open(
        tagId: String? = null,
        repository: SearchRepository = search,
    ): SearchViewModel {
        val vm =
            SearchViewModel(
                tagId = tagId,
                observeResults = ObserveSearchResultsUseCase(repository, categories, accounts, clock),
                observeTags = ObserveTagsUseCase(tags),
                observeCategories = ObserveCategoriesUseCase(categories),
                observeAccounts = ObserveAccountsUseCase(accounts),
                currentDay = currentDay,
                isDebuggable = true,
            )
        advanceUntilIdle()
        return vm
    }

    private fun row(
        id: String,
        account: String = A,
        type: TransactionType = TransactionType.EXPENSE,
    ): Transaction = tx(type, 10_000, account = account, at = at).copy(id = id)

    @Test
    fun `typing waits 150 ms before searching`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.onIntent(SearchIntent.TextChanged("pho"))
            advanceTimeBy(149)
            runCurrent()
            assertTrue(search.criteria.isEmpty())
            assertEquals("pho", vm.state.value.filter.text)

            advanceTimeBy(1)
            runCurrent()
            assertEquals(1, search.criteria.size)
        }

    @Test
    fun `a chip change searches at once`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.onIntent(SearchIntent.ChipClicked(SearchPicker.TIME))
            assertEquals(SearchPicker.TIME, vm.state.value.picker)
            vm.onIntent(SearchIntent.TimePicked(SearchTime.THIS_MONTH))
            runCurrent()

            assertNull(vm.state.value.picker)
            assertEquals(1, search.criteria.size)
            assertEquals(SearchTime.THIS_MONTH, vm.state.value.filter.time)
        }

    @Test
    fun `a chip change during the typing delay applies the typed text at once`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.onIntent(SearchIntent.TextChanged("pho"))
            advanceTimeBy(100)
            vm.onIntent(SearchIntent.TimePicked(SearchTime.THIS_MONTH))
            runCurrent()

            val last = search.criteria.last()
            assertEquals(SearchText.matchExpression("pho"), last.matchExpression)
            // THIS_MONTH: 1 November 2026, 00:00 in Asia/Ho_Chi_Minh.
            assertEquals(Instant.parse("2026-10-31T17:00:00Z").toEpochMilli(), last.startInclusive)
            val queries = search.criteria.size

            advanceTimeBy(200)
            runCurrent()
            assertEquals(queries, search.criteria.size)
        }

    @Test
    fun `opened from a tag starts with that tag selected`() =
        runTest(mainRule.dispatcher) {
            val vm = open(tagId = "tag-1")

            assertEquals(setOf("tag-1"), vm.state.value.filter.tagIds)
            assertEquals(setOf("tag-1"), search.criteria.single().tagIds)
            assertFalse(vm.state.value.isLoading)
        }

    @Test
    fun `clearing the account picker returns to all accounts`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            vm.onIntent(SearchIntent.TextChanged("pho"))
            advanceTimeBy(150)
            runCurrent()
            vm.onIntent(SearchIntent.AccountPicked(A))
            runCurrent()
            assertEquals(A, search.criteria.last().accountId)

            vm.onIntent(SearchIntent.ChipClicked(SearchPicker.ACCOUNT))
            vm.onIntent(SearchIntent.PickerCleared)
            runCurrent()

            assertNull(vm.state.value.filter.accountId)
            assertNull(vm.state.value.picker)
            assertNull(search.criteria.last().accountId)
        }

    @Test
    fun `opening with no tag searches nothing and is not loading`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            assertTrue(search.criteria.isEmpty())
            assertFalse(vm.state.value.isLoading)
            assertTrue(vm.state.value.filter.isEmpty)
        }

    @Test
    fun `clearing the text applies at once`() =
        runTest(mainRule.dispatcher) {
            val vm = open(tagId = "tag-1")
            vm.onIntent(SearchIntent.TextChanged("pho"))
            advanceTimeBy(150)
            runCurrent()
            val queries = search.criteria.size

            vm.onIntent(SearchIntent.TextChanged(""))
            runCurrent()

            assertEquals(queries + 1, search.criteria.size)
            assertNull(search.criteria.last().matchExpression)
        }

    @Test
    fun `punctuation-only text with no filter shows the hint state`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.onIntent(SearchIntent.TextChanged("!!!"))
            advanceTimeBy(150)
            runCurrent()

            assertTrue(vm.state.value.filter.isEmpty)
            assertFalse(vm.state.value.isLoading)
            assertTrue(search.criteria.isEmpty())
        }

    @Test
    fun `a storage error sets hasError`() =
        runTest(mainRule.dispatcher) {
            val failing =
                object : SearchRepository {
                    override fun observeSearch(criteria: SearchCriteria): Flow<List<Transaction>> =
                        flow { throw StorageException(SQLiteException("disk")) }
                }

            val vm = open(tagId = "tag-1", repository = failing)

            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
            assertNull(vm.state.value.result)
        }

    @Test
    fun `a row on an archived account sends OpenDetail`() =
        runTest(mainRule.dispatcher) {
            search.rows.value = listOf(row("archived", account = B))
            val vm = open(tagId = "tag-1")

            vm.effects.test {
                vm.onIntent(SearchIntent.RowClicked("archived"))
                assertEquals(SearchEffect.OpenDetail("archived"), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `an adjustment row sends OpenDetail`() =
        runTest(mainRule.dispatcher) {
            search.rows.value = listOf(adjustment(AdjustmentDirection.IN, 5_000, at = at).copy(id = "adj"))
            val vm = open(tagId = "tag-1")

            vm.effects.test {
                vm.onIntent(SearchIntent.RowClicked("adj"))
                assertEquals(SearchEffect.OpenDetail("adj"), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `an openable row sends OpenDetail`() =
        runTest(mainRule.dispatcher) {
            search.rows.value = listOf(row("live"))
            val vm = open(tagId = "tag-1")

            vm.effects.test {
                vm.onIntent(SearchIntent.RowClicked("live"))
                assertEquals(SearchEffect.OpenDetail("live"), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `state toString hides the query`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            vm.onIntent(SearchIntent.TextChanged("pho"))

            assertFalse(
                vm.state.value
                    .toString()
                    .contains("pho"),
            )
            assertEquals("SearchState", vm.state.value.toString())
        }

    @Test
    fun `a new day shows without Resumed`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            vm.onIntent(SearchIntent.TimePicked(SearchTime.THIS_MONTH))
            advanceUntilIdle()

            clock.now = Instant.parse("2026-12-01T05:00:00Z")
            currentDay.refresh()
            advanceUntilIdle()

            assertEquals(LocalDate.of(2026, 12, 1), vm.state.value.today)
            val december =
                LocalDate
                    .of(2026, 12, 1)
                    .atStartOfDay(clock.zone)
                    .toInstant()
                    .toEpochMilli()
            assertEquals(december, search.criteria.last().startInclusive)
        }
}
