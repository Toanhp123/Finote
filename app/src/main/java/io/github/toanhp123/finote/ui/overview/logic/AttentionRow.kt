package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.category.model.Category

private const val MAX_ROWS = 3

/** One row of the attention block. */
sealed interface AttentionRow {
    /** A category budget that is not normal. */
    data class Budget(
        val status: BudgetStatus,
        val category: Category,
    ) : AttentionRow {
        // The status holds money: the category only.
        override fun toString() = "Budget(categoryId=${category.id})"
    }

    /** The transactions without a category. */
    data class Uncategorized(
        val count: Int,
    ) : AttentionRow
}

/**
 * The rows the attention block draws, at most [MAX_ROWS]: the budgets in [attention] first, then, if there is room, one
 * row for [uncategorizedCount] transactions without a category. A budget whose category is not in [categoriesById]
 * (or has no category) is skipped. An empty list means the block is not drawn at all.
 */
fun attentionRows(
    attention: List<BudgetStatus>,
    uncategorizedCount: Int,
    categoriesById: Map<String, Category>,
): List<AttentionRow> {
    val budgets =
        attention
            .mapNotNull { status ->
                status.budget.categoryId
                    ?.let(categoriesById::get)
                    ?.let { AttentionRow.Budget(status, it) }
            }.take(MAX_ROWS)
    val hasRoom = uncategorizedCount > 0 && budgets.size < MAX_ROWS
    return if (hasRoom) budgets + AttentionRow.Uncategorized(uncategorizedCount) else budgets
}
