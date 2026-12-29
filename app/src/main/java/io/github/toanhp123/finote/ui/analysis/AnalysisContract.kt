package io.github.toanhp123.finote.ui.analysis

import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import java.time.LocalDate
import java.time.YearMonth

enum class AnalysisSection { SPENDING, INCOME, CASH_FLOW }

/**
 * [month] is the month shown; [report] belongs to it once [isLoading] is false (null after an error). [trend] is null
 * until it answers, and empty when it answered with nothing to show (or failed). [currentMonth]
 * and [today] come from CurrentDay: the screen never reads a clock, and the next-month button stops there. [budget] can
 * be of another month than [report] for a moment, see [MonthBudget]. [netWorth] follows today, not [month].
 */
data class AnalysisState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val month: YearMonth,
    val currentMonth: YearMonth,
    val today: LocalDate,
    val section: AnalysisSection = AnalysisSection.SPENDING,
    val report: MonthReport? = null,
    val categoriesById: Map<String, Category> = emptyMap(),
    val budget: MonthBudget? = null,
    val trend: List<TrendColumn>? = null,
    val selectedMonth: YearMonth? = null,
    val isBucketListExpanded: Boolean = false,
    val isMerchantListExpanded: Boolean = false,
    val isSourceListExpanded: Boolean = false,
    val netWorth: NetWorthCardUi = NetWorthCardUi.Loading,
) {
    // Money and merchant names must never reach a log or crash report.
    override fun toString() = "AnalysisState(month=$month, section=$section, isLoading=$isLoading, hasError=$hasError)"
}

/** The total budget of [month]; the pace chart uses it only when the report is of the same month. */
data class MonthBudget(
    val month: YearMonth,
    val total: BudgetStatus?,
) {
    override fun toString() = "MonthBudget(month=$month)"
}

sealed interface AnalysisIntent {
    /** The screen came to the front; a reload failure the snackbar lost is retried. */
    data object Resumed : AnalysisIntent

    data object PreviousMonth : AnalysisIntent

    data object NextMonth : AnalysisIntent

    data class SectionSelected(
        val section: AnalysisSection,
    ) : AnalysisIntent

    data object ToggleBuckets : AnalysisIntent

    data object ToggleMerchants : AnalysisIntent

    data object ToggleSources : AnalysisIntent

    data class ColumnSelected(
        val month: YearMonth,
    ) : AnalysisIntent

    data class BucketClicked(
        val filter: ReportFilter,
    ) : AnalysisIntent

    data class MerchantClicked(
        val name: String,
    ) : AnalysisIntent {
        // A merchant name must never reach a log or crash report.
        override fun toString() = "MerchantClicked"
    }

    data object NetWorthClicked : AnalysisIntent

    /** The user asked to load the screen again after a storage error. */
    data object RetryClicked : AnalysisIntent
}

sealed interface AnalysisEffect {
    data class OpenReport(
        val month: YearMonth,
        val filter: ReportFilter,
    ) : AnalysisEffect {
        // The filter can name a merchant.
        override fun toString() = "OpenReport(month=$month)"
    }

    data object OpenNetWorth : AnalysisEffect

    /** A reload failed while the month on screen kept its data: the screen offers a Retry in a snackbar. */
    data object LoadFailed : AnalysisEffect
}
