package io.github.toanhp123.finote.ui.settings.accountedit

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.error.AccountError
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.model.SYSTEM_CASH_ACCOUNT_ID
import io.github.toanhp123.finote.domain.account.model.defaultKind
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.display.FieldSkeletons
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowIcon
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.layout.FinoteForm
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.accountedit.component.AccountFormSection
import io.github.toanhp123.finote.ui.settings.accountedit.component.AddIdentifierDialog
import io.github.toanhp123.finote.ui.settings.accountedit.component.CardSummarySection
import io.github.toanhp123.finote.ui.settings.accountedit.component.DeleteAccountDialog
import io.github.toanhp123.finote.ui.settings.accountedit.component.IdentifierSection
import io.github.toanhp123.finote.ui.settings.accountedit.component.IgnoreDialog
import io.github.toanhp123.finote.ui.settings.accountedit.component.MergeDialog
import io.github.toanhp123.finote.ui.settings.accountedit.component.MergeTargetPickerSheet
import io.github.toanhp123.finote.ui.settings.accountedit.component.RemoveIdentifierDialog
import io.github.toanhp123.finote.ui.settings.accountedit.logic.messageRes
import io.github.toanhp123.finote.ui.transactions.component.ReconcileSheet
import kotlinx.coroutines.launch

private const val SKELETON_FIELDS = 4

/**
 * [onClose] runs when the screen should leave. A non-null message says why (the account was deleted, merged or gone):
 * the host shows it, because the message must outlive this screen.
 */
@Composable
fun AccountEditRoute(
    viewModel: AccountEditViewModel,
    snackbarState: FinoteSnackbarState,
    onClose: (message: String?) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is AccountEditEffect.Close -> {
                onClose(effect.reason?.let { resources.getString(it.messageRes()) })
            }

            is AccountEditEffect.ShowError -> {
                scope.launch { snackbarState.show(resources.message(effect.error)) }
            }

            is AccountEditEffect.ShowReconcileFailed -> {
                scope.launch { snackbarState.show(resources.getString(R.string.reconcile_error)) }
            }

            AccountEditEffect.ShowNoMergeTarget -> {
                scope.launch { snackbarState.show(resources.getString(R.string.account_edit_no_merge_target)) }
            }

            AccountEditEffect.ShowStorageFailed -> {
                scope.launch { snackbarState.show(resources.getString(R.string.accounts_snack_failed)) }
            }
        }
    }
    AccountEditScreen(state, viewModel::onIntent, onBack = { onClose(null) }, modifier, contentPadding)
}

/** [contentPadding] is `padding.page`: [FinoteForm] pads itself with it, so the Save footer sits on the keyboard. */
@Composable
fun AccountEditScreen(
    state: AccountEditState,
    onIntent: (AccountEditIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val draft = state.draft
    val isCreate = state.stored == null && draft != null
    val isContent = !state.hasError && draft != null
    // A new state per content body, so the form does not return at an old scroll.
    val formScroll = key(isContent) { rememberScrollState() }
    // The overlays are drawn after the body in the same Box, so an inline overlay (preview mode) covers the top bar.
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            FinoteTopBar(
                title =
                    stringResource(if (isCreate) R.string.account_edit_title_new else R.string.account_edit_title_edit),
                onBack = onBack,
                isDividerShown = isContent && formScroll.canScrollBackward,
            )
            if (state.hasError) {
                FinoteErrorState(onRetry = { onIntent(AccountEditIntent.RetryClicked) })
            } else if (draft == null) {
                // Loading: one block per field, no footer.
                FinoteForm(contentPadding = contentPadding) { FieldSkeletons(SKELETON_FIELDS) }
            } else {
                FinoteForm(
                    contentPadding = contentPadding,
                    scrollState = formScroll,
                    footer = {
                        FinoteButton(
                            text = stringResource(R.string.cash_entry_save),
                            onClick = { onIntent(AccountEditIntent.SaveClicked) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = draft.name.isNotBlank(),
                            isLoading = state.isSaving,
                        )
                    },
                ) {
                    AccountFormSection(
                        draft = draft,
                        stored = state.stored,
                        bankApps = state.bankApps,
                        onDraftChange = { onIntent(AccountEditIntent.DraftChanged(it)) },
                    )
                    state.stored?.let { EditSections(state, it, onIntent) }
                }
            }
        }
        AccountEditOverlays(state, onIntent)
    }
}

/**
 * What an existing account adds to the form, each block a group of the form (`xl` apart): the card summary, balance,
 * star, masked numbers and the actions on the account. Delete comes last.
 */
@Composable
private fun ColumnScope.EditSections(
    state: AccountEditState,
    stored: Account,
    onIntent: (AccountEditIntent) -> Unit,
) {
    state.cardSummary?.let { CardSummarySection(it) }
    BalanceAndStar(stored, onIntent)
    if (stored.type != AccountType.CASH) {
        IdentifierSection(stored = stored, identifiers = state.identifiers, onIntent = onIntent)
    }
    AccountActions(stored, onIntent)
}

@Composable
private fun BalanceAndStar(
    stored: Account,
    onIntent: (AccountEditIntent) -> Unit,
) {
    // A provisional start is edited in the form; an archived or ignored account must be restored first.
    val canCorrect = stored.isInitialized && stored.isUsable
    if (!stored.isPrimary && !stored.isUsable) return
    // Only a usable account can take the star, and no use case removes it: it moves when another account takes it.
    val rows =
        buildList {
            if (canCorrect) add(BalanceRow.Correct)
            if (stored.isPrimary) {
                add(BalanceRow.Primary)
            } else if (stored.isUsable) {
                add(BalanceRow.Star)
            }
        }
    FinoteCard(modifier = Modifier.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
        FinoteRowList(rows) { row ->
            when (row) {
                BalanceRow.Correct -> {
                    FinoteListRow(
                        title = stringResource(R.string.account_edit_correct_balance),
                        leading = {
                            FinoteRowIcon(R.drawable.ic_account_balance_wallet, FinoteTheme.scheme.onSurfaceVariant)
                        },
                        trailing = { MoneyText(amount = stored.currentBalance, kind = MoneyKind.Neutral) },
                        onClick = { onIntent(AccountEditIntent.ReconcileClicked) },
                    )
                }

                BalanceRow.Primary -> {
                    FinoteListRow(title = stringResource(R.string.account_edit_primary), leading = { StarIcon() })
                }

                BalanceRow.Star -> {
                    FinoteListRow(
                        title = stringResource(R.string.account_edit_star),
                        leading = { StarIcon() },
                        onClick = { onIntent(AccountEditIntent.StarToggled) },
                    )
                }
            }
        }
    }
}

private enum class BalanceRow { Correct, Primary, Star }

@Composable
private fun StarIcon() {
    FinoteRowIcon(R.drawable.ic_stars, FinoteTheme.scheme.primary)
}

@Composable
private fun ColumnScope.AccountActions(
    stored: Account,
    onIntent: (AccountEditIntent) -> Unit,
) {
    // Only an account with a bank key can have a twin to merge with or notifications to ignore.
    val rows =
        buildList {
            if (stored.bankPackageName != null) {
                add(ActionRow.Merge)
                add(if (stored.isIgnored) ActionRow.FollowAgain else ActionRow.Ignore)
            }
            add(ActionRow.Archive)
        }
    FinoteCard(modifier = Modifier.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
        FinoteRowList(rows, hasLeading = false) { row -> ActionRowItem(row, stored, onIntent) }
    }
    if (stored.id != SYSTEM_CASH_ACCOUNT_ID) {
        FinoteButton(
            text = stringResource(R.string.account_edit_delete),
            onClick = { onIntent(AccountEditIntent.DeleteClicked) },
            modifier = Modifier.fillMaxWidth(),
            style = FinoteButtonStyle.Danger,
        )
    }
}

private enum class ActionRow { Merge, FollowAgain, Ignore, Archive }

@Composable
private fun ActionRowItem(
    row: ActionRow,
    stored: Account,
    onIntent: (AccountEditIntent) -> Unit,
) {
    when (row) {
        ActionRow.Merge -> {
            FinoteListRow(
                title = stringResource(R.string.accounts_merge_into),
                onClick = { onIntent(AccountEditIntent.MergeClicked) },
            )
        }

        ActionRow.FollowAgain -> {
            FinoteListRow(
                title = stringResource(R.string.accounts_follow_again),
                subtitle = stringResource(R.string.accounts_ignored_label),
                onClick = { onIntent(AccountEditIntent.FollowAgainClicked) },
            )
        }

        ActionRow.Ignore -> {
            FinoteListRow(
                title = stringResource(R.string.accounts_ignore_action),
                onClick = { onIntent(AccountEditIntent.IgnoreClicked) },
            )
        }

        ActionRow.Archive -> {
            FinoteListRow(
                title =
                    stringResource(
                        if (stored.isArchived) R.string.account_edit_unarchive else R.string.account_edit_archive,
                    ),
                subtitle = if (stored.isArchived) stringResource(R.string.account_edit_archived_hint) else null,
                onClick = { onIntent(AccountEditIntent.ArchiveToggled) },
            )
        }
    }
}

@Composable
private fun AccountEditOverlays(
    state: AccountEditState,
    onIntent: (AccountEditIntent) -> Unit,
) {
    EditDialogs(state, onIntent)
    MergeTargetPickerSheet(picker = state.dialog as? AccountEditDialog.MergeTargetPicker, onIntent = onIntent)
    ReconcileSheet(
        account = state.stored.takeIf { state.dialog == AccountEditDialog.Reconcile },
        onSubmit = { onIntent(AccountEditIntent.ReconcileSubmitted(it)) },
        onDismiss = { onIntent(AccountEditIntent.DialogDismissed) },
    )
}

/** Keeps the last dialog while it fades out, so the text does not blank. The two sheets draw themselves. */
@Composable
private fun EditDialogs(
    state: AccountEditState,
    onIntent: (AccountEditIntent) -> Unit,
) {
    val isVisible = state.dialog != null
    when (val shown = rememberLastNonNull(state.dialog)) {
        is AccountEditDialog.Merge -> MergeDialog(shown, isVisible, onIntent)
        is AccountEditDialog.Ignore -> IgnoreDialog(shown, isVisible, onIntent)
        AccountEditDialog.Delete -> DeleteAccountDialog(isVisible, onIntent)
        AccountEditDialog.AddIdentifier -> AddIdentifierDialog(isVisible, state.stored?.type.defaultKind(), onIntent)
        is AccountEditDialog.RemoveLastIdentifier -> RemoveIdentifierDialog(isVisible, onIntent)
        is AccountEditDialog.MergeTargetPicker, AccountEditDialog.Reconcile, null -> Unit
    }
}

@StringRes
private fun CloseReason.messageRes(): Int =
    when (this) {
        CloseReason.DELETED -> R.string.account_snack_deleted
        CloseReason.MERGED -> R.string.accounts_snack_merged
        CloseReason.GONE -> R.string.account_snack_gone
    }

/** The message of a refused change. A taken number names its holder, and the rule that blocks a merge, if any. */
private fun Resources.message(error: AccountError): String =
    if (error is AccountError.IdentifierTaken) {
        val taken = getString(error.messageRes(), this.displayName(error.holder.name, error.holder.nameKey))
        error.mergeRejection?.let { "$taken ${getString(it.messageRes())}" } ?: taken
    } else {
        getString(error.messageRes())
    }
