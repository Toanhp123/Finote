package io.github.toanhp123.finote.ui.transactionmenu.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDialog

/** Asks before a row goes to the trash. A balance adjustment ([isAdjustment]) has its own words. */
@Composable
fun DeleteConfirmDialog(
    isVisible: Boolean,
    isAdjustment: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title =
        if (isAdjustment) R.string.transactions_delete_adjustment_title else R.string.cash_entry_delete_title
    val text = if (isAdjustment) R.string.transactions_delete_adjustment_text else R.string.cash_entry_delete_text
    FinoteDialog(
        isVisible = isVisible,
        title = stringResource(title),
        confirmText = stringResource(R.string.action_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        text = stringResource(text),
        isDestructive = true,
    )
}
