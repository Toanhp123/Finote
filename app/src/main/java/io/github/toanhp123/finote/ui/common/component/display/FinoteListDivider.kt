package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** Test tag of the line drawn by [FinoteListDivider]. */
internal const val LIST_DIVIDER_TAG = "finoteListDivider"

/**
 * The 1dp line above a row.
 * It starts under that row's title and ends `md` short of the edge: [hasLeading] adds the leading slot, [indent] the
 * row's own indent, [endIndent] the row's own end inset (a list that breaks out of side padding).
 * Both insets are start/end, so they mirror in RTL.
 */
@Composable
fun FinoteListDivider(
    hasLeading: Boolean,
    modifier: Modifier = Modifier,
    indent: Dp = FinoteTheme.spacing.none,
    endIndent: Dp = FinoteTheme.spacing.none,
) {
    val spacing = FinoteTheme.spacing
    val leading = if (hasLeading) FinoteTheme.sizes.avatar + spacing.md else spacing.none
    val start = spacing.md + indent + leading
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = start, end = spacing.md + endIndent)
            .height(FinoteTheme.sizes.border)
            .background(FinoteTheme.colors.hairline)
            .testTag(LIST_DIVIDER_TAG),
    )
}

@FinotePreviews
@Composable
private fun FinoteListDividerPreview() {
    FinotePreviewSurface {
        Column {
            Text(text = "With leading")
            FinoteListDivider(hasLeading = true)
            Text(text = "Without leading")
            FinoteListDivider(hasLeading = false)
        }
    }
}
