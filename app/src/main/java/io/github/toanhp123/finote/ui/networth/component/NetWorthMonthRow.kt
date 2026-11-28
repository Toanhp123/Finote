package io.github.toanhp123.finote.ui.networth.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.NetWorthChangeLine
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMonthYear
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * One month of the exact numbers behind the chart: the total and the change against the month before.
 * It is what TalkBack reads, since the chart draws no amounts.
 * The total moves under the month when the two do not fit, so a month name is never broken in the middle.
 */
@Composable
fun NetWorthMonthRow(
    month: NetWorthMonth,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    FinoteCard(modifier = modifier.semantics(mergeDescendants = true) {}) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatMonthYear(month.month, locale),
                color = FinoteTheme.scheme.onSurface,
                style = FinoteTheme.typography.material.bodyLarge,
            )
            MoneyText(amount = month.total, kind = MoneyKind.Neutral)
        }
        month.change?.let { change ->
            NetWorthChangeLine(change = change, modifier = Modifier.align(Alignment.End), isCompact = true)
        }
    }
}
