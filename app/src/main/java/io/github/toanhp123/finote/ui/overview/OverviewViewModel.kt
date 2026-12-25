package io.github.toanhp123.finote.ui.overview

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.budget.model.BudgetMonth
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.usecase.ObserveBudgetMonthUseCase
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import io.github.toanhp123.finote.domain.networth.usecase.ObserveNetWorthUseCase
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.usecase.ObserveHasTransactionsUseCase
import io.github.toanhp123.finote.domain.report.usecase.ObserveMonthReportUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.ObserveRecentTransactionsUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.format.netWorthCardOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class OverviewViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @Inject
    constructor(
        observeMonthReport: ObserveMonthReportUseCase,
        observeHasTransactions: ObserveHasTransactionsUseCase,
        observeCategories: ObserveCategoriesUseCase,
        observeNetWorth: ObserveNetWorthUseCase,
        observeBudgetMonth: ObserveBudgetMonthUseCase,
        private val observeRecent: ObserveRecentTransactionsUseCase,
        private val observeAccounts: ObserveAccountsUseCase,
        currentDay: CurrentDay,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<OverviewState, OverviewIntent, OverviewEffect>(
            OverviewState(
                month = YearMonth.from(currentDay.date.value),
                today = currentDay.date.value,
            ),
            isDebuggable,
        ) {
        // An attempt starts with each month subscription and each retry run, so the catches of one failure (the report
        // and the lists read the same storage) send one LoadFailed.
        private val retry = LoadRetry { sendEffect(OverviewEffect.LoadFailed) }

        // The latest budget answer. The hero pairs it with the report of the same month only; it is not a report input
        // that gates the screen, so a slow budget never holds the report back.
        private val budgetAnswer = MutableStateFlow<BudgetShown?>(null)

        // The day the report, budget, recent rows and net worth are keyed on. It follows CurrentDay, but only after the
        // state is ready for it, see followDay.
        private val day = MutableStateFlow(currentDay.date.value)

        init {
            // The report and the budget read the clock when they compute, so a new day emits again and resubscribes.
            val months = day.map(YearMonth::from)
            viewModelScope.launch { currentDay.date.collect(::followDay) }

            // A failed month becomes a null report for that month, so the next month retries. A reload of the month
            // already on screen keeps it instead (same-key rule).
            @OptIn(ExperimentalCoroutinesApi::class)
            val reports =
                months.flatMapLatest { month ->
                    retry.startAttempt()
                    observeMonthReport(month)
                        .map<MonthReport, Shown> { Shown(month, it) }
                        .catchStorage { if (isShown(month)) retry.loadFailed() else emit(Shown(month, null)) }
                }

            // A budget error is silent: Failed for a month with no answer yet, and the last Loaded stays for the
            // month already answered. shortcut: four transaction flows on Overview, merge with N8 (roadmap step 30)
            // shortcut: a budget error stops the budget flow until a day change or Retry; Resumed does
            // not restart it. Upgrade with N8, when the budget joins the shared flow.
            @OptIn(ExperimentalCoroutinesApi::class)
            val budgets =
                months.flatMapLatest { month ->
                    observeBudgetMonth(month)
                        .map { BudgetShown(month, budgetUiOf(it)) }
                        .catchStorage { if (!keepsLoaded(month)) emit(BudgetShown(month, BudgetUi.Failed)) }
                }

            // Apart from the report: a storage error here hides the card only, and a report error leaves it.
            @OptIn(ExperimentalCoroutinesApi::class)
            val netWorth =
                months
                    .distinctUntilChanged()
                    .flatMapLatest { observeNetWorth(it) }
            // Each Retry cancels the whole run, shared source included, and subscribes every cold source again.
            viewModelScope.launch {
                retry.collectRuns {
                    coroutineScope {
                        // One collector for both: a storage failure ends it with a null, which stays as the last value.
                        val hasTransactionsOrNull: Flow<Boolean?> =
                            observeHasTransactions()
                                .catchStorage<Boolean?> { emit(null) }
                                .shareIn(this, SharingStarted.Eagerly, replay = 1)
                        launch { showNetWorthCard(netWorth, hasTransactionsOrNull) }
                        launch { budgets.collect { budgetAnswer.value = it } }
                        val inputs =
                            combine(reports, hasTransactionsOrNull, observeCategories(), budgetAnswer, ::ReportInputs)
                        launch { showReport(inputs) }
                        // Silent blocks: a storage error empties the list, no effect. shortcut: such an error alone
                        // does not arm Retry. Recent recovers on a day change; accounts only on the next run restart.
                        launch { showRecent() }
                        launch { showAccounts() }
                    }
                }
            }
        }

        private suspend fun showNetWorthCard(
            netWorth: Flow<List<NetWorthMonth>>,
            hasTransactionsOrNull: Flow<Boolean?>,
        ) {
            // A null card is a failed has-transactions read.
            combine(netWorth, hasTransactionsOrNull) { series, hasRows -> hasRows?.let { netWorthCardOf(series, it) } }
                .catchStorage<NetWorthCardUi?> { emit(NetWorthCardUi.Hidden) }
                .collect { card ->
                    // With the month on screen (same-key rule) the card stays, as the report does.
                    if (card == null && isShown(state.value.month)) return@collect
                    setState { copy(netWorth = card ?: NetWorthCardUi.Hidden) }
                }
        }

        private suspend fun showReport(inputs: Flow<ReportInputs>) {
            inputs.catchStorage { failReport(YearMonth.from(day.value)) }.collect { input ->
                val (shown, hasRows, list) = input
                // A report of the month the clock just left can still arrive once; the new one follows.
                if (shown.month != YearMonth.from(day.value)) return@collect
                if (hasRows == null) return@collect failReport(shown.month)
                retry.resultCollected(shown)
                setState {
                    copy(
                        isLoading = false,
                        hasError = shown.report == null,
                        hasTransactions = hasRows,
                        report = shown.report,
                        categoriesById = list.associateBy { it.id },
                        // Moves only when the budget answered for this very month; until then the last hero stays.
                        hero = pairedHero(shown, input.budget) ?: hero,
                    )
                }
            }
        }

        // The day is the key, so a new day re-subscribes with the new end of day and a row dated for it appears.
        @OptIn(ExperimentalCoroutinesApi::class)
        private suspend fun showRecent() {
            day
                .flatMapLatest { date -> observeRecent(RECENT_LIMIT, date).catchStorage { emit(emptyList()) } }
                .collect { setState { copy(recent = it) } }
        }

        private suspend fun showAccounts() {
            observeAccounts().catchStorage<List<Account>?> { emit(null) }.collect { setState { copy(accounts = it) } }
        }

        override fun onIntent(intent: OverviewIntent) {
            effectOf(intent)?.let { return sendEffect(it) }
            when (intent) {
                OverviewIntent.Resumed -> {
                    retry.restartIfFailed()
                }

                OverviewIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                // Handled by effectOf above; listed so a new intent still fails to compile here.
                OverviewIntent.NetWorthClicked,
                OverviewIntent.SetBudgetClicked,
                OverviewIntent.BudgetLinkClicked,
                OverviewIntent.RecentViewAllClicked,
                is OverviewIntent.RecentClicked,
                is OverviewIntent.BucketClicked,
                -> {}
            }
        }

        // The intents that only ask the screen to go elsewhere; null for the ones that change state.
        private fun effectOf(intent: OverviewIntent): OverviewEffect? =
            when (intent) {
                OverviewIntent.NetWorthClicked -> {
                    OverviewEffect.OpenNetWorth
                }

                OverviewIntent.SetBudgetClicked -> {
                    OverviewEffect.OpenBudgetEditor
                }

                OverviewIntent.BudgetLinkClicked -> {
                    OverviewEffect.OpenBudgetTab
                }

                OverviewIntent.RecentViewAllClicked -> {
                    OverviewEffect.OpenTransactionsTab
                }

                is OverviewIntent.RecentClicked -> {
                    OverviewEffect.OpenTransaction(intent.id)
                }

                is OverviewIntent.BucketClicked -> {
                    OverviewEffect.OpenReport(state.value.month, intent.filter)
                }

                else -> {
                    null
                }
            }

        // Overview is always this month. A new one acts as a move: the state first, [day] last. The other order can
        // hang: a report that lands before the state is covered by the loading, and nothing clears it. A chain that
        // ended on a failure restarts, or the new month would never load.
        private fun followDay(date: LocalDate) {
            val now = YearMonth.from(date)
            if (now == state.value.month) {
                setState { copy(today = date) }
                day.value = date
                return
            }
            retry.restartAfter(state.value.hasError) {
                setState {
                    copy(month = now, today = date, isLoading = true, hasError = false, report = null, hero = null)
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

        /** The report of [month]; a null [report] is a failed month. */
        private data class Shown(
            val month: YearMonth,
            val report: MonthReport?,
        )

        /** The budget of [month] as the hero shows it. */
        private data class BudgetShown(
            val month: YearMonth,
            val ui: BudgetUi,
        )

        private data class ReportInputs(
            val shown: Shown,
            val hasRows: Boolean?,
            val categories: List<Category>,
            val budget: BudgetShown?,
        )

        // The hero of the report's own month, or null while the budget of that month has not answered or its report
        // failed: the last good hero of the month stays.
        private fun pairedHero(
            shown: Shown,
            budget: BudgetShown?,
        ): HeroUi? {
            val report = shown.report ?: return null
            return budget?.takeIf { it.month == shown.month }?.let { HeroUi(shown.month, report, it.ui) }
        }

        private fun keepsLoaded(month: YearMonth) =
            budgetAnswer.value?.let { it.month == month && it.ui is BudgetUi.Loaded } == true
    }

private const val RECENT_LIMIT = 3

private fun budgetUiOf(month: BudgetMonth) =
    BudgetUi.Loaded(month.total, month.categories.filter { it.state != BudgetState.NORMAL })
