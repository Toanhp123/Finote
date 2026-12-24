package io.github.toanhp123.finote.ui.settings.accountactions.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsIntent
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsState
import io.github.toanhp123.finote.ui.settings.accountactions.AccountQuestion
import io.github.toanhp123.finote.ui.settings.accountedit.component.MergeDialog
import io.github.toanhp123.finote.ui.transactions.component.ReconcileSheet

/** The open question about an account. Call it at the screen root. */
@Composable
fun AccountQuestions(
    state: AccountActionsState,
    onIntent: (AccountActionsIntent) -> Unit,
) {
    val question = state.question
    val account = question?.let { asked -> state.accounts?.firstOrNull { it.id == asked.accountId } }
    // The two sheets stay composed, so one that a next question replaces still slides out.
    MergeTargetSheet(picker = question as? AccountQuestion.MergeTarget, onIntent = onIntent)
    ReconcileSheet(
        account = account.takeIf { question is AccountQuestion.Reconcile },
        onSubmit = { onIntent(AccountActionsIntent.ReconcileSubmitted(it)) },
        onDismiss = { onIntent(AccountActionsIntent.QuestionDismissed) },
    )
    val isDialog =
        question is AccountQuestion.Merge || question is AccountQuestion.Ignore || question is AccountQuestion.Delete
    // A dialog keeps its question and account while it fades out: the account of a delete leaves during the fade.
    val shown = rememberLastNonNull(if (isDialog && account != null) question to account else null)
    val (asked, about) = shown ?: return
    val name = LocalResources.current.displayName(about.name, about.nameKey)
    val onConfirm = { onIntent(AccountActionsIntent.Confirmed) }
    val onDismiss = { onIntent(AccountActionsIntent.QuestionDismissed) }
    when (asked) {
        is AccountQuestion.Merge -> MergeDialog(asked.question, isDialog, onConfirm = onConfirm, onDismiss = onDismiss)

        is AccountQuestion.Ignore -> IgnoreAccountDialog(name, asked, isDialog, onIntent)

        is AccountQuestion.Delete -> DeleteAccountQuestion(name, isDialog, onIntent)

        // The two sheets draw themselves.
        is AccountQuestion.Reconcile, is AccountQuestion.MergeTarget -> Unit
    }
}
