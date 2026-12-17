package io.github.toanhp123.finote.ui.overview

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import java.time.LocalDate
import java.time.YearMonth

/**
 * [month] is the month shown; [report] belongs to it (null while loading or after an error). [currentMonth] is the
 * ViewModel clock's month: the screen never reads a clock, and the next-month button stops there.
 * [hasTransactions] is false only when the user has no live row at all, and null until the first read answers: the
 * screen must not guess a layout it may have to swap. [today] is the ViewModel clock's day. [hero] pairs a report with
 * the budget of the same month; it moves to a new month only when both answered, so it can lag [month].
 * [recent] and [accounts] feed the recent rows (the screen names the accounts, it needs resources for that). [accounts]
 * is null until the list answers and after a failed read: the recent block is then not drawn, as for any failed source.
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
    val today: LocalDate,
    val hero: HeroUi? = null,
    val recent: List<Transaction> = emptyList(),
    val accounts: List<Account>? = null,
    val trend: List<TrendColumn> = emptyList(),
    val selectedMonth: YearMonth? = null,
    val isMerchantListExpanded: Boolean = false,
)

/** The hero of [month]: its [report] next to its [budget], never another month's. */
data class HeroUi(
    val month: YearMonth,
    val report: MonthReport,
    val budget: BudgetUi,
) {
    override fun toString() = "HeroUi(month=$month)"
}

sealed interface BudgetUi {
    /** The budget read failed and no earlier answer for this month is kept. Silent: no snackbar. */
    data object Failed : BudgetUi

    /** [total] is null with category budgets only; [attention] are the categories that are not NORMAL. */
    data class Loaded(
        val total: BudgetStatus?,
        val attention: List<BudgetStatus>,
    ) : BudgetUi {
        // Statuses hold money: counts only.
        override fun toString() = "Loaded(hasTotal=${total != null}, attention=${attention.size})"
    }
}

/** The net worth card on top of Overview. It always follows today, never the month the user browses. */
sealed interface NetWorthCardUi {
    data object Loading : NetWorthCardUi

    /** No counted account, or a fresh install with nothing to show yet, or a storage error. */
    data object Hidden : NetWorthCardUi

    data class Shown(
        val total: Long,
        val change: Long?,
        val points: List<Long> = emptyList(),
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

    data object SetBudgetClicked : OverviewIntent

    data object BudgetLinkClicked : OverviewIntent

    data class RecentClicked(
        val id: String,
    ) : OverviewIntent

    data object RecentViewAllClicked : OverviewIntent

    data class ColumnSelected(
        val month: YearMonth,
    ) : OverviewIntent

    data object ToggleMerchants : OverviewIntent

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

    data object OpenBudgetEditor : OverviewEffect

    data object OpenBudgetTab : OverviewEffect

    data class OpenTransaction(
        val id: String,
    ) : OverviewEffect

    data object OpenTransactionsTab : OverviewEffect

    data class OpenReport(
        val month: YearMonth,
        val filter: ReportFilter,
    ) : OverviewEffect

    /** A reload failed while the month on screen kept its data: the screen offers a Retry in a snackbar. */
    data object LoadFailed : OverviewEffect
}
