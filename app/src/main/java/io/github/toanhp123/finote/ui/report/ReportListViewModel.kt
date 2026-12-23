package io.github.toanhp123.finote.ui.report

import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.report.usecase.ObserveReportRowsUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.navigation.ReportList
import io.github.toanhp123.finote.ui.report.logic.byDay
import io.github.toanhp123.finote.ui.report.logic.toFilter
import io.github.toanhp123.finote.ui.report.logic.yearMonth
import io.github.toanhp123.finote.ui.transactions.logic.isOpenable
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.Clock

/** The live rows of one report slice. The list follows the database, so a row moved away leaves it at once. */
@HiltViewModel(assistedFactory = ReportListViewModel.Factory::class)
class ReportListViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @AssistedInject
    constructor(
        @Assisted key: ReportList,
        observeRows: ObserveReportRowsUseCase,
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
                        observeRows(state.value.month, state.value.filter),
                        observeAccounts(),
                        observeCategories(),
                    ) { rows, accountList, categoryList ->
                        Triple(rows, accountList, categoryList)
                    }.catchStorage {
                        // Ends this run only; the user's Retry starts the next. No message or cause is logged.
                        // The key is fixed, so a failure with the rows on screen is a reload failure (same-key rule).
                        if (isShown()) {
                            retry.loadFailed()
                        } else {
                            setState { copy(isLoading = false, hasError = true) }
                        }
                    }.collect { (rows, accountList, categoryList) ->
                        setState {
                            copy(
                                isLoading = false,
                                hasError = false,
                                rows = rows.rows,
                                days = rows.rows.byDay(clock.zone),
                                total = rows.total,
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

        override fun onIntent(intent: ReportListIntent) {
            when (intent) {
                ReportListIntent.Resumed -> {
                    // A rebuild (rotation, locale, dark mode) cancelled the snackbar. The rows stay on screen.
                    retry.restartIfFailed()
                }

                ReportListIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                is ReportListIntent.RowClicked -> {
                    val current = state.value
                    val row = current.rows.firstOrNull { it.transaction.id == intent.id }
                    if (row != null && row.transaction.isOpenable(current.openableAccountIds)) {
                        sendEffect(ReportListEffect.OpenEditor(intent.id))
                    }
                }
            }
        }

        // Rows of the list are on screen: not loading, not an error.
        private fun isShown() = with(state.value) { !isLoading && !hasError }
    }
