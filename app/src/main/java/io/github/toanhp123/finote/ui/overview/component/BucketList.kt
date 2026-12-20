package io.github.toanhp123.finote.ui.overview.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.common.component.display.DeltaTone
import io.github.toanhp123.finote.ui.common.component.display.FinoteCardInset
import io.github.toanhp123.finote.ui.common.component.display.FinoteDeltaChip
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.display.FinoteShareBar
import io.github.toanhp123.finote.ui.common.component.display.ShareSegment
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.format.moneyOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.OverviewIntent
import io.github.toanhp123.finote.ui.overview.logic.TOP_ROWS
import io.github.toanhp123.finote.ui.overview.logic.positiveTotal
import io.github.toanhp123.finote.ui.overview.logic.share
import io.github.toanhp123.finote.ui.overview.logic.topShareOf

/**
 * Spending by bucket of [report]: a share bar and its caption over the top [TOP_ROWS] rows; a row under them opens the
 * rest in place ([isExpanded]). Each row carries its share of the positive buckets and how far it moved against the
 * same period of last month. With future rows the two periods are unequal, so no row compares.
 * It draws nothing without a bucket above zero.
 */
@Composable
fun BucketList(
    report: MonthReport,
    categoriesById: Map<String, Category>,
    isExpanded: Boolean,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val buckets = report.buckets
    val total = positiveTotal(buckets)
    if (total <= 0) return
    // A null entry is the "view all" row, so it takes part in the dividers like any other row.
    val rows: List<BucketTotal?> = buckets + if (buckets.size > TOP_ROWS) listOf(null) else emptyList()
    val top = buckets.take(TOP_ROWS)
    FinoteSection(title = stringResource(R.string.overview_section_buckets), modifier = modifier) {
        ShareHeader(buckets, categoriesById)
        FinoteRowList(rows, isShown = { isExpanded || it == null || it in top }) { bucket ->
            if (bucket == null) {
                val hiddenCount = buckets.size - TOP_ROWS
                ViewAllRow(isExpanded, hiddenCount, onToggle = { onIntent(OverviewIntent.ToggleBuckets) })
            } else {
                BucketRow(
                    bucket = bucket,
                    category = bucket.categoryIn(categoriesById),
                    share = share(bucket.amount, total),
                    lastMonth = report.bucketsSamePeriodLastMonth[bucket.filter].takeUnless { report.hasFutureRows },
                    onClick = { onIntent(OverviewIntent.BucketClicked(bucket.filter)) },
                )
            }
        }
    }
}

private fun BucketTotal.categoryIn(categories: Map<String, Category>) =
    (filter as? ReportFilter.ByCategory)?.let { categories[it.categoryId] }

// The bar's parts take each row's swatch color; its caption says the same in words, so color is never the only signal.
@Composable
private fun ShareHeader(
    buckets: List<BucketTotal>,
    categoriesById: Map<String, Category>,
) {
    val segments =
        buckets.map { ShareSegment(it.amount, bucketLook(it.filter, it.categoryIn(categoriesById)).colorArgb) }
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
    category: Category?,
    share: Int?,
    lastMonth: Long?,
    onClick: () -> Unit,
) {
    val look = bucketLook(bucket.filter, category)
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
                            FinoteDeltaChip(amount = delta, percent = null, tone = toneOf(delta))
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

private class BucketLook(
    val title: String,
    @DrawableRes val iconRes: Int,
    val colorArgb: Int,
)

// A category missing from the list reads as uncategorized, like the calculator's own fallback.
@Composable
private fun bucketLook(
    filter: ReportFilter,
    category: Category?,
): BucketLook {
    val muted = FinoteTheme.scheme.onSurfaceVariant.toArgb()
    return when {
        category != null -> {
            BucketLook(displayName(category.name, category.nameKey), iconRes(category.icon), category.color)
        }

        filter is ReportFilter.TransferFees -> {
            BucketLook(stringResource(R.string.overview_bucket_fees), R.drawable.ic_swap_horiz, muted)
        }

        else -> {
            BucketLook(stringResource(R.string.transactions_uncategorized), R.drawable.ic_more_horiz, muted)
        }
    }
}
