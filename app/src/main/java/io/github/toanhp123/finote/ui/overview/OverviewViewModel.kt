package io.github.toanhp123.finote.ui.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import io.github.toanhp123.finote.domain.networth.usecase.ObserveNetWorthUseCase
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.usecase.ObserveHasTransactionsUseCase
import io.github.toanhp123.finote.domain.report.usecase.ObserveMonthReportUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class OverviewViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        observeMonthReport: ObserveMonthReportUseCase,
        observeHasTransactions: ObserveHasTransactionsUseCase,
        observeCategories: ObserveCategoriesUseCase,
        observeNetWorth: ObserveNetWorthUseCase,
        private val clock: Clock,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<OverviewState, OverviewIntent, OverviewEffect>(
            OverviewState(month = savedMonth(savedStateHandle, clock), currentMonth = YearMonth.now(clock)),
            isDebuggable,
        ) {
        // The report reads its own "today" on subscribe, so a new value here resubscribes and moves the pace.
        private val today = MutableStateFlow(LocalDate.now(clock))

        private val retry = MutableStateFlow(0)

        // Set with LoadFailed, so the snackbar's Retry can restart a chain that ended while the data stayed on screen.
        private var needsRetry = false

        // One LoadFailed per attempt: an attempt starts with each month subscription and each retry run, so the catches
        // of one failure count once, and a later failure (a new day, a retry) can send again.
        private var attempt = 0
        private var failedAttempt = -1

        // The last month report collected: a categories change re-pairs it, which must not count as a fresh load.
        private var lastShown: Shown? = null

        init {
            // The month lives in the handle only, so it survives process death.
            val months = savedStateHandle.getStateFlow(MONTH_KEY, YearMonth.now(clock).toString()).map(YearMonth::parse)

            // A failed month becomes a null report for that month, so moving to another month retries. A reload
            // of the month already on screen keeps it instead (same-key rule).
            @OptIn(ExperimentalCoroutinesApi::class)
            val reports =
                combine(months.distinctUntilChanged(), today) { month, _ -> month }.flatMapLatest { month ->
                    attempt++
                    observeMonthReport(month)
                        .map<MonthReport, Shown> { Shown(month, it) }
                        .catchStorage { if (isShown(month)) loadFailed() else emit(Shown(month, null)) }
                }

            // Apart from the report: a storage error here hides the card only, and a report error leaves it.
            @OptIn(ExperimentalCoroutinesApi::class)
            val netWorth =
                today.map(YearMonth::from).distinctUntilChanged().flatMapLatest { observeNetWorth(it) }
            // Each Retry cancels the whole run, shared source included, and subscribes every cold source again.
            viewModelScope.launch {
                retry.collectLatest {
                    attempt++
                    coroutineScope {
                        // One collector for both: a storage failure ends it with a null, which stays as the last value.
                        val hasTransactionsOrNull: Flow<Boolean?> =
                            observeHasTransactions()
                                .catchStorage<Boolean?> { emit(null) }
                                .shareIn(this, SharingStarted.Eagerly, replay = 1)
                        launch { showNetWorthCard(netWorth, hasTransactionsOrNull) }
                        launch { showReport(combine(reports, hasTransactionsOrNull, observeCategories(), ::Triple)) }
                    }
                }
            }
        }

        private suspend fun showNetWorthCard(
            netWorth: Flow<List<NetWorthMonth>>,
            hasTransactionsOrNull: Flow<Boolean?>,
        ) {
            // A null card is a failed has-transactions read.
            combine(netWorth, hasTransactionsOrNull) { series, hasRows -> hasRows?.let { cardOf(series, it) } }
                .catchStorage<NetWorthCardUi?> { emit(NetWorthCardUi.Hidden) }
                .collect { card ->
                    // With the month on screen (same-key rule) the card stays, as the report does.
                    if (card == null && isShown(state.value.month)) return@collect
                    setState { copy(netWorth = card ?: NetWorthCardUi.Hidden) }
                }
        }

        private suspend fun showReport(inputs: Flow<Triple<Shown, Boolean?, List<Category>>>) {
            inputs.catchStorage { failReport(savedMonth(savedStateHandle, clock)) }.collect { (shown, hasRows, list) ->
                // A report of the month the user just left can still arrive once; the new one follows.
                if (shown.month != savedMonth(savedStateHandle, clock)) return@collect
                if (hasRows == null) return@collect failReport(shown.month)
                if (shown !== lastShown) {
                    lastShown = shown
                    needsRetry = false
                }
                setState {
                    copy(
                        isLoading = false,
                        hasError = shown.report == null,
                        month = shown.month,
                        currentMonth = YearMonth.now(clock),
                        hasTransactions = hasRows,
                        report = shown.report,
                        categoriesById = list.associateBy { it.id },
                    )
                }
            }
        }

        override fun onIntent(intent: OverviewIntent) {
            when (intent) {
                OverviewIntent.Resumed -> {
                    today.value = LocalDate.now(clock)
                    setState { copy(currentMonth = YearMonth.now(clock)) }
                    // A page opened over the screen cancelled the snackbar, so a chain that ended on a kept-data
                    // failure would never restart: coming back restarts it.
                    if (needsRetry) {
                        needsRetry = false
                        retry.update { it + 1 }
                    }
                }

                OverviewIntent.PreviousMonth -> {
                    moveTo(savedMonth(savedStateHandle, clock).minusMonths(1))
                }

                OverviewIntent.NextMonth -> {
                    // The handle, not the state, is the truth: a quick second tap must not repeat the first move.
                    val saved = savedMonth(savedStateHandle, clock)
                    if (saved < state.value.currentMonth) moveTo(saved.plusMonths(1))
                }

                OverviewIntent.ToggleBuckets -> {
                    setState { copy(isBucketListExpanded = !isBucketListExpanded) }
                }

                OverviewIntent.RetryClicked -> {
                    if (state.value.hasError || needsRetry) {
                        needsRetry = false
                        // Only an error screen shows the loading again. With data on screen the data stays, so a
                        // Retry that fails again is a reload failure of the same month (snackbar), not an error.
                        if (state.value.hasError) setState { copy(isLoading = true, hasError = false) }
                        retry.update { it + 1 }
                    }
                }

                OverviewIntent.NetWorthClicked -> {
                    sendEffect(OverviewEffect.OpenNetWorth)
                }

                is OverviewIntent.BucketClicked -> {
                    sendEffect(OverviewEffect.OpenReport(state.value.month, intent.filter))
                }

                is OverviewIntent.MerchantClicked -> {
                    sendEffect(OverviewEffect.OpenReport(state.value.month, ReportFilter.ByMerchant(intent.name)))
                }
            }
        }

        // Data of this month is on screen: not loading, not an error.
        private fun isShown(month: YearMonth) = with(state.value) { this.month == month && !isLoading && !hasError }

        private fun loadFailed() {
            needsRetry = true
            // One failure can reach several catches (the report and the lists read the same storage): one snackbar.
            if (failedAttempt == attempt) return
            failedAttempt = attempt
            sendEffect(OverviewEffect.LoadFailed)
        }

        // A reload of the month on screen keeps its data (same-key rule); any other failure is the error state.
        private fun failReport(month: YearMonth) = if (isShown(month)) loadFailed() else showReportError()

        // Ends this run only; the user's Retry starts the next. No message or cause is logged: financial data.
        private fun showReportError() = setState { copy(isLoading = false, hasError = true, report = null) }

        // The header moves at once and the body loads, so it never names the old month over the new one's wait.
        private fun moveTo(month: YearMonth) {
            // A chain that ended (a kept-data failure or a failed first load) would never load this month.
            val isChainEnded = needsRetry || state.value.hasError
            // Loading first: a report of the new month cannot slip in between and then be overwritten by loading.
            setState { copy(month = month, isLoading = true) }
            savedStateHandle[MONTH_KEY] = month.toString()
            if (isChainEnded) {
                needsRetry = false
                retry.update { it + 1 }
            }
        }

        /** The report of [month]; a null [report] is a failed month. */
        private data class Shown(
            val month: YearMonth,
            val report: MonthReport?,
        )
    }

private const val MONTH_KEY = "month"

// A fresh install (no row, total 0) shows nothing, as before; any other counted total is worth a card.
private fun cardOf(
    series: List<NetWorthMonth>,
    hasTransactions: Boolean,
): NetWorthCardUi {
    val latest = series.lastOrNull()
    return if (latest == null || (!hasTransactions && latest.total == 0L)) {
        NetWorthCardUi.Hidden
    } else {
        NetWorthCardUi.Shown(latest.total, latest.change)
    }
}

// Written as "yyyy-MM" by moveTo; a missing key means the first start.
private fun savedMonth(
    handle: SavedStateHandle,
    clock: Clock,
): YearMonth = handle.get<String>(MONTH_KEY)?.let(YearMonth::parse) ?: YearMonth.now(clock)
