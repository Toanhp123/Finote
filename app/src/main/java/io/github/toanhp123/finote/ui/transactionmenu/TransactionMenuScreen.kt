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
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteContextMenu
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteMenuItem
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.transactionmenu.component.DeleteConfirmDialog
import io.github.toanhp123.finote.ui.transactionmenu.component.UnpairConfirmDialog
import kotlinx.coroutines.launch

/**
 * The menu of one transaction and the questions its actions ask. The host calls it once, above every list;
 * a null [request] closes the menu.
 */
@Composable
fun TransactionMenuRoute(
    viewModel: TransactionMenuViewModel,
    request: TransactionMenuRequest?,
    snackbarState: FinoteSnackbarState,
    onOpenEditor: (NavKey) -> Unit,
    onCloseDetail: (id: String) -> Unit,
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
    TransactionMenuScreen(state, request, viewModel::onIntent)
}

@Composable
fun TransactionMenuScreen(
    state: TransactionMenuState,
    request: TransactionMenuRequest?,
    onIntent: (TransactionMenuIntent) -> Unit,
) {
    // Only on the row it was asked for: a new request arrives one frame before the old menu is cleared.
    val matched = request?.takeIf { it.id == state.menu?.transaction?.id }
    // The menu and the question keep their last content while they leave.
    val menu = rememberLastNonNull(state.menu)
    val confirm = rememberLastNonNull(state.confirm)
    FinoteContextMenu(
        isVisible = matched != null,
        source = rememberLastNonNull(matched?.source),
        items = menu?.actions.orEmpty().map { menuItem(it, onIntent) },
        onDismiss = { onIntent(TransactionMenuIntent.MenuDismissed) },
    )
    DeleteConfirmDialog(
        isVisible = state.confirm != null && state.confirm.kind != MenuConfirmKind.UNPAIR,
        isAdjustment = confirm?.kind == MenuConfirmKind.DELETE_ADJUSTMENT,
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
    }
