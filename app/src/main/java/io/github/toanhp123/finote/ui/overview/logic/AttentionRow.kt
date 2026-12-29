package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.overview.OverviewState

private const val MAX_ROWS = 4

/** One row of the attention block. */
sealed interface AttentionRow {
    /** Notification access is off while a bank account relies on it. */
    data object CaptureOff : AttentionRow

    /** The recurring bills waiting for an answer, never empty. */
    data class Recurring(
        val questions: List<PeriodItem>,
    ) : AttentionRow {
        // Plans hold names and amounts: the count only.
        override fun toString() = "Recurring(count=${questions.size})"
    }

    /** A category budget that is not normal. */
    data class Budget(
        val status: BudgetStatus,
        val category: Category,
    ) : AttentionRow {
        // The status holds money: the category only.
        override fun toString() = "Budget(categoryId=${category.id})"
    }

    /** The spending or income without a category; [filter] is the list behind the row. */
    data class Uncategorized(
        val filter: ReportFilter,
        val count: Int,
    ) : AttentionRow
}

/** A lost listener matters only to a usable account fed by a bank app, so a cash-only user is not nagged. */
fun isCaptureOff(
    isListenerOff: Boolean,
    accounts: List<Account>?,
): Boolean = isListenerOff && accounts.orEmpty().any { it.isUsable && it.bankPackageName != null }

/**
 * The rows the attention block draws, at most [MAX_ROWS], in this order: capture off, the [questions] as one row, the
 * budgets in [attention], then the spending ([uncategorizedCount]) and the income ([uncategorizedIncomeCount]) without
 * a category, one row each. The budgets take the slots the others leave, which may be none. A budget whose category is
 * not in [categoriesById] (or has no category) is skipped. An empty list means the block is not drawn at all.
 */
fun attentionRows(
    isCaptureOff: Boolean,
    questions: List<PeriodItem>,
    attention: List<BudgetStatus>,
    uncategorizedCount: Int,
    uncategorizedIncomeCount: Int,
    categoriesById: Map<String, Category>,
): List<AttentionRow> {
    val first =
        listOfNotNull(
            AttentionRow.CaptureOff.takeIf { isCaptureOff },
            questions.takeIf { it.isNotEmpty() }?.let(AttentionRow::Recurring),
        )
    val last =
        listOf(
            AttentionRow.Uncategorized(ReportFilter.Uncategorized, uncategorizedCount),
            AttentionRow.Uncategorized(ReportFilter.UncategorizedIncome, uncategorizedIncomeCount),
        ).filter { it.count > 0 }
    val budgets =
        attention
            .mapNotNull { status ->
                status.budget.categoryId
                    ?.let(categoriesById::get)
                    ?.let { AttentionRow.Budget(status, it) }
            }.take(MAX_ROWS - first.size - last.size)
    return first + budgets + last
}

/**
 * The rows for [state]. None before the hero is there, so they do not pop in one by one as each source answers. With no
 * transaction yet only the recurring row can apply: the empty state has its own button to turn capture on.
 */
fun attentionRowsOf(
    state: OverviewState,
    isListenerOff: Boolean,
): List<AttentionRow> {
    if (state.hero == null) return emptyList()
    val isEmpty = contentOf(state) == OverviewContent.Empty
    return attentionRows(
        isCaptureOff = !isEmpty && isCaptureOff(isListenerOff, state.accounts),
        questions = state.questions,
        attention = if (isEmpty) emptyList() else budgetForBlocks(state)?.attention.orEmpty(),
        uncategorizedCount = if (isEmpty) 0 else state.report?.uncategorizedCount ?: 0,
        uncategorizedIncomeCount = if (isEmpty) 0 else state.report?.uncategorizedIncomeCount ?: 0,
        categoriesById = state.categoriesById,
    )
}
