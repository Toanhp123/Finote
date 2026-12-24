package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * Draws [items] as rows with a [FinoteListDivider] between them, none before the first or after the last.
 * [indent] gives the indent of an item's row, so the divider above it starts at that row's title. [endIndent] is the
 * end inset every row shares, so the divider ends where the rows' content does.
 * An item with [isShown] false is not drawn; when that changes, its row and the divider above it grow or fold.
 * With [key] a row's state follows its item, not its position, so a row added above does not take it over.
 */
@Composable
fun <T> FinoteRowList(
    items: List<T>,
    modifier: Modifier = Modifier,
    hasLeading: Boolean = true,
    indent: ((T) -> Dp)? = null,
    endIndent: Dp = FinoteTheme.spacing.none,
    isShown: (T) -> Boolean = { true },
    key: ((T) -> Any)? = null,
    row: @Composable (T) -> Unit,
) {
    Column(modifier) {
        // The first shown row has no divider above it, even when hidden rows come before it.
        var hasShownBefore = false
        items.forEach { item ->
            // Without a key every item has the same one, which leaves the state positional.
            androidx.compose.runtime.key(key?.invoke(item)) {
                val hasDivider = hasShownBefore
                val shown = isShown(item)
                hasShownBefore = hasShownBefore || shown
                AnimatedVisibility(
                    visible = shown,
                    enter = FinoteTheme.motion.expandEnter,
                    exit = FinoteTheme.motion.expandExit,
                ) {
                    Column {
                        if (hasDivider) {
                            FinoteListDivider(hasLeading, indent = indent.of(item), endIndent = endIndent)
                        }
                        row(item)
                    }
                }
            }
        }
    }
}

/** [FinoteRowList] for a lazy list. [key] is the item key, as in `items`. A null [endIndent] is none. */
fun <T> LazyListScope.finoteRowItems(
    items: List<T>,
    hasLeading: Boolean = true,
    key: ((T) -> Any)? = null,
    indent: ((T) -> Dp)? = null,
    endIndent: Dp? = null,
    row: @Composable (T) -> Unit,
) {
    itemsIndexed(items, key = key?.let { k -> { _, item -> k(item) } }) { index, item ->
        Column {
            if (index > 0) {
                FinoteListDivider(
                    hasLeading,
                    indent = indent.of(item),
                    endIndent = endIndent ?: FinoteTheme.spacing.none,
                )
            }
            row(item)
        }
    }
}

@Composable
private fun <T> ((T) -> Dp)?.of(item: T): Dp = this?.invoke(item) ?: FinoteTheme.spacing.none

@FinotePreviews
@Composable
private fun FinoteRowListPreview() {
    FinotePreviewSurface {
        FinoteSection(title = "Accounts") {
            FinoteRowList(items = listOf("Cash", "Bank", "Wallet")) { name ->
                FinoteListRow(
                    title = name,
                    subtitle = "Subtitle",
                    leading = { Box(Modifier.size(FinoteTheme.sizes.avatar)) },
                    onClick = {},
                )
            }
        }
    }
}
