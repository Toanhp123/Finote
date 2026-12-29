package io.github.toanhp123.finote.ui.report

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.report.model.CategoryPart
import io.github.toanhp123.finote.domain.report.model.MonthAmount
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.ReportRow
import io.github.toanhp123.finote.ui.report.logic.ReportDay
import java.time.LocalDate
import java.time.YearMonth

/**
 * The rows behind [filter] in [month], newest first, and their [total] in VND (negative for a net refund). [days] is
 * the same rows grouped by local day, and [today] names the day headers. The
 * screen takes the title from [filter] and [categoriesById]. A row has a menu only when [openableAccountIds] holds
 * every account it touches: an archived account's row stays read-only. A category page also has [category] blocks
 * above its rows, null while loading, and the chart month the user picked in [selectedMonth].
 */
data class ReportListState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val month: YearMonth,
    val filter: ReportFilter,
    val today: LocalDate,
    val rows: List<ReportRow> = emptyList(),
    val days: List<ReportDay> = emptyList(),
    val total: Long = 0,
    val accountsById: Map<String, Account> = emptyMap(),
    val categoriesById: Map<String, Category> = emptyMap(),
    val openableAccountIds: Set<String> = emptySet(),
    val category: CategoryBlocks? = null,
    val selectedMonth: YearMonth? = null,
) {
    // The total is money: it must never reach a log or crash report.
    override fun toString() = "ReportListState(month=$month, filter=$filter, rows=${rows.size})"
}

/** The blocks above a category's rows. [budget] is null without one that month, and when it cannot be read. */
data class CategoryBlocks(
    val months: List<MonthAmount>,
    val parts: List<CategoryPart>,
    val budget: BudgetStatus?,
) {
    // Amounts must never reach a log or crash report.
    override fun toString() = "CategoryBlocks(months=${months.size}, parts=${parts.size})"
}

sealed interface ReportListIntent {
    /** The screen came to the front; a rebuild may have cancelled the Retry snackbar of a failed reload. */
    data object Resumed : ReportListIntent

    /** The user asked to load the list again after a storage error. */
    data object RetryClicked : ReportListIntent

    data class RowClicked(
        val id: String,
    ) : ReportListIntent

    /** A column of the months chart was tapped. */
    data class ColumnSelected(
        val month: YearMonth,
    ) : ReportListIntent
}

sealed interface ReportListEffect {
    data class OpenDetail(
        val id: String,
    ) : ReportListEffect

    /** A reload failed while the rows on screen kept their data: the screen offers a Retry in a snackbar. */
    data object LoadFailed : ReportListEffect
}
