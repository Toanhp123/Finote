package io.github.toanhp123.finote.ui.settings.accountactions

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.settings.accountactions.component.AccountDetailSheet
import io.github.toanhp123.finote.ui.settings.accountactions.component.AccountMenu
import io.github.toanhp123.finote.ui.settings.accountactions.component.AccountQuestions
import io.github.toanhp123.finote.ui.settings.accountedit.logic.messageRes
import kotlinx.coroutines.launch

/**
 * The sheet, menu and questions of an account, drawn over the accounts list. The page holds the [menu] request; a null
 * one closes the menu.
 */
@Composable
fun AccountActionsRoute(
    viewModel: AccountActionsViewModel,
    menu: AccountMenuRequest?,
    onMenuChange: (AccountMenuRequest?) -> Unit,
    snackbarState: FinoteSnackbarState,
    onOpenEditor: (id: String) -> Unit,
    onOpenTransactions: (id: String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val show = { message: String -> scope.launch { snackbarState.show(message) } }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is AccountActionsEffect.OpenEditor -> {
                onOpenEditor(effect.id)
            }

            is AccountActionsEffect.OpenTransactions -> {
                onOpenTransactions(effect.id)
            }

            is AccountActionsEffect.ShowDone -> {
                show(resources.doneMessage(effect))
            }

            is AccountActionsEffect.ShowError -> {
                show(resources.getString(effect.error.messageRes()))
            }

            AccountActionsEffect.ShowReconcileFailed -> {
                show(resources.getString(R.string.reconcile_error))
            }

            AccountActionsEffect.ShowStorageFailed -> {
                show(resources.getString(R.string.accounts_snack_failed))
            }

            AccountActionsEffect.ShowGone -> {
                show(resources.getString(R.string.account_snack_gone))
            }

            AccountActionsEffect.MenuFailed -> {
                onMenuChange(null)
                show(resources.getString(R.string.load_error))
            }
        }
    }
    // A read that ended starts again when the page comes back.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(AccountActionsIntent.Resumed)
        onPauseOrDispose {}
    }
    AccountActionsScreen(state, menu, onMenuChange, viewModel::onIntent)
}

@Composable
fun AccountActionsScreen(
    state: AccountActionsState,
    menu: AccountMenuRequest?,
    onMenuChange: (AccountMenuRequest?) -> Unit,
    onIntent: (AccountActionsIntent) -> Unit,
) {
    AccountDetailSheet(
        state = state,
        onIntent = onIntent,
        onOpenMenu = { id, source ->
            onMenuChange(AccountMenuRequest(id, source))
            onIntent(AccountActionsIntent.MenuRequested(id))
        },
    )
    AccountMenu(menu, state.accounts, onIntent, onDismiss = { onMenuChange(null) })
    AccountQuestions(state, onIntent)
}

private fun Resources.doneMessage(effect: AccountActionsEffect.ShowDone): String {
    val name = displayName(effect.account.name, effect.account.nameKey)
    val message =
        when (effect.done) {
            AccountDone.STARRED -> getString(R.string.account_snack_starred, name)
            AccountDone.ARCHIVED -> getString(R.string.account_snack_archived, name)
            AccountDone.UNARCHIVED -> getString(R.string.account_snack_unarchived, name)
            AccountDone.IGNORED -> getString(R.string.account_snack_ignored, name)
            AccountDone.FOLLOWED -> getString(R.string.account_snack_followed, name)
            AccountDone.DELETED -> getString(R.string.account_snack_deleted)
            AccountDone.MERGED -> getString(R.string.accounts_snack_merged)
        }
    return if (effect.isStarLost) getString(R.string.account_snack_no_primary, message) else message
}
