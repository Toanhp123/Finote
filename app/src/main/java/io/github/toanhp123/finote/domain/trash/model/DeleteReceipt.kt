package io.github.toanhp123.finote.domain.trash.model

import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.transaction.model.Transaction

// Amounts, names and notes must never reach a log or crash report, so each toString is the class name only.

/** The start of an account as it was. [initialBalance] is VND. */
data class AccountStart(
    val initialBalance: Long,
    val isInitialized: Boolean,
) {
    override fun toString() = "AccountStart"
}

/** What an undo needs to give the row back exactly. [starts] is by account id. */
data class DeleteReceipt(
    /** As it was, old `updatedAt` included. */
    val row: Transaction,
    /** Read back from the stored row after the delete. */
    val deletedAt: Long,
    val starts: Map<String, AccountStart>,
    /** `getPeriodsPaidBy` of the row before the delete. */
    val periods: List<RecurringPeriod>,
) {
    override fun toString() = "DeleteReceipt"
}

/** [category] names the deleted row; null when it has none or its category is deleted. */
data class UndoableDelete(
    val receipt: DeleteReceipt,
    val category: Category?,
) {
    override fun toString() = "UndoableDelete"
}
