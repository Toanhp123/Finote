package io.github.toanhp123.finote.ui.settings.accountedit

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.model.defaultKind
import io.github.toanhp123.finote.ui.common.AmountsAlwaysShown
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.display.FieldSkeletons
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.layout.FinoteForm
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.settings.accountedit.component.AccountFormSection
import io.github.toanhp123.finote.ui.settings.accountedit.component.AddIdentifierDialog
import io.github.toanhp123.finote.ui.settings.accountedit.component.IdentifierSection
import io.github.toanhp123.finote.ui.settings.accountedit.component.MergeDialog
import io.github.toanhp123.finote.ui.settings.accountedit.component.RemoveIdentifierDialog
import io.github.toanhp123.finote.ui.settings.accountedit.logic.messageRes
import kotlinx.coroutines.launch

private const val SKELETON_FIELDS = 4

/**
 * [onClose] runs when the screen should leave. A non-null message says why (the account was merged or gone):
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
    // The user types or confirms an amount here: it stays readable.
    AmountsAlwaysShown {
        // The overlays are drawn after the body in the same Box, so an inline overlay (preview mode) covers the
        // top bar.
        Box(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                val title = if (isCreate) R.string.account_edit_title_new else R.string.account_edit_title_edit
                FinoteTopBar(
                    title = stringResource(title),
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
                        state.stored?.takeIf { it.type != AccountType.CASH }?.let {
                            IdentifierSection(stored = it, identifiers = state.identifiers, onIntent = onIntent)
                        }
                    }
                }
            }
            EditDialogs(state, onIntent)
        }
    }
}

/** Keeps the last dialog while it fades out, so the text does not blank. */
@Composable
private fun EditDialogs(
    state: AccountEditState,
    onIntent: (AccountEditIntent) -> Unit,
) {
    val isVisible = state.dialog != null
    when (val shown = rememberLastNonNull(state.dialog)) {
        is AccountEditDialog.Merge -> {
            MergeDialog(
                question = shown.question,
                isVisible = isVisible,
                onConfirm = { onIntent(AccountEditIntent.MergeConfirmed) },
                onDismiss = { onIntent(AccountEditIntent.DialogDismissed) },
            )
        }

        AccountEditDialog.AddIdentifier -> {
            AddIdentifierDialog(isVisible, state.stored?.type.defaultKind(), onIntent)
        }

        is AccountEditDialog.RemoveLastIdentifier -> {
            RemoveIdentifierDialog(isVisible, onIntent)
        }

        null -> {
            return
        }
    }
}

@StringRes
private fun CloseReason.messageRes(): Int =
    when (this) {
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
