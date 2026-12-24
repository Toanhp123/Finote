package io.github.toanhp123.finote.ui.settings.accountactions.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteSwitchRow
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDialog
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsIntent
import io.github.toanhp123.finote.ui.settings.accountactions.AccountQuestion

/** Asks before [name] is ignored, with the option to trash what it already holds. */
@Composable
fun IgnoreAccountDialog(
    name: String,
    question: AccountQuestion.Ignore,
    isVisible: Boolean,
    onIntent: (AccountActionsIntent) -> Unit,
) {
    FinoteDialog(
        isVisible = isVisible,
        title = stringResource(R.string.account_ignore_title, name),
        text = stringResource(R.string.accounts_ignore_dialog_text),
        onDismiss = { onIntent(AccountActionsIntent.QuestionDismissed) },
        confirmText = stringResource(R.string.accounts_ignore_confirm),
        onConfirm = { onIntent(AccountActionsIntent.Confirmed) },
        isDestructive = true,
        content =
            if (question.trashableCount > 0) {
                {
                    TrashOption(question.trashableCount, question.shouldTrash) {
                        onIntent(AccountActionsIntent.TrashToggled(it))
                    }
                }
            } else {
                null
            },
    )
}

@Composable
private fun TrashOption(
    count: Int,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    FinoteSwitchRow(
        title = pluralStringResource(R.plurals.accounts_ignore_trash, count, count),
        checked = isChecked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.xl),
        indent = FinoteTheme.spacing.xl - FinoteTheme.spacing.md,
        endIndent = FinoteTheme.spacing.xl - FinoteTheme.spacing.md,
    )
}
