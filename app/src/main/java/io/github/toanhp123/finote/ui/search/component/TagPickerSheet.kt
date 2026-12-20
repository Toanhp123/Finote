package io.github.toanhp123.finote.ui.search.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.PickerRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * Every live tag, archived ones too (a trip's tag may be archived), as a multi-select: a tap on a row calls
 * [onToggle] and the sheet stays open. A row matches any of the ticked tags. "Clear filter" calls [onClear].
 */
@Composable
fun TagPickerSheet(
    isVisible: Boolean,
    tags: List<Tag>,
    selectedIds: Set<String>,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteBottomSheet(
        isVisible = isVisible,
        onDismiss = onDismiss,
        modifier = modifier,
        title = stringResource(R.string.tag_label),
        footer = {
            FinoteButton(
                text = stringResource(R.string.search_clear),
                onClick = onClear,
                modifier = Modifier.fillMaxWidth(),
                style = FinoteButtonStyle.Secondary,
            )
        },
    ) {
        val rowIndent = FinoteTheme.spacing.lg - FinoteTheme.spacing.md
        FinoteRowList(
            items = tags,
            modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg),
            indent = { rowIndent },
            endIndent = rowIndent,
        ) { tag ->
            PickerRow(
                title = tag.name,
                subtitle = if (tag.isArchived) stringResource(R.string.tag_archived_section) else null,
                isSelected = tag.id in selectedIds,
                onClick = { onToggle(tag.id) },
                icon = R.drawable.ic_label,
                colorArgb = tag.color,
                indent = rowIndent,
                endIndent = rowIndent,
            )
        }
    }
}
