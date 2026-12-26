package io.github.toanhp123.finote.ui.transactionmenu

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction
import io.github.toanhp123.finote.domain.trash.model.UndoableDelete
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.finance.spokenMoneyString
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteContextMenu
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteMenuItem
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.transactionmenu.component.DeleteAdjustmentDialog
import io.github.toanhp123.finote.ui.transactionmenu.component.UnpairConfirmDialog
import io.github.toanhp123.finote.ui.transactions.logic.transactionTitle
import kotlinx.coroutines.launch

/**
 * The menu of one transaction, the questions its actions ask, and the undo of a delete. The host calls it once,
 * above every list; a null [request] closes the menu.
 */
@Composable
fun TransactionMenuRoute(
    viewModel: TransactionMenuViewModel,
    request: TransactionMenuRequest?,
    snackbarState: FinoteSnackbarState,
    onOpenEditor: (NavKey) -> Unit,
    onCloseDetail: (id: String) -> Unit,
    onSettleDelete: (id: String, isDeleted: Boolean) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is TransactionMenuEffect.OpenEditor -> {
                onOpenEditor(effect.key)
            }

            is TransactionMenuEffect.CloseDetail -> {
                onCloseDetail(effect.id)
            }

            is TransactionMenuEffect.ShowError -> {
                scope.launch { snackbarState.show(resources.getString(effect.error.messageRes())) }
            }

            is TransactionMenuEffect.DeleteSettled -> {
                onSettleDelete(effect.id, effect.isDeleted)
            }
        }
    }
    LaunchedEffect(viewModel, request) {
        val intent =
            if (request == null) {
                TransactionMenuIntent.MenuDismissed
            } else {
                TransactionMenuIntent.MenuRequested(request.id)
            }
        viewModel.onIntent(intent)
    }
    // The offer is state, so the message shows again after a rotation.
    val offer = state.offer
    val message = offer?.let { deletedMessage(it) }.orEmpty()
    val undo = stringResource(R.string.action_undo)
    // Keyed on the text too: hiding amounts while it shows must replace the amount in it.
    LaunchedEffect(offer, message) {
        val id = offer?.receipt?.row?.id ?: return@LaunchedEffect
        val isAccepted = snackbarState.showFirst(message, undo)
        viewModel.onIntent(
            if (isAccepted) TransactionMenuIntent.UndoClicked(id) else TransactionMenuIntent.OfferEnded(id),
        )
    }
    TransactionMenuScreen(state, request, viewModel::onIntent)
}

private const val MAX_NAME_LENGTH = 30

/** Names the row as the lists do, with the amount of the whole transaction, or that it is hidden. */
@Composable
private fun deletedMessage(offer: UndoableDelete): String {
    val row = offer.receipt.row
    val name = LocalResources.current.transactionTitle(row, offer.category)
    // A note can be long: cut, so the amount and Undo stay in view.
    val title =
        if (name.length >
            MAX_NAME_LENGTH
        ) {
            name.take(MAX_NAME_LENGTH - 1).dropLastWhile { it.isHighSurrogate() }.trimEnd() + "…"
        } else {
            name
        }
    return stringResource(R.string.transaction_menu_deleted, title, spokenMoneyString(row.amount, MoneyKind.Neutral))
}

@Composable
fun TransactionMenuScreen(
    state: TransactionMenuState,
    request: TransactionMenuRequest?,
    onIntent: (TransactionMenuIntent) -> Unit,
) {
    // Only on the row it was asked for: a new request arrives one frame before the old menu is cleared.
    val matched = request?.takeIf { it.id == state.menu?.transaction?.id }
    // The menu keeps its last content while it leaves.
    val menu = rememberLastNonNull(state.menu)
    FinoteContextMenu(
        isVisible = matched != null,
        source = rememberLastNonNull(matched?.source),
        items = menu?.actions.orEmpty().map { menuItem(it, onIntent) },
        onDismiss = { onIntent(TransactionMenuIntent.MenuDismissed) },
    )
    DeleteAdjustmentDialog(
        isVisible = state.confirm?.kind == MenuConfirmKind.DELETE_ADJUSTMENT,
        onConfirm = { onIntent(TransactionMenuIntent.ConfirmAccepted) },
        onDismiss = { onIntent(TransactionMenuIntent.ConfirmDismissed) },
    )
    UnpairConfirmDialog(
        isVisible = state.confirm?.kind == MenuConfirmKind.UNPAIR,
        onConfirm = { onIntent(TransactionMenuIntent.ConfirmAccepted) },
        onDismiss = { onIntent(TransactionMenuIntent.ConfirmDismissed) },
    )
}

@Composable
private fun menuItem(
    action: TransactionAction,
    onIntent: (TransactionMenuIntent) -> Unit,
): FinoteMenuItem {
    val (iconRes, labelRes) =
        when (action) {
            TransactionAction.EDIT -> R.drawable.ic_edit to R.string.action_edit
            TransactionAction.CHANGE_CATEGORY -> R.drawable.ic_category to R.string.transaction_menu_category
            TransactionAction.RECORD_REFUND -> R.drawable.ic_undo to R.string.refund_record
            TransactionAction.UNPAIR -> R.drawable.ic_swap_horiz to R.string.cash_entry_unpair
            TransactionAction.DELETE -> R.drawable.ic_delete to R.string.action_delete
        }
    return FinoteMenuItem(
        iconRes = iconRes,
        label = stringResource(labelRes),
        onClick = { onIntent(TransactionMenuIntent.ActionPicked(action)) },
        isDestructive = action == TransactionAction.DELETE,
    )
}

@StringRes
private fun TransactionMenuError.messageRes(): Int =
    when (this) {
        TransactionMenuError.LOAD -> R.string.load_error
        TransactionMenuError.DELETE -> R.string.transactions_delete_error
        TransactionMenuError.UNPAIR -> R.string.transaction_menu_unpair_error
        TransactionMenuError.ACCOUNT_UNUSABLE -> R.string.cash_entry_error_account_unusable
        TransactionMenuError.UNDO -> R.string.transaction_menu_undo_error
        TransactionMenuError.UNDO_CHANGED -> R.string.transaction_menu_undo_changed
    }
