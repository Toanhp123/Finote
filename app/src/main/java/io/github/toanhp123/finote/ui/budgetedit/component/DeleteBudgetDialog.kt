package io.github.toanhp123.finote.ui.budgetedit.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDialog

/**
 * Asks before a budget is deleted for good. Call it at the screen root, beside the sheet. A list passes the [name] of
 * the budget, because nothing on it marks the row.
 */
@Composable
fun DeleteBudgetDialog(
    isVisible: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    name: String? = null,
) {
    FinoteDialog(
        isVisible = isVisible,
        title =
            if (name == null) {
                stringResource(R.string.budget_delete_title)
            } else {
                stringResource(R.string.budget_delete_named_title, name)
            },
        confirmText = stringResource(R.string.action_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        text = stringResource(R.string.budget_delete_text),
        isDestructive = true,
    )
}
