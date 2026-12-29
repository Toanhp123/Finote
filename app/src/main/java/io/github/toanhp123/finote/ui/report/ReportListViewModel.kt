package io.github.toanhp123.finote.ui.report

import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.usecase.ObserveBudgetMonthUseCase
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.ReportRows
import io.github.toanhp123.finote.domain.report.usecase.ObserveCategoryReportUseCase
import io.github.toanhp123.finote.domain.report.usecase.ObserveReportRowsUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.navigation.ReportList
import io.github.toanhp123.finote.ui.report.logic.byDay
import io.github.toanhp123.finote.ui.report.logic.toFilter
import io.github.toanhp123.finote.ui.report.logic.yearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.YearMonth

/** The live rows of one report slice. The list follows the database, so a row moved away leaves it at once. */
@HiltViewModel(assistedFactory = ReportListViewModel.Factory::class)
class ReportListViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @AssistedInject
    constructor(
        @Assisted key: ReportList,
        private val observeRows: ObserveReportRowsUseCase,
        private val observeCategoryReport: ObserveCategoryReportUseCase,
        private val observeBudgetMonth: ObserveBudgetMonthUseCase,
        observeAccounts: ObserveAccountsUseCase,
        observeCategories: ObserveCategoriesUseCase,
        currentDay: CurrentDay,
        private val clock: Clock,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<ReportListState, ReportListIntent, ReportListEffect>(
            ReportListState(month = key.yearMonth(), filter = key.toFilter(), today = currentDay.date.value),
            isDebuggable,
        ) {
        @AssistedFactory
        interface Factory {
            fun create(key: ReportList): ReportListViewModel
        }

        private val retry = LoadRetry { sendEffect(ReportListEffect.LoadFailed) }

        init {
            viewModelScope.launch { currentDay.date.collect { setState { copy(today = it) } } }
            viewModelScope.launch {
                // Each Retry restarts the whole chain, so a cold source that failed is subscribed again.
                retry.collectRuns {
                    combine(
                        observePage(state.value.month, state.value.filter),
                        observeAccounts(),
                        observeCategories(),
                    ) { page, accountList, categoryList ->
                        Triple(page, accountList, categoryList)
                    }.catchStorage {
                        // Ends this run only; the user's Retry starts the next. No message or cause is logged.
                        // The key is fixed, so a failure with the rows on screen is a reload failure (same-key rule).
                        if (isShown()) {
                            retry.loadFailed()
                        } else {
                            setState { copy(isLoading = false, hasError = true) }
                        }
                    }.collect { (page, accountList, categoryList) ->
                        val (rows, blocks) = page
                        setState {
                            copy(
                                isLoading = false,
                                hasError = false,
                                rows = rows.rows,
                                days = rows.rows.byDay(clock.zone),
                                total = rows.total,
                                category = blocks,
                                accountsById = accountList.associateBy(Account::id),
                                categoriesById = categoryList.associateBy { it.id },
                                // Same rule as the transaction list: an archived or ignored account is read-only.
                                openableAccountIds =
                                    accountList.filter(Account::isUsable).mapTo(mutableSetOf()) { it.id },
                            )
                        }
                    }
                }
            }
        }

        // The list's rows and, on a category page only, the blocks above them.
        private fun observePage(
            month: YearMonth,
            filter: ReportFilter,
        ): Flow<Pair<ReportRows, CategoryBlocks?>> {
            if (filter !is ReportFilter.ByCategory) return observeRows(month, filter).map { it to null }
            // shortcut: a category page adds a six-month read and the budget read to the tab under it, and its first
            // row waits for both; one shared read is debt N-67
            return combine(
                observeCategoryReport(month, filter.categoryId),
                observeBudget(month, filter.categoryId),
            ) { report, budget -> report.rows to CategoryBlocks(report.months, report.parts, budget) }
        }

        // A budget that cannot be read takes its bar away and never fails the list. After an answer too: an old
        // "spent of limit" must not stay under a newer total. The next resume loads it again.
        private fun observeBudget(
            month: YearMonth,
            categoryId: String,
        ): Flow<BudgetStatus?> =
            observeBudgetMonth(month)
                .map { budgets -> budgets.categories.firstOrNull { it.budget.categoryId == categoryId } }
                .catchStorage {
                    retry.failedSilently()
                    emit(null)
                }

        override fun onIntent(intent: ReportListIntent) {
            when (intent) {
                ReportListIntent.Resumed -> {
                    // A rebuild (rotation, locale, dark mode) cancelled the snackbar. The rows stay on screen.
                    retry.restartIfFailed()
                }

                ReportListIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                is ReportListIntent.ColumnSelected -> {
                    setState { copy(selectedMonth = intent.month) }
                }

                is ReportListIntent.RowClicked -> {
                    val isShown = state.value.rows.any { it.transaction.id == intent.id }
                    if (isShown) sendEffect(ReportListEffect.OpenDetail(intent.id))
                }
            }
        }

        // Rows of the list are on screen: not loading, not an error.
        private fun isShown() = with(state.value) { !isLoading && !hasError }
    }
