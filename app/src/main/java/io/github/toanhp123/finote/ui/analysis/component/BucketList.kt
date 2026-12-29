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
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.isIncome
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
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.bucketLook
import io.github.toanhp123.finote.ui.common.format.moneyOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * Spending by bucket, or income by source: a share bar and its caption over the top [TOP_ROWS] rows; a button under
 * them opens the rest in place ([isExpanded]). Each row carries its share of the positive [buckets], and how far it
 * moved against [samePeriodLastMonth] when its bucket has a baseline there; an empty map means no row compares.
 * It draws nothing without a bucket above zero.
 */
@Composable
fun BucketList(
    title: String,
    shareBarDescription: String,
    buckets: List<BucketTotal>,
    categoriesById: Map<String, Category>,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onBucketClick: (ReportFilter) -> Unit,
    modifier: Modifier = Modifier,
    samePeriodLastMonth: Map<ReportFilter, Long> = emptyMap(),
) {
    val total = positiveTotal(buckets)
    if (total <= 0) return
    val top = buckets.take(TOP_ROWS)
    FoldingSection(
        title = title,
        isExpanded = isExpanded,
        hiddenCount = buckets.size - TOP_ROWS,
        onToggle = onToggle,
        modifier = modifier,
    ) {
        ShareHeader(buckets, categoriesById, shareBarDescription)
        FinoteRowList(buckets, isShown = { isExpanded || it in top }) { bucket ->
            BucketRow(
                bucket = bucket,
                look = bucketLook(bucket.filter, categoriesById),
                share = share(bucket.amount, total),
                lastMonth = samePeriodLastMonth[bucket.filter],
                onClick = { onBucketClick(bucket.filter) },
            )
        }
    }
}

// The bar's parts take each row's swatch color; its caption says the same in words, so color is never the only signal.
@Composable
private fun ShareHeader(
    buckets: List<BucketTotal>,
    categoriesById: Map<String, Category>,
    description: String,
) {
    val segments = buckets.map { ShareSegment(it.amount, bucketLook(it.filter, categoriesById).colorArgb) }
    val count = buckets.count { it.amount > 0 }
    val topShare = topShareOf(buckets)
    val isIncome = buckets.any { it.filter.isIncome }
    FinoteCardInset {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            FinoteShareBar(segments = segments, contentDescription = description)
            Text(
                text =
                    if (count <= TOP_ROWS || topShare == null) {
                        val id = if (isIncome) R.plurals.analysis_source_count else R.plurals.overview_bucket_count
                        pluralStringResource(id, count, count)
                    } else {
                        val id =
                            if (isIncome) R.plurals.analysis_source_top_share else R.plurals.overview_bucket_top_share
                        pluralStringResource(id, count, count, topShare)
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
                // A source is money in, so it reads with a plus; a spending bucket reads by its own sign.
                val (amount, kind) =
                    if (bucket.filter.isIncome) bucket.amount to MoneyKind.Income else moneyOf(bucket.amount)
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
