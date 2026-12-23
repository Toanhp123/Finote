package io.github.toanhp123.finote.ui.settings.recurringedit.logic

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.service.shown
import io.github.toanhp123.finote.domain.transaction.model.TransactionType

/** A row of the form's picker sheet: an account, or a category that [isChild] indents under its parent. */
data class PickOption(
    val id: String,
    val name: String,
    val nameKey: String?,
    val icon: String,
    val color: Int,
    val isChild: Boolean = false,
) {
    // A user's own names must never reach a log or crash report.
    override fun toString() = "PickOption(id=$id)"
}

/** The accounts a plan may use. */
fun accountOptions(accounts: List<Account>): List<PickOption> =
    accounts.filter { it.isUsable }.map { PickOption(it.id, it.name, it.nameKey, it.icon, it.color) }

/**
 * The categories a plan of [type] may take, each child after its parent. Hidden ones are left out, but for
 * [selectedId]: a plan keeps the category it has.
 */
fun categoryOptions(
    categories: List<Category>,
    type: TransactionType,
    selectedId: String?,
): List<PickOption> {
    val wanted = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    val shownIds = categories.shown().mapTo(HashSet()) { it.id }
    val offered = categories.filter { it.type == wanted && (it.id in shownIds || it.id == selectedId) }
    val ids = offered.mapTo(HashSet()) { it.id }
    val (children, roots) = offered.partition { it.parentId in ids }
    val childrenOf = children.groupBy { it.parentId }
    return roots.flatMap { root ->
        listOf(root.toOption()) + childrenOf[root.id].orEmpty().map { it.toOption().copy(isChild = true) }
    }
}

private fun Category.toOption() = PickOption(id, name, nameKey, icon, color)
