package io.github.toanhp123.finote.ui.common.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.SwipeRowLayout
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

@PreviewTest
@FinotePreviews
@Composable
private fun SwipeRowBeforeThresholdPreview() = SwipedRows(offset = 72.dp, isPastThreshold = false)

@PreviewTest
@FinotePreviews
@Composable
private fun SwipeRowPastThresholdPreview() = SwipedRows(offset = 180.dp, isPastThreshold = true)

@PreviewTest
@FinotePreviews
@Composable
private fun SwipeRowEditPreview() = SwipedRows(offset = (-180).dp, isPastThreshold = true)

/** A row at rest, then a plain and a muted row moved by [offset]; below 0 it shows the edit side. */
@Composable
private fun SwipedRows(
    offset: Dp,
    isPastThreshold: Boolean,
) {
    val moved = with(LocalDensity.current) { offset.toPx() }
    FinotePreviewSurface {
        FinoteCard(contentPadding = FinoteTheme.spacing.none) {
            Row(title = "At rest", isMuted = false)
            SwipeRowLayout(offset = { -moved }, isPastThreshold = isPastThreshold) {
                Row(title = "Swiped", isMuted = false)
            }
            SwipeRowLayout(offset = { -moved }, isPastThreshold = isPastThreshold) {
                Row(title = "Swiped, muted", isMuted = true)
            }
        }
    }
}

@Composable
private fun Row(
    title: String,
    isMuted: Boolean,
) {
    TransactionRow(
        title = title,
        subtitle = "Cash",
        amount = 45_000,
        kind = MoneyKind.Expense,
        iconRes = R.drawable.ic_restaurant,
        colorArgb = PreviewRedArgb,
        isMuted = isMuted,
    )
}
