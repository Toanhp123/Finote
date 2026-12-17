package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.ExpandChevron
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

// Its title lines up with the bucket titles, so it holds an empty slot as wide as their icon.
@Composable
fun ViewAllRow(
    isExpanded: Boolean,
    hiddenCount: Int,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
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
        modifier = modifier,
    )
}
