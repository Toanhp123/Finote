package io.github.toanhp123.finote.domain.budget.service

import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetMonth
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportInput
import io.github.toanhp123.finote.domain.report.service.ReportCalculator
import java.time.LocalDate
import java.time.YearMonth

/** The month reports `BudgetMath.statuses` reads: the same numbers as Overview, one per month. */
object BudgetReports {
    fun between(
        input: ReportInput,
        from: YearMonth,
        to: YearMonth,
        today: LocalDate,
    ): Map<YearMonth, MonthReport> =
        generateSequence(from) { it.plusMonths(1) }
            .takeWhile { it <= to }
            .associateWith { ReportCalculator.monthReport(input, it, today) }

    /**
     * The budgets of [month] with their status, from [rows] of the budget table and the ledger of [input], both
     * reaching back to [from]. Order: over first (no percent counts as over), then percent, spent, the category order.
     */
    fun monthOf(
        month: YearMonth,
        from: YearMonth,
        rows: List<Budget>,
        input: ReportInput,
        today: LocalDate,
    ): BudgetMonth {
        val statuses = BudgetMath.statuses(month, rows, between(input, from, month, today))
        val order = input.categories.withIndex().associate { it.value.id to it.index }
        val (totals, categories) = statuses.partition { it.budget.isTotal }
        return BudgetMonth(
            month = month,
            total = totals.firstOrNull(),
            categories =
                categories.sortedWith(
                    compareByDescending<BudgetStatus> { it.percent ?: Int.MAX_VALUE }
                        .thenByDescending { it.spent }
                        .thenBy { order[it.budget.categoryId] ?: Int.MAX_VALUE }
                        .thenBy { it.budget.categoryId.orEmpty() },
                ),
        )
    }
}
