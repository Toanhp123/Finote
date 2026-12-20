package io.github.toanhp123.finote.domain.search.usecase

import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.category.repository.CategoryRepository
import io.github.toanhp123.finote.domain.report.model.IncomeExpense
import io.github.toanhp123.finote.domain.report.service.ReportCalculator
import io.github.toanhp123.finote.domain.search.model.SearchCriteria
import io.github.toanhp123.finote.domain.search.model.SearchFilter
import io.github.toanhp123.finote.domain.search.model.SearchResult
import io.github.toanhp123.finote.domain.search.model.SearchTime
import io.github.toanhp123.finote.domain.search.repository.SearchRepository
import io.github.toanhp123.finote.domain.search.service.SearchText
import io.github.toanhp123.finote.domain.transaction.model.groupByDay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

class ObserveSearchResultsUseCase
    @Inject
    constructor(
        private val repository: SearchRepository,
        private val categories: CategoryRepository,
        private val accounts: AccountRepository,
        private val clock: Clock,
    ) {
        /**
         * Rows that match [filter], by local day in the clock's zone. An empty filter gives an empty result and
         * no query.
         * With no account chosen, rows of an ignored account are left out, as in the list and the report.
         */
        @OptIn(ExperimentalCoroutinesApi::class)
        operator fun invoke(filter: SearchFilter): Flow<SearchResult> {
            if (filter.isEmpty) return flowOf(SearchResult(emptyList(), IncomeExpense(0, 0)))
            val ids = observeCategoryIds(filter.categoryId)
            val rows = ids.flatMapLatest { repository.observeSearch(criteria(filter, it)) }
            val visible =
                if (filter.accountId == null) {
                    // Only the ignored-id set matters, so a balance write does not rebuild the result.
                    val ignoredIds =
                        accounts.observeAccounts().map { all -> all.filter { it.isIgnored }.map { it.id }.toSet() }
                    rows.combine(ignoredIds.distinctUntilChanged()) { list, ignored ->
                        list.filter { it.accountId !in ignored }
                    }
                } else {
                    rows
                }
            return visible.map { list ->
                SearchResult(
                    groupByDay(list, clock.zone, filter.accountId),
                    ReportCalculator.totals(list, filter.accountId),
                )
            }
        }

        /** A parent matches its own rows and those of every live child, hidden ones included. */
        private fun observeCategoryIds(id: String?): Flow<Set<String>> =
            if (id == null) {
                flowOf(emptySet())
            } else {
                categories
                    .observeCategories()
                    .map { all -> all.filter { it.parentId == id }.mapTo(mutableSetOf(id)) { it.id } as Set<String> }
                    .distinctUntilChanged()
            }

        private fun criteria(
            filter: SearchFilter,
            categoryIds: Set<String>,
        ): SearchCriteria {
            val expression = SearchText.matchExpression(filter.text)
            // shortcut: date bounds are read when the criteria are built, so a screen open past midnight keeps old
            // bounds until a filter changes; recompute on a day tick if users report it.
            val today = LocalDate.now(clock)
            val month = today.withDayOfMonth(1)
            val (start, end) =
                when (filter.time) {
                    SearchTime.ALL -> null to null
                    SearchTime.THIS_MONTH -> month to month.plusMonths(1)
                    SearchTime.LAST_MONTH -> month.minusMonths(1) to month
                    SearchTime.THIS_YEAR -> today.withDayOfYear(1).let { it to it.plusYears(1) }
                }
            return SearchCriteria(
                matchExpression = expression,
                // The amount only widens a text match.
                amount = expression?.let { SearchText.amountOf(filter.text) },
                startInclusive = start?.atStartOfDay(clock.zone)?.toInstant()?.toEpochMilli(),
                endExclusive = end?.atStartOfDay(clock.zone)?.toInstant()?.toEpochMilli(),
                accountId = filter.accountId,
                categoryIds = categoryIds,
                tagIds = filter.tagIds,
            )
        }
    }
