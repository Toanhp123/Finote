package io.github.toanhp123.finote.ui.navigation

import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.domain.transaction.model.TransactionType

/** Opens [TransactionDetail]. While a sheet of one row is on top this does nothing: a double tap cannot stack one. */
fun openDetail(
    backStack: MutableList<NavKey>,
    id: String,
) {
    if (!isEditorOnTop(backStack)) backStack.add(TransactionDetail(id))
}

/** Closes the detail of [id]. Another row's detail or an editor stays. */
fun closeDetail(
    backStack: MutableList<NavKey>,
    id: String,
) {
    backStack.remove(TransactionDetail(id))
}

/** Opens [AddTransaction] with [type]. While a cash entry sheet is on top this does nothing. */
fun openAddTransaction(
    backStack: MutableList<NavKey>,
    type: TransactionType,
) {
    if (!isEditorOnTop(backStack)) backStack.add(AddTransaction(type))
}

/**
 * Opens the editor [key] in place of the editor on top, so Back returns to the screen under the sheet. With no editor
 * on top it adds [key]. The same key on top does nothing, so a double tap cannot stack or reload one.
 */
fun replaceEditor(
    backStack: MutableList<NavKey>,
    key: NavKey,
) {
    when {
        backStack.lastOrNull() == key -> Unit
        isEditorOnTop(backStack) -> backStack[backStack.lastIndex] = key
        else -> backStack.add(key)
    }
}

/** Closes the cash entry sheet [key] (edit, add or refund mode). A second call does nothing. */
fun closeEditor(
    backStack: MutableList<NavKey>,
    key: NavKey,
) {
    backStack.remove(key)
}

// The detail counts: an editor replaces it, and nothing stacks on it.
private fun isEditorOnTop(backStack: List<NavKey>): Boolean =
    backStack.lastOrNull().let {
        it is EditTransaction || it is AddTransaction || it is RecordRefund || it is TransactionDetail
    }
