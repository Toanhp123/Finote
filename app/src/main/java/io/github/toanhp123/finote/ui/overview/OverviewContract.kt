package io.github.toanhp123.finote.ui.overview

import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import java.time.YearMonth

/**
 * [month] is the month shown; [report] belongs to it (null while loading or after an error). [currentMonth] is the
 * ViewModel clock's month: the screen never reads a clock, and the next-month button stops there.
 * [hasTransactions] is false only when the user has no live row at all, and null until the first read answers: the
 * screen must not guess a layout it may have to swap.
 */
data class OverviewState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val month: YearMonth,
    val currentMonth: YearMonth,
    val hasTransactions: Boolean? = null,
    val report: MonthReport? = null,
    val categoriesById: Map<String, Category> = emptyMap(),
    val isBucketListExpanded: Boolean = false,
    val netWorth: NetWorthCardUi = NetWorthCardUi.Loading,
)

/** The net worth card on top of Overview. It always follows today, never the month the user browses. */
sealed interface NetWorthCardUi {
    data object Loading : NetWorthCardUi

    /** No counted account, or a fresh install with nothing to show yet, or a storage error. */
    data object Hidden : NetWorthCardUi

    data class Shown(
        val total: Long,
        val change: Long?,
    ) : NetWorthCardUi {
        // The total must never reach a log or crash report.
        override fun toString() = "Shown"
    }
}

sealed interface OverviewIntent {
    /** The screen came to the front; the month may have changed while it was away. */
    data object Resumed : OverviewIntent

    data object PreviousMonth : OverviewIntent

    data object NextMonth : OverviewIntent

    data object ToggleBuckets : OverviewIntent

    /** The user asked to load the screen again after a storage error. */
    data object RetryClicked : OverviewIntent

    data object NetWorthClicked : OverviewIntent

    data class BucketClicked(
        val filter: ReportFilter,
    ) : OverviewIntent

    data class MerchantClicked(
        val name: String,
    ) : OverviewIntent {
        // A merchant name must never reach a log or crash report.
        override fun toString() = "MerchantClicked"
    }
}

sealed interface OverviewEffect {
    data object OpenNetWorth : OverviewEffect

    data class OpenReport(
        val month: YearMonth,
        val filter: ReportFilter,
    ) : OverviewEffect

    /** A reload failed while the month on screen kept its data: the screen offers a Retry in a snackbar. */
    data object LoadFailed : OverviewEffect
}
