package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.control.FinoteSegmented
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private val TypeOptions = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)

/**
 * The type selector. [isTransferAllowed] is false when booking a notification: it is a spend or an income. Without
 * [showsTypeSwitch] (a refund) the type is a read-only "Refund" label.
 */
@Composable
fun TypeRow(
    type: TransactionType,
    onTypeChange: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
    isTransferAllowed: Boolean = true,
    showsTypeSwitch: Boolean = true,
) {
    val expense = stringResource(R.string.cash_entry_expense)
    val income = stringResource(R.string.cash_entry_income)
    val transfer = stringResource(R.string.cash_entry_transfer)
    if (showsTypeSwitch) {
        FinoteSegmented(
            options = if (isTransferAllowed) TypeOptions else TypeOptions.dropLast(1),
            selected = type,
            onSelect = onTypeChange,
            label = {
                when (it) {
                    TransactionType.INCOME -> income
                    TransactionType.TRANSFER -> transfer
                    else -> expense
                }
            },
            modifier = modifier.fillMaxWidth(),
        )
    } else {
        // A refund changes type only through "Not a refund": the type is a label, not a choice.
        Text(
            text = stringResource(R.string.refund_label),
            modifier =
                modifier
                    .fillMaxWidth()
                    .heightIn(min = FinoteTheme.sizes.touchTarget)
                    .wrapContentHeight(Alignment.CenterVertically),
            color = FinoteTheme.scheme.onSurface,
            style = FinoteTheme.typography.heading,
        )
    }
}
