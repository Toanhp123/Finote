package io.github.toanhp123.finote.ui.transactionmenu.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDialog

/** Asks before a balance correction goes to the trash. Other rows are deleted at once, with Undo. */
@Composable
fun DeleteAdjustmentDialog(
    isVisible: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    FinoteDialog(
        isVisible = isVisible,
        title = stringResource(R.string.transactions_delete_adjustment_title),
        confirmText = stringResource(R.string.action_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        text = stringResource(R.string.transactions_delete_adjustment_text),
        isDestructive = true,
    )
}
