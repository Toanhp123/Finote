package io.github.toanhp123.finote.ui.transactionmenu

import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.domain.transaction.model.OpenedTransaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction
import io.github.toanhp123.finote.domain.trash.model.UndoableDelete
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource

/** One press. Not a data class: a second press on the same row is a new request. */
class TransactionMenuRequest(
    val id: String,
    val source: MenuSource,
)

/** [menu] is the row the open menu is for; [confirm] the question asked before a write; [offer] the last delete. */
data class TransactionMenuState(
    val menu: OpenedTransaction? = null,
    val confirm: MenuConfirm? = null,
    val offer: UndoableDelete? = null,
)

data class MenuConfirm(
    val id: String,
    val kind: MenuConfirmKind,
)

enum class MenuConfirmKind { DELETE_ADJUSTMENT, UNPAIR }

sealed interface TransactionMenuIntent {
    data class MenuRequested(
        val id: String,
    ) : TransactionMenuIntent

    data object MenuDismissed : TransactionMenuIntent

    data class ActionPicked(
        val action: TransactionAction,
    ) : TransactionMenuIntent

    data object ConfirmAccepted : TransactionMenuIntent

    data object ConfirmDismissed : TransactionMenuIntent

    /** Delete the row [id] at once and offer to undo it. */
    data class DeleteRequested(
        val id: String,
    ) : TransactionMenuIntent

    data class UndoClicked(
        val id: String,
    ) : TransactionMenuIntent

    /** The message of the offer for row [id] went away unused. */
    data class OfferEnded(
        val id: String,
    ) : TransactionMenuIntent
}

sealed interface TransactionMenuEffect {
    data class OpenEditor(
        val key: NavKey,
    ) : TransactionMenuEffect

    /** The detail sheet of the row [id], if it is open, must leave. */
    data class CloseDetail(
        val id: String,
    ) : TransactionMenuEffect

    data class ShowError(
        val error: TransactionMenuError,
    ) : TransactionMenuEffect

    /** What became of the delete of row [id]: a list that took the row out puts it back unless [isDeleted]. */
    data class DeleteSettled(
        val id: String,
        val isDeleted: Boolean,
    ) : TransactionMenuEffect
}

enum class TransactionMenuError { LOAD, DELETE, UNPAIR, ACCOUNT_UNUSABLE, UNDO, UNDO_CHANGED }
