package io.github.toanhp123.finote.ui.report

import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.budget.FakeBudgetRepository
import io.github.toanhp123.finote.domain.budget.repository.BudgetRepository
import io.github.toanhp123.finote.domain.budget.usecase.EnsureBudgetMonthUseCase
import io.github.toanhp123.finote.domain.budget.usecase.ObserveBudgetMonthUseCase
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.usecase.ObserveCategoryReportUseCase
import io.github.toanhp123.finote.domain.report.usecase.ObserveReportInputUseCase
import io.github.toanhp123.finote.domain.report.usecase.ObserveReportRowsUseCase
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import io.github.toanhp123.finote.ui.report.logic.toNavKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Rule
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** The setup the report list ViewModel tests share: fake stores, a movable clock and a ViewModel builder. */
@OptIn(ExperimentalCoroutinesApi::class)
open class ReportListViewModelTestBase {
    @get:Rule
    val mainRule = MainDispatcherRule()

    protected val november = YearMonth.of(2026, 11)
    protected val clock = MutableClock(Instant.parse("2026-12-07T05:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    protected val currentDay = CurrentDay(clock)
    protected val at = Instant.parse("2026-11-03T05:00:00Z").toEpochMilli()
    protected val transactions = FakeTransactionRepository()
    protected val accounts = FakeAccountRepository()
    protected val categories = FakeCategoryRepository()
    protected val budgets = FakeBudgetRepository()

    init {
        accounts.stored[A] = testAccount(A)
        accounts.stored[B] = testAccount(B).copy(isArchived = true)
        categories.stored["cat-1"] = testCategory("cat-1")
        categories.stored["cat-2"] = testCategory("cat-2", name = "Rent")
    }

    // [budgetSource] is what the budget reads: a test wraps [budgets] to hold or fail one month.
    protected fun TestScope.open(
        filter: ReportFilter,
        budgetSource: BudgetRepository = budgets,
    ): ReportListViewModel {
        val input = ObserveReportInputUseCase(transactions, accounts, categories, clock)
        val vm =
            ReportListViewModel(
                key = filter.toNavKey(november),
                observeRows = ObserveReportRowsUseCase(input),
                observeCategoryReport = ObserveCategoryReportUseCase(input, clock),
                observeBudgetMonth =
                    ObserveBudgetMonthUseCase(
                        budgetSource,
                        EnsureBudgetMonthUseCase(budgetSource, FakeTransactionRunner(), clock),
                        input,
                        clock,
                    ),
                observeAccounts = ObserveAccountsUseCase(accounts),
                observeCategories = ObserveCategoriesUseCase(categories),
                currentDay = currentDay,
                clock = clock,
                isDebuggable = true,
            )
        advanceUntilIdle()
        return vm
    }

    protected fun row(
        id: String,
        amount: Long,
        category: String? = "cat-1",
        type: TransactionType = TransactionType.EXPENSE,
        account: String = A,
        fee: Long = 0,
    ): Transaction =
        tx(type, amount, fee = fee, account = account, to = if (type == TransactionType.TRANSFER) B else null, at = at)
            .copy(id = id, categoryId = category)
}
