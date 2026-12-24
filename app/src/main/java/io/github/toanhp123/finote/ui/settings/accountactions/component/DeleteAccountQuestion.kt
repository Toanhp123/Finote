package io.github.toanhp123.finote.ui.settings.accountactions.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDialog
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsIntent

/** Asks before [name] is deleted. */
@Composable
fun DeleteAccountQuestion(
    name: String,
    isVisible: Boolean,
    onIntent: (AccountActionsIntent) -> Unit,
) {
    FinoteDialog(
        isVisible = isVisible,
        title = stringResource(R.string.account_delete_title, name),
        text = stringResource(R.string.account_edit_delete_text),
        onDismiss = { onIntent(AccountActionsIntent.QuestionDismissed) },
        confirmText = stringResource(R.string.action_delete),
        onConfirm = { onIntent(AccountActionsIntent.Confirmed) },
        isDestructive = true,
    )
}
