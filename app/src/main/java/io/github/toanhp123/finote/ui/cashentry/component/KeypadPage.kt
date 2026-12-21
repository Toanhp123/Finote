package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.cashentry.CashEntryIntent
import io.github.toanhp123.finote.ui.cashentry.CashEntryPage
import io.github.toanhp123.finote.ui.cashentry.CashEntrySaveError
import io.github.toanhp123.finote.ui.cashentry.CashEntryState
import io.github.toanhp123.finote.ui.cashentry.logic.AmountResult
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextLink
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

@Composable
fun KeypadPage(
    state: CashEntryState,
    onIntent: (CashEntryIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
        state.sourceText?.let { SourceNotificationBlock(it) }
        TypeRow(
            type = state.type,
            onTypeChange = { onIntent(CashEntryIntent.TypeChanged(it)) },
            isEditing = state.isEditing,
            isSaving = state.isSaving,
            onDelete = { onIntent(CashEntryIntent.DeleteClicked) },
            isTransferAllowed = state.sourceText == null,
            showsTypeSwitch = state.shouldShowTypeSwitch,
        )
        if (state.shouldShowRecordRefund || state.shouldShowMarkRefund) RefundEntryButtons(state, onIntent)
        if (state.isEditing && state.isAutoPaired) {
            FinoteButton(
                text = stringResource(R.string.cash_entry_unpair),
                onClick = { onIntent(CashEntryIntent.UnpairClicked) },
                modifier = Modifier.fillMaxWidth(),
                style = FinoteButtonStyle.Secondary,
                enabled = !state.isSaving,
            )
        }
        AmountHeader(state)
        if (state.shouldShowRefundedTotal) {
            FinoteTextLink(
                text = stringResource(R.string.refund_refunded, moneyString(state.refundedTotal, MoneyKind.Neutral)),
                onClick = { onIntent(CashEntryIntent.RefundedTotalClicked) },
                modifier = Modifier.align(Alignment.End),
            )
        }
        // The refund link block and the selectors are one run of fields: `sm` apart, as the selectors' own cells.
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            if (state.shouldShowRefundLink) RefundLinkRow(state, onIntent)
            // The archived-account line is a helper under the account cell: `xs` below the cells.
            Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
                Selectors(state, onIntent, onDateClick = { onIntent(CashEntryIntent.PageOpened(CashEntryPage.DATE)) })
                if (state.selectedAccountId == null && state.archivedAccountName != null) {
                    Text(
                        text = stringResource(R.string.cash_entry_archived_account, state.archivedAccountName),
                        color = FinoteTheme.scheme.onSurfaceVariant,
                        style = FinoteTheme.typography.caption,
                    )
                }
            }
        }
        if (state.isEditing && state.type == TransactionType.EXPENSE) {
            ReimbursementRow(
                selected = state.reimbursement,
                onPick = { onIntent(CashEntryIntent.ReimbursementPicked(it)) },
            )
        }
        CashKeypad(onKey = { onIntent(CashEntryIntent.KeyPressed(it)) })
        if (state.isCoveredNotice) {
            CoveredNotice(onDismiss = { onIntent(CashEntryIntent.DismissFromCovered) }, enabled = !state.isSaving)
        }
    }
}

@Composable
private fun AmountHeader(
    state: CashEntryState,
    modifier: Modifier = Modifier,
) {
    // An unfinished (not positive) result must not look like an amount the user can save.
    // A refund is money in, so it looks like an income.
    val kind =
        when {
            state.result is AmountResult.NotPositive -> MoneyKind.Neutral
            state.type == TransactionType.INCOME || state.type == TransactionType.REFUND -> MoneyKind.Income
            state.type == TransactionType.TRANSFER -> MoneyKind.Neutral
            else -> MoneyKind.Expense
        }
    // The room is part of the sentence, so the amount goes through the string twin of `MoneyText`.
    val room = moneyString(state.saveErrorRoom ?: 0, MoneyKind.Neutral)
    val saveError =
        when (state.saveError) {
            null -> null
            CashEntrySaveError.GENERIC -> stringResource(R.string.cash_entry_error_save)
            CashEntrySaveError.ACCOUNT_UNUSABLE -> stringResource(R.string.cash_entry_error_account_unusable)
            CashEntrySaveError.REFUND_ROOM -> stringResource(R.string.refund_error_room, room)
            CashEntrySaveError.REFUND_BELOW -> stringResource(R.string.refund_error_below)
            CashEntrySaveError.REFUND_TYPE -> stringResource(R.string.refund_error_type)
            CashEntrySaveError.REFUND_LINK -> stringResource(R.string.refund_error_link)
        }
    AmountDisplay(
        expression = state.expression,
        result = state.result,
        kind = kind,
        modifier = modifier,
        saveError = saveError,
    )
}
