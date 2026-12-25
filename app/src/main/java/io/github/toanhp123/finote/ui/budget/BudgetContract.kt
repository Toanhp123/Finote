package io.github.toanhp123.finote.ui.budget

import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.navigation.EditBudget
import io.github.toanhp123.finote.ui.navigation.ReportList
import java.time.LocalDate
import java.time.YearMonth

/** A category budget with the category it measures. */
data class BudgetRowUi(
    val status: BudgetStatus,
    val category: Category,
) {
    // The status holds money.
    override fun toString() = "BudgetRowUi(budget=${status.budget})"
}

/** The row whose menu is open. [source] is the row itself. */
class BudgetMenuRequest(
    val budgetId: String,
    val source: MenuSource,
)

/**
 * [month] is the month shown; [currentMonth] and [today] come from CurrentDay, so the screen never reads a clock.
 * [isAddEnabled] is true in the current month while the total or a shown top-level expense category has no budget.
 * [deletingId] is the budget the delete dialog asks about; null: no dialog.
 * [dues] are the bills still due in the month of [today], read with [total] and [rows]; null on another month, until
 * they are read and after a read failed.
 */
data class BudgetState(
    val month: YearMonth,
    val currentMonth: YearMonth,
    val today: LocalDate,
    val total: BudgetStatus? = null,
    val rows: List<BudgetRowUi> = emptyList(),
    val isAddEnabled: Boolean = false,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val deletingId: String? = null,
    val dues: MonthDues? = null,
) {
    val isCurrentMonth get() = month == currentMonth

    // Rows and the total hold money: counts only.
    override fun toString() =
        "BudgetState(month=$month, hasTotal=${total != null}, rows=${rows.size}, " +
            "isLoading=$isLoading, hasError=$hasError)"
}

sealed interface BudgetIntent {
    /** The screen came to the front; a reload failure the snackbar lost is retried. */
    data object Resumed : BudgetIntent

    data object PreviousMonth : BudgetIntent

    data object NextMonth : BudgetIntent

    data object TotalClicked : BudgetIntent

    data class RowClicked(
        val categoryId: String,
    ) : BudgetIntent

    data class EditClicked(
        val budgetId: String,
    ) : BudgetIntent

    /** A delete has no undo, so it only opens the dialog. */
    data class DeleteClicked(
        val budgetId: String,
    ) : BudgetIntent

    data object DeleteConfirmed : BudgetIntent

    data object DeleteDismissed : BudgetIntent

    data object AddClicked : BudgetIntent

    /** The user asked to load the screen again after a storage error. */
    data object RetryClicked : BudgetIntent
}

sealed interface BudgetEffect {
    data class OpenReport(
        val key: ReportList,
    ) : BudgetEffect

    data class OpenEditor(
        val key: EditBudget,
    ) : BudgetEffect

    /** A reload failed while the month on screen kept its data: the screen offers a Retry in a snackbar. */
    data object LoadFailed : BudgetEffect

    data object DeleteFailed : BudgetEffect
}
