package io.github.toanhp123.finote.domain.budget.usecase

import io.github.toanhp123.finote.domain.budget.model.BudgetAndBills
import io.github.toanhp123.finote.domain.budget.repository.BudgetRepository
import io.github.toanhp123.finote.domain.budget.service.BudgetReports
import io.github.toanhp123.finote.domain.category.repository.CategoryRepository
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.service.monthDuesReadFrom
import io.github.toanhp123.finote.domain.recurring.service.recurringMonth
import io.github.toanhp123.finote.domain.recurring.usecase.startMillis
import io.github.toanhp123.finote.domain.report.model.ReportInput
import io.github.toanhp123.finote.domain.report.service.ignoredIds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/**
 * The budget of the month of a day and the bills still due in it. Both come from one read of the rows, accounts,
 * periods and plans, so a payment never counts twice or not at all. Do not split them into flows of their own.
 */
class ObserveBudgetAndBillsUseCase
    @Inject
    constructor(
        private val budgets: BudgetRepository,
        private val ensure: EnsureBudgetMonthUseCase,
        private val recurring: RecurringRepository,
        private val categories: CategoryRepository,
        private val clock: Clock,
    ) {
        /**
         * Copies the budgets forward to the month of [today] first. A storage failure of the budget side or of the
         * plans makes that half null and leaves the other; a failure of the rows, accounts or periods ends the flow.
         */
        @OptIn(ExperimentalCoroutinesApi::class)
        operator fun invoke(today: LocalDate): Flow<BudgetAndBills> {
            val month = YearMonth.from(today)
            // The first month of the budgets, this one at the latest; null when the budgets cannot be read.
            return flow {
                ensure(month)
                emitAll(budgets.observeFirstSetUp().map { minOf(it ?: month, month) })
            }.orNullOnStorageError()
                .distinctUntilChanged()
                .flatMapLatest { first -> observeFrom(first, today) }
        }

        private fun observeFrom(
            first: YearMonth?,
            today: LocalDate,
        ): Flow<BudgetAndBills> {
            val month = YearMonth.from(today)
            val from = listOfNotNull(first?.atDay(1), monthDuesReadFrom(today)).min()
            return combine(
                // shortcut: loads every month since the first budget, revisit with N8 (step 30)
                if (first == null) flowOf(null) else budgets.observeUpTo(month).orNullOnStorageError(),
                categories.observeCategories().orNullOnStorageError(),
                recurring.observeLedger(from.startMillis(clock.zone)),
            ) { rows, categoryList, ledger ->
                BudgetAndBills(
                    budget =
                        if (first == null || rows == null || categoryList == null) {
                            null
                        } else {
                            val input =
                                ReportInput(ledger.rows, ledger.accounts.ignoredIds(), categoryList, clock.zone)
                            BudgetReports.monthOf(month, first, rows, input, today)
                        },
                    recurring =
                        ledger.plans?.let { plans ->
                            val accountById = ledger.accounts.associateBy { it.id }
                            recurringMonth(plans, ledger, accountById, today, clock.zone)
                        },
                )
            }
        }
    }

// Null is the last value of a flow that failed: the other half of the combine goes on.
private fun <T> Flow<T>.orNullOnStorageError(): Flow<T?> =
    map<T, T?> { it }.catch { if (it is StorageException) emit(null) else throw it }
