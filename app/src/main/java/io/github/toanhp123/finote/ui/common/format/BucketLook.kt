package io.github.toanhp123.finote.ui.common.format

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.categoryIdOrNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** How a spending bucket or an income source is drawn: its name, icon and color. */
class BucketLook(
    val title: String,
    @DrawableRes val iconRes: Int,
    val colorArgb: Int,
)

/** A category missing from [categoriesById] reads as uncategorized, like the calculator's own fallback. */
@Composable
fun bucketLook(
    filter: ReportFilter,
    categoriesById: Map<String, Category>,
): BucketLook {
    val category = filter.categoryIdOrNull?.let(categoriesById::get)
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
