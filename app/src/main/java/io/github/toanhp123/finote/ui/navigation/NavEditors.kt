package io.github.toanhp123.finote.ui.navigation

import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.domain.transaction.model.TransactionType

/** Opens [EditTransaction]. While a cash entry sheet is on top this does nothing, so a double tap cannot stack one. */
fun openEditor(
    backStack: MutableList<NavKey>,
    id: String,
) {
    if (!isEditorOnTop(backStack)) backStack.add(EditTransaction(id))
}

/** Opens [AddTransaction] with [type]. While a cash entry sheet is on top this does nothing. */
fun openAddTransaction(
    backStack: MutableList<NavKey>,
    type: TransactionType,
) {
    if (!isEditorOnTop(backStack)) backStack.add(AddTransaction(type))
}

/** Closes the cash entry sheet [key] ([EditTransaction] or [AddTransaction]). A second call does nothing. */
fun closeEditor(
    backStack: MutableList<NavKey>,
    key: NavKey,
) {
    backStack.remove(key)
}

private fun isEditorOnTop(backStack: List<NavKey>): Boolean =
    backStack.lastOrNull().let { it is EditTransaction || it is AddTransaction }
