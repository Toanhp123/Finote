package io.github.toanhp123.finote.ui.analysis

import androidx.lifecycle.SavedStateHandle
import io.github.toanhp123.finote.domain.account.model.MonthlyBalance
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.budget.FakeBudgetRepository
import io.github.toanhp123.finote.domain.budget.repository.BudgetRepository
import io.github.toanhp123.finote.domain.budget.usecase.EnsureBudgetMonthUseCase
import io.github.toanhp123.finote.domain.budget.usecase.ObserveBudgetMonthUseCase
import io.github.toanhp123.finote.domain.category.repository.CategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.networth.usecase.ObserveNetWorthUseCase
import io.github.toanhp123.finote.domain.report.usecase.ObserveHasTransactionsUseCase
import io.github.toanhp123.finote.domain.report.usecase.ObserveMonthReportUseCase
import io.github.toanhp123.finote.domain.report.usecase.ObserveMonthTrendUseCase
import io.github.toanhp123.finote.domain.report.usecase.ObserveReportInputUseCase
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertTrue
import org.junit.Rule
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/**
 * The setup the Reports ViewModel tests share: a clock the test moves, the fake repositories and a builder for
 * the ViewModel. A test of one concern extends it, so none grows past the class size limit.
 */
@OptIn(ExperimentalCoroutinesApi::class)
open class AnalysisViewModelTestBase {
    @get:Rule
    val mainRule = MainDispatcherRule()

    protected val november = YearMonth.of(2026, 11)
    protected val october = YearMonth.of(2026, 10)
    protected val clock = MutableClock(Instant.parse("2026-11-15T05:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    protected val currentDay = CurrentDay(clock)
    protected val transactions = FakeTransactionRepository()
    protected val accounts = FakeAccountRepository()
    protected val categories = FakeCategoryRepository()
    protected val budgets = FakeBudgetRepository()

    // What the trend reads. A test swaps it to fail or hold that block apart from the report.
    protected var trendSource: TransactionRepository = transactions

    // [reportCategories] is the list the month report reads; [listedCategories] the screen's own, apart from it.
    // [budgetSource] is what the budget reads: a test wraps [budgets] to hold or fail one month.
    protected fun viewModel(
        handle: SavedStateHandle = SavedStateHandle(),
        listedCategories: CategoryRepository = categories,
        netWorthAccounts: FakeAccountRepository = accounts,
        reportCategories: CategoryRepository = categories,
        hasTransactionsSource: TransactionRepository = transactions,
        budgetSource: BudgetRepository = budgets,
    ) = AnalysisViewModel(
        savedStateHandle = handle,
        observeMonthReport =
            ObserveMonthReportUseCase(
                ObserveReportInputUseCase(transactions, accounts, reportCategories, clock),
                clock,
            ),
        observeHasTransactions = ObserveHasTransactionsUseCase(hasTransactionsSource),
        observeCategories = ObserveCategoriesUseCase(listedCategories),
        observeNetWorth = ObserveNetWorthUseCase(netWorthAccounts),
        observeBudgetMonth =
            ObserveBudgetMonthUseCase(
                budgetSource,
                EnsureBudgetMonthUseCase(budgetSource, FakeTransactionRunner(), clock),
                ObserveReportInputUseCase(transactions, accounts, categories, clock),
                clock,
            ),
        observeMonthTrend =
            ObserveMonthTrendUseCase(ObserveReportInputUseCase(trendSource, accounts, categories, clock), clock),
        currentDay = currentDay,
        isDebuggable = true,
    )

    protected fun TestScope.open(
        handle: SavedStateHandle = SavedStateHandle(),
        listedCategories: CategoryRepository = categories,
        netWorthAccounts: FakeAccountRepository = accounts,
        reportCategories: CategoryRepository = categories,
        hasTransactionsSource: TransactionRepository = transactions,
        budgetSource: BudgetRepository = budgets,
    ) = viewModel(handle, listedCategories, netWorthAccounts, reportCategories, hasTransactionsSource, budgetSource)
        .also { advanceUntilIdle() }

    /** Moves the clock to [instant] and lets the screen follow. */
    protected fun TestScope.passTo(instant: String) {
        clock.now = Instant.parse(instant)
        currentDay.refresh()
        advanceUntilIdle()
    }

    /** Every state from now on, to check that a reload never takes the report off the screen. */
    protected fun TestScope.record(vm: AnalysisViewModel): List<AnalysisState> {
        val seen = mutableListOf<AnalysisState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect(seen::add) }
        return seen
    }

    protected fun List<AnalysisState>.assertReportStays() =
        assertTrue(all { !it.isLoading && !it.hasError && it.report != null })

    protected fun TestScope.resume(vm: AnalysisViewModel) {
        vm.onIntent(AnalysisIntent.Resumed)
        advanceUntilIdle()
    }

    protected fun expense(
        id: String,
        amount: Long,
        at: String,
        category: String? = null,
    ): Transaction =
        tx(TransactionType.EXPENSE, amount, at = Instant.parse(at).toEpochMilli())
            .copy(id = id, categoryId = category)

    protected fun closing(
        month: YearMonth,
        value: Long,
    ) = MonthlyBalance(
        accountId = "a",
        monthYear = month.toString(),
        openingBalance = 0,
        closingBalance = value,
        totalIncome = 0,
        totalExpense = 0,
        totalTransferIn = 0,
        totalTransferOut = 0,
    )

    /** One counted account with a closing row for October and November 2026. */
    protected fun seedNetWorth(repository: FakeAccountRepository = accounts) {
        repository.stored["a"] = testAccount(id = "a", initialBalance = 0)
        repository.setBalanceSnapshots(listOf(closing(october, 1_000_000), closing(november, 1_500_000)))
    }
}
