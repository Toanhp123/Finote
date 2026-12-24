package io.github.toanhp123.finote.ui.transactionmenu.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDialog

/** Asks before an auto-paired transfer is split back into its two rows. */
@Composable
fun UnpairConfirmDialog(
    isVisible: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    FinoteDialog(
        isVisible = isVisible,
        title = stringResource(R.string.cash_entry_unpair_confirm_title),
        confirmText = stringResource(R.string.cash_entry_unpair),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        text = stringResource(R.string.cash_entry_unpair_confirm_body),
    )
}
