package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.PickerRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * Every offered tag with a check on the picked ones, and a button for a new tag under the list. The button stays in
 * view however long the list is.
 */
@Composable
fun TagsPage(
    tags: List<Tag>,
    selectedIds: Set<String>,
    onToggle: (String) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (tags.isEmpty()) {
                FinoteEmptyState(
                    iconRes = R.drawable.ic_label,
                    title = stringResource(R.string.tag_empty),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(tags, key = { it.id }) { tag ->
                        PickerRow(
                            title = tagTitle(tag),
                            isSelected = tag.id in selectedIds,
                            onClick = { onToggle(tag.id) },
                            icon = R.drawable.ic_label,
                            colorArgb = tag.color,
                        )
                    }
                }
            }
        }
        FinoteButton(
            text = stringResource(R.string.tag_add),
            onClick = onAdd,
            modifier = Modifier.fillMaxWidth(),
            style = FinoteButtonStyle.Secondary,
            leadingIcon = R.drawable.ic_add,
        )
    }
}

@Composable
private fun tagTitle(tag: Tag): String =
    if (tag.isArchived) stringResource(R.string.tag_archived_row, tag.name) else tag.name
