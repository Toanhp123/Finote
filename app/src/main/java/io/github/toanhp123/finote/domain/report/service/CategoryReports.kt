package io.github.toanhp123.finote.domain.report.service

import io.github.toanhp123.finote.domain.budget.service.BudgetReports
import io.github.toanhp123.finote.domain.report.model.CategoryPart
import io.github.toanhp123.finote.domain.report.model.CategoryReport
import io.github.toanhp123.finote.domain.report.model.MonthAmount
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.ReportInput
import io.github.toanhp123.finote.domain.report.model.ReportRows
import java.time.LocalDate
import java.time.YearMonth

/** One category's viewed month, last months and subcategories, by the rules of [ReportCalculator]. */
object CategoryReports {
    /** How many months before the viewed one the months reach back. */
    internal const val EARLIER_MONTHS = 5L

    /** [input] reaches back five months before [month]. */
    fun of(
        input: ReportInput,
        categoryId: String,
        month: YearMonth,
        today: LocalDate,
    ): CategoryReport {
        val filter = ReportFilter.ByCategory(categoryId)
        val reports = BudgetReports.between(input, month.minusMonths(EARLIER_MONTHS), month, today)
        val months =
            reports.values
                .map { report ->
                    val amount = report.buckets.firstOrNull { it.filter == filter }?.amount ?: 0
                    MonthAmount(report.month, amount, report.hasRows)
                }.dropWhile { !it.hasRows }
        val rows = ReportCalculator.rows(input, month, filter)
        return CategoryReport(rows, months, partsOf(rows, reports.getValue(month), categoryId))
    }

    // The rows say which ids roll into the category, so the parts cannot disagree with its total.
    private fun partsOf(
        rows: ReportRows,
        viewed: MonthReport,
        categoryId: String,
    ): List<CategoryPart> {
        val ids = rows.rows.mapNotNullTo(HashSet()) { it.transaction.categoryId }
        if (ids.none { it != categoryId }) return emptyList()
        return viewed.expenseByCategory
            .filterKeys { it in ids }
            .map { (id, amount) -> CategoryPart(id, amount) }
            .sortedWith(compareByDescending<CategoryPart> { it.amount }.thenBy { it.categoryId })
    }
}
