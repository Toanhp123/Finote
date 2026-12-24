package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.cashentry.CashEntryIntent
import io.github.toanhp123.finote.ui.cashentry.CashEntryState
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle

/** "Đây là hoàn tiền" on a stored income: it opens the original picker. */
@Composable
fun MarkRefundButton(
    state: CashEntryState,
    onIntent: (CashEntryIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteButton(
        text = stringResource(R.string.refund_this_is),
        onClick = { onIntent(CashEntryIntent.ThisIsRefundClicked) },
        modifier = modifier.fillMaxWidth(),
        style = FinoteButtonStyle.Secondary,
        enabled = !state.isSaving,
    )
}
