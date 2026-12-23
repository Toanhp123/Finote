package io.github.toanhp123.finote.ui.settings.recurring.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** One plan in the list: its name, what happens next in words ([detail]) and its amount. */
@Composable
fun RecurringRow(
    name: String,
    amount: Long,
    type: TransactionType,
    detail: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kind =
        when (type) {
            TransactionType.INCOME -> MoneyKind.Income
            TransactionType.TRANSFER -> MoneyKind.Transfer
            else -> MoneyKind.Expense
        }
    FinoteListRow(
        title = name,
        modifier = modifier,
        subtitle = detail,
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
            ) {
                MoneyText(amount = amount, kind = kind)
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                    tint = FinoteTheme.scheme.onSurfaceVariant,
                )
            }
        },
        onClick = onClick,
    )
}
