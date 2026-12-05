package io.github.toanhp123.finote.ui.networth.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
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
 * The change line goes under the total at the end edge while the month and the total share a line, and under both at
 * the start edge once they wrap: one alignment per state.
 */
@Composable
fun NetWorthMonthRow(
    month: NetWorthMonth,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    FinoteCard(modifier = modifier.semantics(mergeDescendants = true) {}) {
        MonthLayout(gap = FinoteTheme.spacing.xs, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = formatMonthYear(month.month, locale),
                color = FinoteTheme.scheme.onSurface,
                style = FinoteTheme.typography.material.bodyLarge,
            )
            MoneyText(amount = month.total, kind = MoneyKind.Neutral)
            month.change?.let { NetWorthChangeLine(change = it, isCompact = true) }
        }
    }
}

/** Children in order: month, total, and the change line when there is one. */
@Composable
private fun MonthLayout(
    gap: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val totalWidth = measurables[1].maxIntrinsicWidth(constraints.maxHeight)
        val monthWidth = measurables[0].maxIntrinsicWidth(constraints.maxHeight)
        val isInline = monthWidth + gapPx + totalWidth <= constraints.maxWidth
        val month = measurables[0].measure(loose)
        val total = measurables[1].measure(loose)
        val change = measurables.getOrNull(2)?.measure(loose)
        val lineHeight = if (isInline) maxOf(month.height, total.height) else month.height
        val changeTop = if (isInline) lineHeight + gapPx else lineHeight + gapPx + total.height + gapPx
        val height = if (change == null) changeTop - gapPx else changeTop + change.height
        layout(constraints.maxWidth, constraints.constrainHeight(height)) {
            if (isInline) {
                month.placeRelative(0, (lineHeight - month.height) / 2)
                total.placeRelative(constraints.maxWidth - total.width, (lineHeight - total.height) / 2)
                change?.placeRelative(constraints.maxWidth - change.width, changeTop)
            } else {
                month.placeRelative(0, 0)
                total.placeRelative(0, lineHeight + gapPx)
                change?.placeRelative(0, changeTop)
            }
        }
    }
}
