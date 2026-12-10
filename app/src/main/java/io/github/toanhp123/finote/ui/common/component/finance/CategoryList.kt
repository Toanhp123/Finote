package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.common.component.control.PickerRow
import io.github.toanhp123.finote.ui.common.component.display.finoteRowItems
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val CHILD_DEPTH = 1
private const val NO_CATEGORY_KEY = "no_category"

/** [categoryItems] in a [LazyColumn] of its own. */
@Composable
fun CategoryList(
    categories: List<Category>,
    selectedId: String?,
    onPick: (String?) -> Unit,
    modifier: Modifier = Modifier,
    isNoneShown: Boolean = true,
    indent: Dp = FinoteTheme.spacing.none,
    endIndent: Dp = FinoteTheme.spacing.none,
) {
    val step = FinoteTheme.spacing.xl
    LazyColumn(modifier = modifier) {
        categoryItems(categories, selectedId, onPick, isNoneShown, PaddingValues(start = indent, end = endIndent), step)
    }
}

/** [categoryItems] with [indent] at the start and no inset at the end. */
fun LazyListScope.categoryItems(
    categories: List<Category>,
    selectedId: String?,
    onPick: (String?) -> Unit,
    isNoneShown: Boolean,
    indent: Dp,
    step: Dp,
) = categoryItems(categories, selectedId, onPick, isNoneShown, PaddingValues(start = indent), step)

/**
 * An optional flat "no category" row ([isNoneShown]), then each top-level category with its children indented below it.
 * [insets] moves every row in at the start and the end, and the dividers end at its end inset too: for a list that
 * escapes the side padding of its parent. Only its start and end are read. [step] moves a child in. For a screen that
 * puts the list in a [LazyColumn] with other content (the theme is read by the caller, not here).
 */
fun LazyListScope.categoryItems(
    categories: List<Category>,
    selectedId: String?,
    onPick: (String?) -> Unit,
    isNoneShown: Boolean,
    insets: PaddingValues,
    step: Dp,
) {
    // Start and end do not depend on the direction; Ltr is only needed to ask.
    val indent = insets.calculateStartPadding(LayoutDirection.Ltr)
    val endIndent = insets.calculateEndPadding(LayoutDirection.Ltr)
    // The "none" row is the first entry, a null category; it takes part in the list so a divider falls under it.
    val tree: List<Pair<Category?, Int>> = categories.asTree()
    val rows = if (isNoneShown) listOf<Pair<Category?, Int>>(null to 0) + tree else tree
    finoteRowItems(
        rows,
        key = { (category, _) -> category?.id ?: NO_CATEGORY_KEY },
        indent = { (_, depth) -> indent + step * depth },
        endIndent = endIndent,
    ) { (category, depth) ->
        if (category == null) {
            PickerRow(
                title = stringResource(R.string.cash_entry_no_category),
                isSelected = selectedId == null,
                onClick = { onPick(null) },
                indent = indent,
                reserveLeading = true,
                endIndent = endIndent,
            )
        } else {
            PickerRow(
                title = displayName(category.name, category.nameKey),
                isSelected = category.id == selectedId,
                onClick = { onPick(category.id) },
                icon = iconRes(category.icon),
                colorArgb = category.color,
                indent = indent + step * depth,
                endIndent = endIndent,
            )
        }
    }
}

/** Roots first, each followed by its children. A category whose parent is missing counts as a root. */
private fun List<Category>.asTree(): List<Pair<Category, Int>> {
    val ids = mapTo(HashSet()) { it.id }
    val children = filter { it.parentId in ids }.groupBy { it.parentId }
    return filter { it.parentId == null || it.parentId !in ids }
        .flatMap { root -> listOf(root to 0) + children[root.id].orEmpty().map { it to CHILD_DEPTH } }
}

@FinotePreviews
@Composable
private fun CategoryListPreview() {
    FinotePreviewSurface {
        CategoryList(
            categories =
                listOf(
                    previewCategory("food", "Food", parentId = null),
                    previewCategory("coffee", "Coffee", parentId = "food"),
                    previewCategory("ride", "Transport", parentId = null),
                ),
            selectedId = "coffee",
            onPick = {},
        )
    }
}

private fun previewCategory(
    id: String,
    name: String,
    parentId: String?,
) = Category(
    id = id,
    name = name,
    nameKey = null,
    icon = "restaurant",
    color = PreviewRedArgb,
    type = CategoryType.EXPENSE,
    parentId = parentId,
    isSystemDefault = false,
    isHidden = false,
    sortOrder = 0,
    createdAt = 0L,
    updatedAt = 0L,
    deletedAt = null,
)
