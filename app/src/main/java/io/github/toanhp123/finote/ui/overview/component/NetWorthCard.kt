package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.NetWorthChangeLine
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** Net worth today and how it moved against last month. The whole card is one button that opens the details. */
@Composable
fun NetWorthCard(
    total: Long,
    change: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
            Text(
                text = stringResource(R.string.net_worth_title),
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.material.labelMedium,
            )
            MoneyText(
                amount = total,
                kind = MoneyKind.Neutral,
                style = FinoteTheme.typography.amountLarge,
                shrinkToFit = true,
            )
            if (change != null) NetWorthChangeLine(change = change)
        }
    }
}
