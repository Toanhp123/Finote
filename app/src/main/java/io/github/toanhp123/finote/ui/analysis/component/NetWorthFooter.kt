package io.github.toanhp123.finote.ui.analysis.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
import io.github.toanhp123.finote.ui.common.component.display.DeltaTone
import io.github.toanhp123.finote.ui.common.component.display.FinoteDeltaChip
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeleton
import io.github.toanhp123.finote.ui.common.component.display.FinoteSparkline
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

internal const val NET_WORTH_PLACEHOLDER_TAG = "netWorthPlaceholder"

/**
 * Net worth today, how it moved against last month (a chip) and its last months (a sparkline), as the body of a card
 * of its own. A [NetWorthCardUi.Shown] row is one button that opens the details; the ripple reaches the card's
 * corners because the row has no margin of its own. The title and the sparkline are line one; the total and the chip
 * share a [FlowRow] as line two, so at a large font they wrap instead of clipping. While [NetWorthCardUi.Loading] two
 * skeleton lines as tall as the row hold its place. A hidden card draws nothing, and the caller draws no card for it.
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
        is NetWorthCardUi.Shown -> ShownRow(netWorth, onClick, modifier)
    }
}

@Composable
private fun ShownRow(
    netWorth: NetWorthCardUi.Shown,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val change = netWorth.change
    // The chip and the sparkline carry a description of their own, which would replace the row's text for TalkBack
    // if the row merged them. A merging node of their own stays out of the merge: the row reads the title and total.
    val ownNode = Modifier.semantics(mergeDescendants = true) {}
    // A rise in net worth is good news, a fall is bad; no change, or no month to compare with, is neutral.
    // So are hidden amounts: the color would tell the direction.
    val tone =
        when {
            LocalAmountsHidden.current || change == null || change == 0L -> DeltaTone.Neutral
            change > 0 -> DeltaTone.Good
            else -> DeltaTone.Bad
        }
    // Two fixed lines: the title with the sparkline, then the total and the chip. Same height as the placeholder.
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = FinoteTheme.sizes.touchTarget)
                .padding(FinoteTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
    ) {
        // The sparkline closes line one, so a large total and its chip never push it onto a third line.
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = FinoteTheme.sizes.sparklineHeight),
            horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.overview_net_worth_today),
                modifier = Modifier.weight(1f),
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.caption,
            )
            // Draws nothing and takes no space under two points.
            FinoteSparkline(
                points = netWorth.points,
                tone = tone,
                contentDescription = stringResource(R.string.overview_net_worth_trend_cd),
                modifier = ownNode,
            )
        }
        // At a large font the chip wraps under the total instead of clipping.
        FlowRow(
            modifier = Modifier.fillMaxWidth().heightIn(min = FinoteTheme.sizes.chipHeight),
            horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            MoneyText(amount = netWorth.total, kind = MoneyKind.Neutral, shrinkToFit = true)
            if (change != null) FinoteDeltaChip(amount = change, percent = null, tone = tone, modifier = ownNode)
        }
    }
}

// Two skeleton lines as tall as the two lines of the row (title, then total), so nothing below jumps when it arrives.
@Composable
private fun Placeholder(modifier: Modifier = Modifier) {
    val (title, total) =
        with(LocalDensity.current) {
            FinoteTheme.typography.caption.lineHeight
                .toDp() to
                FinoteTheme.typography.amountSmall.lineHeight
                    .toDp()
        }
    Column(
        modifier =
            modifier
                .testTag(NET_WORTH_PLACEHOLDER_TAG)
                .fillMaxWidth()
                .heightIn(min = FinoteTheme.sizes.touchTarget)
                .padding(FinoteTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
    ) {
        // The first line is as tall as the sparkline, the tallest thing the row draws there.
        Box(Modifier.heightIn(min = FinoteTheme.sizes.sparklineHeight), contentAlignment = Alignment.CenterStart) {
            FinoteSkeleton(Modifier.fillMaxWidth(TITLE_WIDTH).height(title))
        }
        // The second line is as tall as the chip, the tallest thing the row draws there.
        Box(Modifier.heightIn(min = FinoteTheme.sizes.chipHeight), contentAlignment = Alignment.CenterStart) {
            FinoteSkeleton(Modifier.fillMaxWidth(PLACEHOLDER_WIDTH).height(total))
        }
    }
}

private const val TITLE_WIDTH = 0.3f
private const val PLACEHOLDER_WIDTH = 0.5f

private val PREVIEW_POINTS = listOf(10_800_000L, 11_200_000L, 11_600_000L, 12_450_000L)

@FinotePreviews
@Composable
private fun NetWorthFooterPreview() {
    FinotePreviewSurface {
        Column {
            val shown = NetWorthCardUi.Shown(total = 12_450_000, change = 850_000, points = PREVIEW_POINTS)
            NetWorthFooter(shown, onClick = {})
            NetWorthFooter(NetWorthCardUi.Loading, onClick = {})
        }
    }
}
