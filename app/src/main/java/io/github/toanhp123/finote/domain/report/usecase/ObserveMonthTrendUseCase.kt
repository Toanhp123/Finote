package io.github.toanhp123.finote.domain.report.usecase

import io.github.toanhp123.finote.domain.budget.service.BudgetReports
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** Six months ending at [month], oldest first. Leading months with no rows are dropped; inner ones stay. */
class ObserveMonthTrendUseCase
    @Inject
    constructor(
        private val input: ObserveReportInputUseCase,
        private val clock: Clock,
    ) {
        operator fun invoke(month: YearMonth): Flow<List<TrendColumn>> {
            val from = month.minusMonths(5)
            return input(from, month).map {
                BudgetReports
                    .between(it, from, month, LocalDate.now(clock))
                    .values
                    .map { report -> TrendColumn(report.month, report.income, report.expense, report.hasRows) }
                    .dropWhile { column -> !column.hasRows }
            }
        }
    }
