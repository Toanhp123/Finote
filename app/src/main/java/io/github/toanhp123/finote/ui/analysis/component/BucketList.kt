package io.github.toanhp123.finote.ui.analysis.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.analysis.AnalysisIntent
import io.github.toanhp123.finote.ui.analysis.logic.TOP_ROWS
import io.github.toanhp123.finote.ui.analysis.logic.positiveTotal
import io.github.toanhp123.finote.ui.analysis.logic.share
import io.github.toanhp123.finote.ui.analysis.logic.topShareOf
import io.github.toanhp123.finote.ui.common.component.display.DeltaTone
import io.github.toanhp123.finote.ui.common.component.display.FinoteCardInset
import io.github.toanhp123.finote.ui.common.component.display.FinoteDeltaChip
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteShareBar
import io.github.toanhp123.finote.ui.common.component.display.ShareSegment
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.BucketLook
import io.github.toanhp123.finote.ui.common.format.bucketLook
import io.github.toanhp123.finote.ui.common.format.moneyOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * Spending by bucket of [report]: a share bar and its caption over the top [TOP_ROWS] rows; a button under them opens
 * the rest in place ([isExpanded]). Each row carries its share of the positive buckets and how far it moved against the
 * same period of last month. With future rows the two periods are unequal, so no row compares.
 * It draws nothing without a bucket above zero.
 */
@Composable
fun BucketList(
    report: MonthReport,
    categoriesById: Map<String, Category>,
    isExpanded: Boolean,
    onIntent: (AnalysisIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val buckets = report.buckets
    val total = positiveTotal(buckets)
    if (total <= 0) return
    val top = buckets.take(TOP_ROWS)
    FoldingSection(
        title = stringResource(R.string.overview_section_buckets),
        isExpanded = isExpanded,
        hiddenCount = buckets.size - TOP_ROWS,
        onToggle = { onIntent(AnalysisIntent.ToggleBuckets) },
        modifier = modifier,
    ) {
        ShareHeader(buckets, categoriesById)
        FinoteRowList(buckets, isShown = { isExpanded || it in top }) { bucket ->
            BucketRow(
                bucket = bucket,
                look = bucketLook(bucket.filter, categoriesById),
                share = share(bucket.amount, total),
                lastMonth = report.bucketsSamePeriodLastMonth[bucket.filter].takeUnless { report.hasFutureRows },
                onClick = { onIntent(AnalysisIntent.BucketClicked(bucket.filter)) },
            )
        }
    }
}

// The bar's parts take each row's swatch color; its caption says the same in words, so color is never the only signal.
@Composable
private fun ShareHeader(
    buckets: List<BucketTotal>,
    categoriesById: Map<String, Category>,
) {
    val segments = buckets.map { ShareSegment(it.amount, bucketLook(it.filter, categoriesById).colorArgb) }
    val count = buckets.count { it.amount > 0 }
    val topShare = topShareOf(buckets)
    FinoteCardInset {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            FinoteShareBar(segments = segments, contentDescription = stringResource(R.string.overview_share_bar_cd))
            Text(
                text =
                    if (count <= TOP_ROWS || topShare == null) {
                        pluralStringResource(R.plurals.overview_bucket_count, count, count)
                    } else {
                        pluralStringResource(R.plurals.overview_bucket_top_share, count, count, topShare)
                    },
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.caption,
            )
        }
    }
}

// [lastMonth] is the bucket's spending in the same period of last month, null when it had none to compare.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BucketRow(
    bucket: BucketTotal,
    look: BucketLook,
    share: Int?,
    lastMonth: Long?,
    onClick: () -> Unit,
) {
    FinoteListRow(
        title = look.title,
        leading = { CategoryIcon(iconRes = look.iconRes, colorArgb = look.colorArgb, contentDescription = null) },
        trailing = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
            ) {
                val (amount, kind) = moneyOf(bucket.amount)
                MoneyText(amount = amount, kind = kind)
                if (share != null || lastMonth != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (share != null) {
                            Text(
                                text = stringResource(R.string.percent, share),
                                color = FinoteTheme.scheme.onSurfaceVariant,
                                style = FinoteTheme.typography.caption,
                            )
                        }
                        if (lastMonth != null) {
                            val delta = Math.subtractExact(bucket.amount, lastMonth)
                            // A node of its own: its description would replace the row's text for TalkBack.
                            FinoteDeltaChip(
                                amount = delta,
                                percent = null,
                                tone = toneOf(delta),
                                modifier = Modifier.semantics(mergeDescendants = true) {},
                            )
                        }
                    }
                }
            }
        },
        onClick = onClick,
    )
}

// Spending up is bad news, down is good.
private fun toneOf(delta: Long) =
    when {
        delta > 0 -> DeltaTone.Bad
        delta < 0 -> DeltaTone.Good
        else -> DeltaTone.Neutral
    }
