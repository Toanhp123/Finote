package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeleton
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * Net worth today as one row that opens the details. While it loads a skeleton as tall as the figure holds the place of
 * the total and nothing can be tapped. A hidden one draws nothing.
 */
@Composable
fun NetWorthRow(
    netWorth: NetWorthCardUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (netWorth == NetWorthCardUi.Hidden) return
    val total = (netWorth as? NetWorthCardUi.Shown)?.total
    FinoteCard(modifier = modifier.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
        FinoteListRow(
            title = stringResource(R.string.net_worth_title),
            trailing = { TotalAndChevron(total) },
            onClick = onClick.takeIf { total != null },
        )
    }
}

@Composable
private fun TotalAndChevron(total: Long?) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (total == null) {
            val height =
                with(LocalDensity.current) {
                    FinoteTheme.typography.amountSmall.lineHeight
                        .toDp()
                }
            FinoteSkeleton(Modifier.width(FinoteTheme.sizes.titleMinWidth).height(height))
        } else {
            // Weighted, so a long total shrinks and leaves the chevron its width.
            MoneyText(
                amount = total,
                kind = MoneyKind.Neutral,
                modifier = Modifier.weight(1f, fill = false),
                shrinkToFit = true,
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(FinoteTheme.sizes.iconMd),
            tint = FinoteTheme.scheme.onSurfaceVariant,
        )
    }
}
