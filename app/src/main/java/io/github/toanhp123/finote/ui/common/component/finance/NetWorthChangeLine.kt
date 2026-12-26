package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val RISE_ARROW = "▲"
private const val FALL_ARROW = "▼"

/**
 * How net worth moved against the month before: an arrow, the signed [change] and "vs last month". A rise is green and
 * a fall is red: a bad change, unlike ordinary spending. The sign is in the text and the color follows it. Zero reads
 * as "no change". [isCompact] drops the words, for a list row. The line wraps, so it holds at a large font scale.
 * While amounts are hidden it draws nothing: the arrow and the color would give the direction.
 */
@Composable
fun NetWorthChangeLine(
    change: Long,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false,
) {
    if (LocalAmountsHidden.current) return
    val muted = FinoteTheme.scheme.onSurfaceVariant
    val style = FinoteTheme.typography.material.labelMedium
    if (change == 0L) {
        val text = stringResource(if (isCompact) R.string.net_worth_unchanged_short else R.string.net_worth_unchanged)
        Text(text = text, modifier = modifier, color = muted, style = style)
        return
    }
    val isRise = change > 0
    val kind = if (isRise) MoneyKind.Income else MoneyKind.Expense
    val tone = if (isRise) FinoteTheme.colors.income.color else FinoteTheme.colors.expense.color
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // The sign of the amount says the same in words, so TalkBack skips the glyph.
        Text(
            text = if (isRise) RISE_ARROW else FALL_ARROW,
            modifier = Modifier.clearAndSetSemantics {},
            color = tone,
            style = style,
        )
        MoneyText(amount = change, kind = kind, style = FinoteTheme.typography.amountSmall.copy(color = tone))
        if (!isCompact) {
            Text(text = stringResource(R.string.net_worth_vs_last_month), color = muted, style = style)
        }
    }
}

@FinotePreviews
@Composable
private fun NetWorthChangeLinePreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            NetWorthChangeLine(change = 4_200_000)
            NetWorthChangeLine(change = -4_200_000)
            NetWorthChangeLine(change = 0)
            NetWorthChangeLine(change = 4_200_000, isCompact = true)
        }
    }
}
