package io.github.toanhp123.finote.ui.report

import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.report.usecase.ObserveReportRowsUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.navigation.ReportList
import io.github.toanhp123.finote.ui.report.logic.byDay
import io.github.toanhp123.finote.ui.report.logic.toFilter
import io.github.toanhp123.finote.ui.report.logic.yearMonth
import io.github.toanhp123.finote.ui.transactions.logic.isOpenable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/** The live rows of one report slice. The list follows the database, so a row moved away leaves it at once. */
@HiltViewModel(assistedFactory = ReportListViewModel.Factory::class)
class ReportListViewModel
    @AssistedInject
    constructor(
        @Assisted key: ReportList,
        observeRows: ObserveReportRowsUseCase,
        observeAccounts: ObserveAccountsUseCase,
        observeCategories: ObserveCategoriesUseCase,
        private val clock: Clock,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<ReportListState, ReportListIntent, ReportListEffect>(
            ReportListState(month = key.yearMonth(), filter = key.toFilter(), today = LocalDate.now(clock)),
            isDebuggable,
        ) {
        @AssistedFactory
        interface Factory {
            fun create(key: ReportList): ReportListViewModel
        }

        private val retry = MutableStateFlow(0)

        // Set with LoadFailed, so the snackbar's Retry can restart a chain that ended while the rows stayed on screen.
        private var needsRetry = false

        init {
            viewModelScope.launch {
                // Each Retry restarts the whole chain, so a cold source that failed is subscribed again.
                retry.collectLatest {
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
                            needsRetry = true
                            sendEffect(ReportListEffect.LoadFailed)
                        } else {
                            setState { copy(isLoading = false, hasError = true) }
                        }
                    }.collect { (rows, accountList, categoryList) ->
                        setState {
                            copy(
                                isLoading = false,
                                hasError = false,
                                rows = rows.rows,
                                today = LocalDate.now(clock),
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
                    // A rebuild (rotation, locale, dark mode) cancelled the snackbar, so a chain that ended on a
                    // kept-data failure would never restart: coming back restarts it. The rows stay on screen.
                    if (needsRetry) {
                        needsRetry = false
                        retry.update { it + 1 }
                    }
                }

                ReportListIntent.RetryClicked -> {
                    if (state.value.hasError || needsRetry) {
                        needsRetry = false
                        // Only an error screen shows the loading again. With rows on screen they stay, so a Retry that
                        // fails again is a reload failure (snackbar), not an error.
                        if (state.value.hasError) setState { copy(isLoading = true, hasError = false) }
                        retry.update { it + 1 }
                    }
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
