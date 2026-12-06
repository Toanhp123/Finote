package io.github.toanhp123.finote.ui.search.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.PickerRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * The categories in two groups, expense then income, each child under its parent and indented. Hidden ones show their
 * label: a hidden category may still hold old rows. Picking a parent also finds the rows of its children.
 * "Clear filter" calls [onClear] (back to every category).
 */
@Composable
fun CategoryPickerSheet(
    isVisible: Boolean,
    categories: List<Category>,
    selectedId: String?,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val groups = remember(categories) { GROUP_TYPES.map { it to categories.inOrder(it) } }
    FinoteBottomSheet(
        isVisible = isVisible,
        onDismiss = onDismiss,
        modifier = modifier,
        footer = {
            FinoteButton(
                text = stringResource(R.string.search_clear),
                onClick = onClear,
                modifier = Modifier.fillMaxWidth().padding(top = FinoteTheme.spacing.sm),
                style = FinoteButtonStyle.Secondary,
            )
        },
    ) {
        Text(
            text = stringResource(R.string.cash_entry_category),
            modifier = Modifier.padding(bottom = FinoteTheme.spacing.sm).semantics { heading() },
            color = FinoteTheme.scheme.onSurface,
            style = FinoteTheme.typography.material.titleLarge,
        )
        groups.forEach { (type, rows) ->
            if (rows.isNotEmpty()) CategoryGroup(type, rows, selectedId, onPick)
        }
    }
}

@Composable
private fun CategoryGroup(
    type: CategoryType,
    rows: List<Category>,
    selectedId: String?,
    onPick: (String) -> Unit,
) {
    Column {
        Text(
            text = stringResource(type.groupLabelRes()),
            modifier = Modifier.padding(vertical = FinoteTheme.spacing.sm).semantics { heading() },
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.material.titleSmall,
        )
        val rowIndent = FinoteTheme.spacing.lg - FinoteTheme.spacing.md
        val childIndent = rowIndent + FinoteTheme.spacing.lg
        val indentOf = { category: Category -> if (category.parentId == null) rowIndent else childIndent }
        FinoteRowList(
            items = rows,
            modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg),
            indent = indentOf,
        ) { category ->
            PickerRow(
                title = categoryTitle(category),
                isSelected = category.id == selectedId,
                onClick = { onPick(category.id) },
                icon = iconRes(category.icon),
                colorArgb = category.color,
                indent = indentOf(category),
            )
        }
    }
}

@Composable
private fun categoryTitle(category: Category): String {
    val name = displayName(category.name, category.nameKey)
    return if (category.isHidden) "$name · ${stringResource(R.string.category_hidden_label)}" else name
}

private val GROUP_TYPES = listOf(CategoryType.EXPENSE, CategoryType.INCOME)

private fun CategoryType.groupLabelRes(): Int =
    if (this == CategoryType.EXPENSE) R.string.categories_tab_expense else R.string.categories_tab_income

/** The top-level categories of [type] in their order, each followed by its children. */
private fun List<Category>.inOrder(type: CategoryType): List<Category> {
    val childrenOf = filter { it.parentId != null }.groupBy { it.parentId }
    return filter { it.type == type && it.parentId == null }.flatMap { listOf(it) + childrenOf[it.id].orEmpty() }
}
