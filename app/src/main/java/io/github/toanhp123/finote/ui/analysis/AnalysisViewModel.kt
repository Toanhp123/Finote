package io.github.toanhp123.finote.ui.analysis

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.budget.usecase.ObserveBudgetMonthUseCase
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import io.github.toanhp123.finote.domain.networth.usecase.ObserveNetWorthUseCase
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.usecase.ObserveHasTransactionsUseCase
import io.github.toanhp123.finote.domain.report.usecase.ObserveMonthReportUseCase
import io.github.toanhp123.finote.domain.report.usecase.ObserveMonthTrendUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.format.netWorthCardOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class AnalysisViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        observeMonthReport: ObserveMonthReportUseCase,
        observeHasTransactions: ObserveHasTransactionsUseCase,
        observeCategories: ObserveCategoriesUseCase,
        observeNetWorth: ObserveNetWorthUseCase,
        observeBudgetMonth: ObserveBudgetMonthUseCase,
        private val observeMonthTrend: ObserveMonthTrendUseCase,
        private val currentDay: CurrentDay,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<AnalysisState, AnalysisIntent, AnalysisEffect>(
            AnalysisState(
                month = savedMonth(savedStateHandle, currentDay.date.value),
                currentMonth = YearMonth.from(currentDay.date.value),
                today = currentDay.date.value,
                section = savedSection(savedStateHandle),
            ),
            isDebuggable,
        ) {
        // An attempt starts with each month subscription and each retry run, so the catches of one failure (the report
        // and the category list read the same storage) send one LoadFailed.
        private val retry = LoadRetry { sendEffect(AnalysisEffect.LoadFailed) }

        /** A LoadFailed still holds; the screen drops the effect of one that no longer does. */
        val isFailureStanding = retry.isFailureStanding

        // The day the report, budget, trend and net worth are keyed on. It follows CurrentDay, but only after the
        // state is ready for it, see followDay.
        private val day = MutableStateFlow(currentDay.date.value)

        // Bumped after a move saved its month. Not the handle's own flow: a move and a move back before the collector
        // runs end on the value it saw last, so nothing would load and the page would stay loading.
        private val moves = MutableStateFlow(0)

        init {
            // Only a month the user picked is saved: without one the page follows the current month. The report, the
            // budget and the trend read the clock when they compute, so a new day emits again and resubscribes them.
            val months = combine(moves, day) { _, date -> savedMonth(savedStateHandle, date) }
            viewModelScope.launch { currentDay.date.collect(::followDay) }

            // A failed month becomes a null report for that month, so moving to another month retries. A reload
            // of the month already on screen keeps it instead (same-key rule).
            @OptIn(ExperimentalCoroutinesApi::class)
            val reports =
                months.flatMapLatest { month ->
                    retry.startAttempt()
                    observeMonthReport(month)
                        .map<MonthReport, Shown> { Shown(month, it) }
                        .catchStorage { if (isShown(month)) retry.loadFailed() else emit(Shown(month, null)) }
                }

            // A budget error is silent: no total for a month with no answer yet, and the last answer stays for the
            // month already answered. shortcut: four transaction flows on Reports, alive as long as the activity once
            // Reports was opened; one shared read is debt N-67
            @OptIn(ExperimentalCoroutinesApi::class)
            val budgets =
                months.flatMapLatest { month ->
                    observeBudgetMonth(month)
                        .map { MonthBudget(month, it.total) }
                        .catchStorage {
                            retry.failedSilently()
                            if (state.value.budget?.month != month) emit(MonthBudget(month, null))
                        }
                }

            // Apart from the report: it follows today, and a storage error here touches the card only.
            @OptIn(ExperimentalCoroutinesApi::class)
            val netWorth =
                day
                    .map(YearMonth::from)
                    .distinctUntilChanged()
                    .flatMapLatest { observeNetWorth(it) }
            // Each Retry cancels the whole run and subscribes every cold source again.
            viewModelScope.launch {
                retry.collectRuns {
                    coroutineScope {
                        launch { showReport(combine(reports, observeCategories(), ::Pair)) }
                        // Silent blocks: no effect on a storage error; the next resume loads them again.
                        launch { budgets.collect { setState { copy(budget = it) } } }
                        launch { showTrend(months) }
                        launch { showNetWorthCard(netWorth, observeHasTransactions()) }
                    }
                }
            }
        }

        private suspend fun showReport(inputs: Flow<Pair<Shown, List<Category>>>) {
            inputs
                .catchStorage { failReport(savedMonth(savedStateHandle, day.value)) }
                .collect { (shown, list) ->
                    // A report of the month the user just left can still arrive once; the new one follows.
                    if (shown.month != savedMonth(savedStateHandle, day.value)) return@collect
                    retry.resultCollected(shown)
                    setState {
                        copy(
                            isLoading = false,
                            hasError = shown.report == null,
                            report = shown.report,
                            categoriesById = list.associateBy { it.id },
                        )
                    }
                }
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        private suspend fun showTrend(months: Flow<YearMonth>) {
            months
                .flatMapLatest { month ->
                    observeMonthTrend(month).catchStorage {
                        retry.failedSilently()
                        // A new day or a reload that fails to read keeps the trend of this month: its last column.
                        val onScreen = state.value.trend?.lastOrNull()
                        if (onScreen?.month != month) emit(emptyList())
                    }
                }.collect { setState { copy(trend = it) } }
        }

        private suspend fun showNetWorthCard(
            netWorth: Flow<List<NetWorthMonth>>,
            hasTransactions: Flow<Boolean>,
        ) {
            // Caught on its own: the last answer stays and the series goes on. Null means it failed before any answer.
            val hasRows =
                hasTransactions
                    .map<Boolean, Boolean?> { it }
                    .catchStorage {
                        retry.failedSilently()
                        emit(null)
                    }.runningReduce { last, next -> next ?: last }
            combine(netWorth, hasRows) { series, rows ->
                // No answer on a reload: a card on screen had counted, so it stays and its total stays live.
                val known = rows ?: true.takeIf { state.value.netWorth is NetWorthCardUi.Shown }
                known?.let { netWorthCardOf(series, it) } ?: NetWorthCardUi.Hidden
            }
                // A failed series never leaves an old total on screen.
                .catchStorage {
                    retry.failedSilently()
                    emit(NetWorthCardUi.Hidden)
                }.collect { setState { copy(netWorth = it) } }
        }

        override fun onIntent(intent: AnalysisIntent) {
            when (intent) {
                AnalysisIntent.Resumed -> {
                    retry.restartIfFailed()
                }

                AnalysisIntent.PreviousMonth -> {
                    moveTo(savedMonth(savedStateHandle, day.value).minusMonths(1))
                }

                AnalysisIntent.NextMonth -> {
                    // The handle, not the state, is the truth: a quick second tap must not repeat the first move.
                    val saved = savedMonth(savedStateHandle, day.value)
                    if (saved < state.value.currentMonth) moveTo(saved.plusMonths(1))
                }

                is AnalysisIntent.SectionSelected -> {
                    savedStateHandle[SECTION_KEY] = intent.section.name
                    setState { copy(section = intent.section) }
                }

                AnalysisIntent.ToggleBuckets -> {
                    setState { copy(isBucketListExpanded = !isBucketListExpanded) }
                }

                AnalysisIntent.ToggleMerchants -> {
                    setState { copy(isMerchantListExpanded = !isMerchantListExpanded) }
                }

                AnalysisIntent.ToggleSources -> {
                    setState { copy(isSourceListExpanded = !isSourceListExpanded) }
                }

                is AnalysisIntent.ColumnSelected -> {
                    setState { copy(selectedMonth = intent.month) }
                }

                is AnalysisIntent.BucketClicked -> {
                    sendEffect(AnalysisEffect.OpenReport(state.value.month, intent.filter))
                }

                is AnalysisIntent.MerchantClicked -> {
                    val filter = ReportFilter.ByMerchant(intent.name)
                    sendEffect(AnalysisEffect.OpenReport(state.value.month, filter))
                }

                AnalysisIntent.NetWorthClicked -> {
                    sendEffect(AnalysisEffect.OpenNetWorth)
                }

                AnalysisIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }
            }
        }

        // The clock passing into a new month moves a page with no picked month, as a move does: the state first, the
        // day key last. A chain that ended on a failure restarts, or the new month would never load.
        private fun followDay(date: LocalDate) {
            val now = YearMonth.from(date)
            if (savedStateHandle.get<String>(MONTH_KEY) != null || now == state.value.month) {
                setState { copy(currentMonth = now, today = date) }
                day.value = date
                return
            }
            retry.restartAfter(state.value.hasError) {
                setState {
                    movedTo(now).copy(
                        isLoading = true,
                        hasError = false,
                        report = null,
                        trend = null,
                        currentMonth = now,
                        today = date,
                    )
                }
                day.value = date
            }
        }

        // Data of this month is on screen: not loading, not an error.
        private fun isShown(month: YearMonth) = with(state.value) { this.month == month && !isLoading && !hasError }

        // A reload of the month on screen keeps its data (same-key rule); any other failure is the error state.
        private fun failReport(month: YearMonth) = if (isShown(month)) retry.loadFailed() else showReportError()

        // Ends this run only; the user's Retry starts the next. No message or cause is logged: financial data.
        private fun showReportError() = setState { copy(isLoading = false, hasError = true, report = null) }

        // The header moves at once and the body loads, so it never names the old month over the new one's wait.
        private fun moveTo(month: YearMonth) =
            retry.restartAfter(state.value.hasError) {
                // Loading first: a report of the new month cannot slip in between and then be overwritten by loading.
                // Never the old month's columns next to the new month while its trend loads.
                setState { movedTo(month).copy(isLoading = true, trend = null) }
                // The current month is not a pick: the page follows the clock again.
                savedStateHandle[MONTH_KEY] = month.toString().takeIf { month != state.value.currentMonth }
                moves.update { it + 1 }
            }

        /** The report of [month]; a null [report] is a failed month. */
        private data class Shown(
            val month: YearMonth,
            val report: MonthReport?,
        )
    }

private const val MONTH_KEY = "month"
private const val SECTION_KEY = "section"

// Another month starts with its lists folded and no column picked; the section stays.
private fun AnalysisState.movedTo(month: YearMonth) =
    copy(
        month = month,
        isBucketListExpanded = false,
        isMerchantListExpanded = false,
        isSourceListExpanded = false,
        selectedMonth = null,
    )

// Written as "yyyy-MM" by moveTo; a missing or null value means the user picked no month.
private fun savedMonth(
    handle: SavedStateHandle,
    today: LocalDate,
): YearMonth = handle.get<String>(MONTH_KEY)?.let(YearMonth::parse) ?: YearMonth.from(today)

private fun savedSection(handle: SavedStateHandle) =
    handle.get<String>(SECTION_KEY)?.let(AnalysisSection::valueOf) ?: AnalysisSection.SPENDING
