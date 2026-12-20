package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val DEFAULT_ROWS = 5

/**
 * A column of [rows] [FinoteSkeleton] blocks, each [itemHeight] tall, the loading state of a list. [contentPadding] is
 * the padding of the list it stands in for (its `lg` sides, if the list draws them there), so the blocks line up with
 * the rows that replace them. It has no default on purpose: the side margin is drawn once, by the list or the row.
 */
@Composable
fun FinoteSkeletonList(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    rows: Int = DEFAULT_ROWS,
    itemHeight: Dp = FinoteTheme.sizes.avatar + FinoteTheme.spacing.md * 2,
) {
    Column(
        modifier = modifier.padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
    ) {
        repeat(rows) { FinoteSkeleton(Modifier.fillMaxWidth().height(itemHeight)) }
    }
}

@FinotePreviews
@Composable
private fun FinoteSkeletonListPreview() {
    // The surface already pads `lg`; the list takes none of its own.
    FinotePreviewSurface { FinoteSkeletonList(PaddingValues(), rows = 3) }
}
