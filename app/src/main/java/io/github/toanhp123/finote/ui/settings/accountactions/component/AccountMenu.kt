package io.github.toanhp123.finote.ui.settings.accountactions.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountAction
import io.github.toanhp123.finote.domain.account.service.AccountActionRules
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteContextMenu
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteMenuItem
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsIntent
import io.github.toanhp123.finote.ui.settings.accountactions.AccountMenuRequest

/**
 * The actions of one account. A null [request] closes the menu; [onDismiss] asks for that. Until [accounts] are read
 * the request waits; when they do not hold its account, it is dropped.
 */
@Composable
fun AccountMenu(
    request: AccountMenuRequest?,
    accounts: List<Account>?,
    onIntent: (AccountActionsIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    val account = request?.let { asked -> accounts?.firstOrNull { it.id == asked.accountId } }
    val isGone = request != null && accounts != null && account == null
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(isGone) { if (isGone) currentOnDismiss() }
    // The menu keeps its row and items while it leaves.
    val shown =
        rememberLastNonNull(
            account?.let { request to AccountActionRules.actionsOf(it, accounts.orEmpty()) },
        )
    val (menu, actions) = shown ?: return
    FinoteContextMenu(
        isVisible = account != null,
        source = menu.source,
        items =
            actions.map { action ->
                menuItem(action) {
                    onDismiss()
                    onIntent(AccountActionsIntent.ActionPicked(menu.accountId, action))
                }
            },
        onDismiss = onDismiss,
    )
}

@Composable
private fun menuItem(
    action: AccountAction,
    onClick: () -> Unit,
): FinoteMenuItem {
    val (iconRes, labelRes) =
        when (action) {
            AccountAction.EDIT -> R.drawable.ic_edit to R.string.action_edit
            AccountAction.RECONCILE -> R.drawable.ic_account_balance_wallet to R.string.account_edit_correct_balance
            AccountAction.SET_PRIMARY -> R.drawable.ic_stars to R.string.account_edit_star
            AccountAction.MERGE -> R.drawable.ic_merge to R.string.accounts_merge_into
            AccountAction.IGNORE -> R.drawable.ic_visibility_off to R.string.accounts_ignore_action
            AccountAction.FOLLOW_AGAIN -> R.drawable.ic_visibility to R.string.accounts_follow_again
            AccountAction.ARCHIVE -> R.drawable.ic_archive to R.string.account_edit_archive
            AccountAction.UNARCHIVE -> R.drawable.ic_archive to R.string.account_edit_unarchive
            AccountAction.DELETE -> R.drawable.ic_delete to R.string.account_edit_delete
        }
    return FinoteMenuItem(
        iconRes = iconRes,
        label = stringResource(labelRes),
        onClick = onClick,
        isDestructive = action == AccountAction.DELETE,
    )
}
