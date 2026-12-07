package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeleton
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.NetWorthChangeLine
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.NetWorthCardUi

internal const val NET_WORTH_PLACEHOLDER_TAG = "netWorthPlaceholder"

/**
 * Net worth today and how it moved against last month, as the footer of the hero card. A [NetWorthCardUi.Shown] row
 * is one button that opens the details; the ripple reaches the card's bottom corners because the row has no margin of
 * its own. The total and the change line share a [FlowRow], so at a large font the change wraps under the total
 * instead of clipping. While [NetWorthCardUi.Loading] a skeleton line as tall as the row holds its place. A hidden
 * card draws nothing: the caller passes no footer at all, so the card keeps no hairline either.
 */
@Composable
fun NetWorthFooter(
    netWorth: NetWorthCardUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (netWorth) {
        NetWorthCardUi.Hidden -> Unit
        NetWorthCardUi.Loading -> Placeholder(modifier)
        is NetWorthCardUi.Shown -> ShownRow(netWorth.total, netWorth.change, onClick, modifier)
    }
}

@Composable
private fun ShownRow(
    total: Long,
    change: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = FinoteTheme.sizes.touchTarget)
                .padding(FinoteTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.net_worth_title),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.material.labelMedium,
        )
        MoneyText(amount = total, kind = MoneyKind.Neutral, shrinkToFit = true)
        // Compact: the label already says what the figure is, and one line keeps the row as tall as its placeholder.
        if (change != null) NetWorthChangeLine(change = change, isCompact = true)
    }
}

// One skeleton line as tall as the text of the row, so nothing below it jumps when the total arrives.
@Composable
private fun Placeholder(modifier: Modifier = Modifier) {
    val line =
        with(LocalDensity.current) {
            FinoteTheme.typography.amountSmall.lineHeight
                .toDp()
        }
    Box(
        modifier =
            modifier
                .testTag(NET_WORTH_PLACEHOLDER_TAG)
                .fillMaxWidth()
                .heightIn(min = FinoteTheme.sizes.touchTarget)
                .padding(FinoteTheme.spacing.lg),
    ) {
        FinoteSkeleton(Modifier.fillMaxWidth(PLACEHOLDER_WIDTH).height(line))
    }
}

private const val PLACEHOLDER_WIDTH = 0.5f

@FinotePreviews
@Composable
private fun NetWorthFooterPreview() {
    FinotePreviewSurface {
        Column {
            NetWorthFooter(NetWorthCardUi.Shown(total = 12_450_000, change = 850_000), onClick = {})
            NetWorthFooter(NetWorthCardUi.Loading, onClick = {})
        }
    }
}
