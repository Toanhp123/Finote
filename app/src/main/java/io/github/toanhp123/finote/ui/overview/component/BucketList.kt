package io.github.toanhp123.finote.ui.overview.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.common.component.display.ExpandChevron
import io.github.toanhp123.finote.ui.common.component.display.FinoteCardInset
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.format.moneyOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.logic.positiveTotal
import io.github.toanhp123.finote.ui.overview.logic.share

private const val TOP_BUCKETS = 5
private const val PERCENT_BASE = 100f

/**
 * Spending by bucket. The top [TOP_BUCKETS] show; a row under them opens the rest in place ([isExpanded]).
 * With [hasShares] each row carries its share and a bar, both measured against the positive buckets.
 */
@Composable
fun BucketList(
    buckets: List<BucketTotal>,
    categoriesById: Map<String, Category>,
    hasShares: Boolean,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onBucketClick: (ReportFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = positiveTotal(buckets)
    // A null entry is the "view all" row, so it takes part in the dividers like any other row.
    val rows: List<BucketTotal?> = buckets + if (buckets.size > TOP_BUCKETS) listOf(null) else emptyList()
    val top = buckets.take(TOP_BUCKETS)
    FinoteSection(title = stringResource(R.string.overview_section_buckets), modifier = modifier) {
        if (buckets.isEmpty()) {
            FinoteCardInset {
                Text(
                    text = stringResource(R.string.overview_buckets_empty),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.material.bodyMedium,
                )
            }
        } else {
            FinoteRowList(rows, isShown = { isExpanded || it == null || it in top }) { bucket ->
                if (bucket == null) {
                    ViewAllRow(isExpanded = isExpanded, hiddenCount = buckets.size - TOP_BUCKETS, onToggle = onToggle)
                } else {
                    BucketRow(
                        bucket = bucket,
                        category = (bucket.filter as? ReportFilter.ByCategory)?.let { categoriesById[it.categoryId] },
                        share = if (hasShares) share(bucket.amount, total) else null,
                        hasBar = hasShares,
                        onClick = { onBucketClick(bucket.filter) },
                    )
                }
            }
        }
    }
}

// Its title lines up with the bucket titles, so it holds an empty slot as wide as their icon.
@Composable
private fun ViewAllRow(
    isExpanded: Boolean,
    hiddenCount: Int,
    onToggle: () -> Unit,
) {
    FinoteListRow(
        title =
            if (isExpanded) {
                stringResource(R.string.action_collapse)
            } else {
                stringResource(R.string.overview_buckets_view_all, hiddenCount)
            },
        leading = { Spacer(Modifier.size(FinoteTheme.sizes.avatar)) },
        trailing = { ExpandChevron(isExpanded = isExpanded) },
        onClick = onToggle,
    )
}

// The bar is inside the click area, so a tap on it opens the bucket too.
@Composable
private fun BucketRow(
    bucket: BucketTotal,
    category: Category?,
    share: Int?,
    hasBar: Boolean,
    onClick: () -> Unit,
) {
    val look = bucketLook(bucket.filter, category)
    Column(Modifier.clickable(role = Role.Button, onClick = onClick)) {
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
                    if (share != null) {
                        Text(
                            text = stringResource(R.string.overview_share, share),
                            color = FinoteTheme.scheme.onSurfaceVariant,
                            style = FinoteTheme.typography.material.labelSmall,
                        )
                    }
                }
            },
        )
        if (hasBar) {
            ShareBar(
                barFraction = (share ?: 0) / PERCENT_BASE,
                modifier =
                    Modifier.padding(
                        start = FinoteTheme.spacing.md,
                        end = FinoteTheme.spacing.md,
                        bottom = FinoteTheme.spacing.md,
                    ),
            )
        }
    }
}

// A negative bucket has no share, so its bar is the empty track.
@Composable
private fun ShareBar(
    barFraction: Float,
    modifier: Modifier = Modifier,
) {
    val scheme = FinoteTheme.scheme
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(FinoteTheme.sizes.barHeight)
                .clip(FinoteTheme.shapes.full)
                .background(scheme.surfaceVariant),
    ) {
        Box(Modifier.fillMaxWidth(barFraction).fillMaxHeight().background(scheme.primary))
    }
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
