package io.github.toanhp123.finote.ui.settings.categoryedit.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.common.component.control.PickerRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewGreenArgb
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * The parents a category may take, plus "None" for the top level. [selectedId] is the draft's parent; the row of it
 * shows a check. A pick calls [onPick] with the parent id or null.
 */
@Composable
fun ParentPickerSheet(
    isVisible: Boolean,
    parents: List<Category>,
    selectedId: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteBottomSheet(
        isVisible = isVisible,
        onDismiss = onDismiss,
        modifier = modifier,
        title = stringResource(R.string.category_edit_parent),
    ) {
        // The null entry is the "None" row, first in the list. The rows escape the sheet padding, then indent so their
        // titles sit at the sheet content edge.
        val rowIndent = FinoteTheme.spacing.lg - FinoteTheme.spacing.md
        FinoteRowList(
            items = listOf(null) + parents,
            modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg),
            indent = { rowIndent },
            endIndent = rowIndent,
        ) { parent ->
            if (parent == null) {
                PickerRow(
                    title = stringResource(R.string.category_edit_parent_none),
                    isSelected = selectedId == null,
                    onClick = { onPick(null) },
                    indent = rowIndent,
                    reserveLeading = true,
                    endIndent = rowIndent,
                )
            } else {
                PickerRow(
                    title = displayName(parent.name, parent.nameKey),
                    isSelected = parent.id == selectedId,
                    onClick = { onPick(parent.id) },
                    subtitle = if (parent.isHidden) stringResource(R.string.category_hidden_label) else null,
                    icon = iconRes(parent.icon),
                    colorArgb = parent.color,
                    indent = rowIndent,
                    endIndent = rowIndent,
                )
            }
        }
    }
}

@FinotePreviews
@Composable
private fun ParentPickerSheetPreview() {
    FinotePreviewSurface {
        ParentPickerSheet(
            isVisible = true,
            parents = listOf(previewParent("a", "Food", false), previewParent("b", "Transport", true)),
            selectedId = "a",
            onPick = {},
            onDismiss = {},
        )
    }
}

private fun previewParent(
    id: String,
    name: String,
    isHidden: Boolean,
) = Category(
    id = id,
    name = name,
    nameKey = null,
    icon = "restaurant",
    color = PreviewGreenArgb,
    type = CategoryType.EXPENSE,
    parentId = null,
    isSystemDefault = false,
    isHidden = isHidden,
    sortOrder = 0,
    createdAt = 0L,
    updatedAt = 0L,
    deletedAt = null,
)
