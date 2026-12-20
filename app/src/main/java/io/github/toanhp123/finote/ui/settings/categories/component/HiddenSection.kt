package io.github.toanhp123.finote.ui.settings.categories.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.ExpandChevron
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * The hidden top-level categories: a header with their [count] that opens and closes [rows], drawn by [row].
 * The header is the first row of the list, so one divider logic covers both. [indent] is the indent of a row.
 */
@Composable
fun <T : Any> HiddenSection(
    count: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    rows: List<T>,
    modifier: Modifier = Modifier,
    indent: ((T) -> Dp)? = null,
    row: @Composable (T) -> Unit,
) {
    val items: List<T?> = listOf(null) + rows
    val none = FinoteTheme.spacing.none
    FinoteCard(modifier = modifier.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
        FinoteRowList(
            items,
            indent = { item -> item?.let { indent?.invoke(it) } ?: none },
            isShown = { isExpanded || it == null },
        ) { item ->
            if (item == null) {
                FinoteListRow(
                    title = stringResource(R.string.categories_hidden_title, count),
                    trailing = { ExpandChevron(isExpanded) },
                    onClick = onToggle,
                )
            } else {
                row(item)
            }
        }
    }
}

@FinotePreviews
@Composable
private fun HiddenSectionPreview() {
    FinotePreviewSurface {
        HiddenSection(count = 2, isExpanded = true, onToggle = {}, rows = listOf("Home", "Gym")) { name ->
            FinoteListRow(title = name)
        }
    }
}
