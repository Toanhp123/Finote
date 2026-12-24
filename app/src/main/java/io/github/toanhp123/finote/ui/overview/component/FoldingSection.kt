package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.toanhp123.finote.ui.common.component.control.FinoteFoldButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteListDivider
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection

/** A section whose [content] folds [hiddenCount] rows, with the button that opens them; no button with none folded. */
@Composable
fun FoldingSection(
    title: String,
    isExpanded: Boolean,
    hiddenCount: Int,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    FinoteSection(title = title, modifier = modifier) {
        content()
        if (hiddenCount > 0) {
            FinoteListDivider(hasLeading = true)
            FinoteFoldButton(isExpanded, hiddenCount, onToggle)
        }
    }
}
