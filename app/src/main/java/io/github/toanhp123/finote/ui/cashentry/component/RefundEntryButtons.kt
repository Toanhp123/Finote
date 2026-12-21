package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.cashentry.CashEntryIntent
import io.github.toanhp123.finote.ui.cashentry.CashEntryState
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * The way into a refund from a stored row: "Ghi hoàn tiền" on a spend with room left, "Đây là hoàn tiền" on an income.
 * The first opens the refund in place of this sheet, so it waits for the form to be saved, and says so.
 */
@Composable
fun RefundEntryButtons(
    state: CashEntryState,
    onIntent: (CashEntryIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        if (state.shouldShowRecordRefund) {
            FinoteButton(
                text = stringResource(R.string.refund_record),
                onClick = { onIntent(CashEntryIntent.RecordRefundClicked) },
                modifier = Modifier.fillMaxWidth(),
                style = FinoteButtonStyle.Secondary,
                enabled = !state.isDirty && !state.isSaving,
            )
            if (state.isDirty) {
                Text(
                    text = stringResource(R.string.refund_save_first),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.caption,
                )
            }
        }
        if (state.shouldShowMarkRefund) {
            FinoteButton(
                text = stringResource(R.string.refund_this_is),
                onClick = { onIntent(CashEntryIntent.ThisIsRefundClicked) },
                modifier = Modifier.fillMaxWidth(),
                style = FinoteButtonStyle.Secondary,
                enabled = !state.isSaving,
            )
        }
    }
}
