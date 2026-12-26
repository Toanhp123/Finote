package io.github.toanhp123.finote.ui.overview

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import java.time.LocalDate
import java.time.YearMonth

/**
 * [month] is the month of CurrentDay, never another one, and [today] comes from it too: the screen never reads a clock.
 * [report] belongs to [month] (null while loading or after an error). [hasTransactions] is false only when the user has
 * no live row at all, and null until the first read answers: the screen must not guess a layout it may have to swap.
 * [hero] pairs a report with the budget and the bills of the same month; it is null until all three answered.
 * [recent] and [accounts] feed the recent rows (the screen names the accounts, it needs resources for that). [accounts]
 * is null until the list answers and after a failed read: the recent block and the account cards are then not drawn, as
 * for any failed source. [bankNames] maps a package to its bank name. It is null until the parser rules are read, and
 * the account cards wait for it; it is empty when the first read failed.
 * [questions] are the recurring periods to answer today, empty after a failed read. [isDuesOpen] is the sheet of the
 * bills still due; it is only true while there is a bill to list. [isAmountsHidden] is the app-wide choice, as the eye
 * in the top bar shows it.
 */
data class OverviewState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val month: YearMonth,
    val hasTransactions: Boolean? = null,
    val report: MonthReport? = null,
    val categoriesById: Map<String, Category> = emptyMap(),
    val netWorth: NetWorthCardUi = NetWorthCardUi.Loading,
    val today: LocalDate,
    val hero: HeroUi? = null,
    val recent: List<Transaction> = emptyList(),
    val accounts: List<Account>? = null,
    val bankNames: Map<String, String>? = null,
    val questions: List<PeriodItem> = emptyList(),
    val isDuesOpen: Boolean = false,
    val isAmountsHidden: Boolean = false,
)

/** The hero of [month]: its [report], [budget] and [dues], never another month's. [dues] is null: the read failed. */
data class HeroUi(
    val month: YearMonth,
    val report: MonthReport,
    val budget: BudgetUi,
    val dues: MonthDues?,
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

sealed interface OverviewIntent {
    /** The screen came to the front; a reload failure the snackbar lost is retried. */
    data object Resumed : OverviewIntent

    /** The user asked to load the screen again after a storage error. */
    data object RetryClicked : OverviewIntent

    data object NetWorthClicked : OverviewIntent

    data object SetBudgetClicked : OverviewIntent

    /** The bills line of the hero: opens the sheet that lists them. */
    data object DuesClicked : OverviewIntent

    data object DuesDismissed : OverviewIntent

    /** The eye in the top bar: hides or shows every amount of the app. */
    data object AmountsToggled : OverviewIntent

    /** The sheet's link to the recurring page. */
    data object RecurringClicked : OverviewIntent

    data class RecentClicked(
        val id: String,
    ) : OverviewIntent

    data object RecentViewAllClicked : OverviewIntent

    /** A card of one account: its transactions. */
    data class AccountClicked(
        val id: String,
    ) : OverviewIntent

    /** A bank's card or the heading's link: the accounts page. */
    data object AccountsClicked : OverviewIntent

    data class BucketClicked(
        val filter: ReportFilter,
    ) : OverviewIntent
}

sealed interface OverviewEffect {
    data object OpenNetWorth : OverviewEffect

    data object OpenBudgetEditor : OverviewEffect

    data object OpenRecurring : OverviewEffect

    data class OpenTransaction(
        val id: String,
    ) : OverviewEffect

    data object OpenTransactionsTab : OverviewEffect

    /** The Transactions tab, filtered to the account. */
    data class OpenAccount(
        val id: String,
    ) : OverviewEffect

    data object OpenAccounts : OverviewEffect

    data class OpenReport(
        val month: YearMonth,
        val filter: ReportFilter,
    ) : OverviewEffect

    /** A reload failed while the month on screen kept its data: the screen offers a Retry in a snackbar. */
    data object LoadFailed : OverviewEffect
}
