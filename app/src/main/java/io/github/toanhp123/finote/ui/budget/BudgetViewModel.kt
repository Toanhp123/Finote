package io.github.toanhp123.finote.ui.budget

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.budget.model.BudgetMonth
import io.github.toanhp123.finote.domain.budget.usecase.DeleteBudgetUseCase
import io.github.toanhp123.finote.domain.budget.usecase.ObserveBudgetAndBillsUseCase
import io.github.toanhp123.finote.domain.budget.usecase.ObserveBudgetMonthUseCase
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.navigation.EditBudget
import io.github.toanhp123.finote.ui.navigation.ReportList
import io.github.toanhp123.finote.ui.navigation.ReportListKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class BudgetViewModel
    @Suppress("LongParameterList") // why: Hilt wires one use case per thing the screen reads or does.
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val observeBudgetMonth: ObserveBudgetMonthUseCase,
        observeCategories: ObserveCategoriesUseCase,
        private val deleteBudget: DeleteBudgetUseCase,
        private val observeBudgetAndBills: ObserveBudgetAndBillsUseCase,
        private val currentDay: CurrentDay,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<BudgetState, BudgetIntent, BudgetEffect>(
            BudgetState(
                month = savedMonth(savedStateHandle, currentDay.date.value),
                currentMonth = YearMonth.from(currentDay.date.value),
                today = currentDay.date.value,
            ),
            isDebuggable,
        ) {
        // An attempt starts with each month subscription and each retry run, so the two catches of one failure (the
        // month reads the category list too) send one LoadFailed.
        private val retry = LoadRetry { sendEffect(BudgetEffect.LoadFailed) }

        init {
            // The month lives in the handle only, so it survives process death.
            val months =
                savedStateHandle
                    .getStateFlow(MONTH_KEY, YearMonth.from(currentDay.date.value).toString())
                    .map(YearMonth::parse)
            viewModelScope.launch {
                currentDay.date.collect {
                    val current = YearMonth.from(it)
                    // Add goes at once: the reload for the new day can fail, and then nothing else turns it off.
                    setState {
                        copy(
                            currentMonth = current,
                            today = it,
                            isAddEnabled = isAddEnabled && month == current,
                        )
                    }
                }
            }

            // A failed month becomes a null result for that month, so moving to another month retries. A reload
            // of the month already on screen keeps it instead (same-key rule).
            // The use cases copy the current month forward on subscribe, so a new day resubscribes it.
            @OptIn(ExperimentalCoroutinesApi::class)
            val budgets =
                combine(months.distinctUntilChanged(), currentDay.date, ::Pair).flatMapLatest { (month, day) ->
                    retry.startAttempt()
                    observeShown(month, day)
                }
            viewModelScope.launch {
                // Each Retry restarts the whole chain, so a cold source that failed is subscribed again.
                retry.collectRuns {
                    showBudgets(combine(budgets, observeCategories(), ::Pair))
                }
            }
        }

        private suspend fun showBudgets(inputs: Flow<Pair<Shown, List<Category>>>) {
            inputs
                .catchStorage {
                    // Ends this run only; the user's Retry starts the next. No cause is logged.
                    if (isShown(savedMonth(savedStateHandle, currentDay.date.value))) {
                        failReload()
                    } else {
                        setState { copy(isLoading = false, hasError = true, total = null, rows = emptyList()) }
                    }
                }.collect { (shown, categoryList) ->
                    // A result of the month the user just left can still arrive once; the new one follows.
                    if (shown.month != savedMonth(savedStateHandle, currentDay.date.value)) return@collect
                    retry.resultCollected(shown)
                    setState { shownState(shown, categoryList) }
                }
        }

        // The current month comes with its bills from one read of the ledger; another month has no bills. A failed
        // bills read only takes the per-day line away, and a return to the screen reads again.
        private fun observeShown(
            month: YearMonth,
            day: LocalDate,
        ): Flow<Shown> {
            val isCurrent = month == YearMonth.from(day)
            val answers =
                if (isCurrent) {
                    observeBudgetAndBills(day).map { answer ->
                        if (answer.recurring == null) retry.failedSilently()
                        Shown(month, answer.budget, answer.recurring?.dues?.takeIf { answer.budget != null })
                    }
                } else {
                    observeBudgetMonth(month).map { Shown(month, it) }
                }
            return answers
                .transform { if (it.result == null && isShown(month)) failReload() else emit(it) }
                .catchStorage {
                    // The one read failed, so the bills of the current month are unknown too.
                    if (isCurrent) retry.failedSilently()
                    if (isShown(month)) failReload() else emit(Shown(month, null))
                }
        }

        // The rows stay, but the budget on screen is old now, so the per-day line goes.
        private fun failReload() {
            retry.loadFailed()
            setState { copy(dues = null) }
        }

        // Data of this month is on screen: not loading, not an error.
        private fun isShown(month: YearMonth) = with(state.value) { this.month == month && !isLoading && !hasError }

        private fun BudgetState.shownState(
            shown: Shown,
            categoryList: List<Category>,
        ): BudgetState {
            val result = shown.result
            val byId = categoryList.associateBy { it.id }
            // A budget whose category is gone has nothing to name it, so it is left out.
            val rows =
                result?.categories.orEmpty().mapNotNull { status ->
                    byId[status.budget.categoryId]?.let { BudgetRowUi(status, it) }
                }
            val day = currentDay.date.value
            val current = YearMonth.from(day)
            return copy(
                isLoading = false,
                hasError = result == null,
                month = shown.month,
                currentMonth = current,
                today = day,
                total = result?.total,
                rows = rows,
                // The same result can come again with a failure standing (a categories change).
                dues = shown.dues.takeUnless { retry.isFailureStanding.value },
                isAddEnabled = shown.month == current && result != null && hasRoomToAdd(result, categoryList),
            )
        }

        override fun onIntent(intent: BudgetIntent) {
            when (intent) {
                BudgetIntent.Resumed -> {
                    retry.restartIfFailed()
                }

                BudgetIntent.PreviousMonth -> {
                    moveTo(savedMonth(savedStateHandle, currentDay.date.value).minusMonths(1))
                }

                BudgetIntent.NextMonth -> {
                    // The handle, not the state, is the truth: a quick second tap must not repeat the first move.
                    val saved = savedMonth(savedStateHandle, currentDay.date.value)
                    if (saved < state.value.currentMonth) moveTo(saved.plusMonths(1))
                }

                BudgetIntent.TotalClicked -> {
                    openReport(ReportList(state.value.month.toString(), ReportListKind.ALL_SPENDING))
                }

                is BudgetIntent.RowClicked -> {
                    openReport(ReportList(state.value.month.toString(), ReportListKind.CATEGORY, intent.categoryId))
                }

                is BudgetIntent.EditClicked -> {
                    sendEffect(BudgetEffect.OpenEditor(EditBudget(intent.budgetId)))
                }

                is BudgetIntent.DeleteClicked -> {
                    setState { copy(deletingId = intent.budgetId) }
                }

                BudgetIntent.DeleteConfirmed -> {
                    delete()
                }

                BudgetIntent.DeleteDismissed -> {
                    setState { copy(deletingId = null) }
                }

                BudgetIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                BudgetIntent.AddClicked -> {
                    sendEffect(BudgetEffect.OpenEditor(EditBudget()))
                }
            }
        }

        // A refusal means the row is gone or its month has passed: the list already shows that, so nothing is said.
        private fun delete() {
            val id = state.value.deletingId ?: return
            setState { copy(deletingId = null) }
            launchCatching(onStorageError = { sendEffect(BudgetEffect.DeleteFailed) }) { deleteBudget(id) }
        }

        private fun openReport(key: ReportList) = sendEffect(BudgetEffect.OpenReport(key))

        // The header moves at once and the body loads, so it never names the old month over the new one's wait.
        private fun moveTo(month: YearMonth) =
            retry.restartAfter(state.value.hasError) {
                // Loading first: a result of the new month cannot slip in between and then be overwritten by loading.
                setState { copy(month = month, isLoading = true, isAddEnabled = false) }
                savedStateHandle[MONTH_KEY] = month.toString()
            }

        /** The budgets of [month] and, for the current one, its bills; a null [result] is a failed month. */
        private data class Shown(
            val month: YearMonth,
            val result: BudgetMonth?,
            val dues: MonthDues? = null,
        )
    }

private const val MONTH_KEY = "month"

// Written as "yyyy-MM" by moveTo; a missing key means the first start.
private fun savedMonth(
    handle: SavedStateHandle,
    today: LocalDate,
): YearMonth = handle.get<String>(MONTH_KEY)?.let(YearMonth::parse) ?: YearMonth.from(today)

// The total, or a shown top-level expense category that has no budget yet.
private fun hasRoomToAdd(
    month: BudgetMonth,
    categories: List<Category>,
): Boolean {
    val budgeted = month.categories.mapNotNull { it.budget.categoryId }.toSet()
    return month.total == null ||
        categories.any {
            it.parentId == null && it.type == CategoryType.EXPENSE && !it.isHidden && it.id !in budgeted
        }
}
