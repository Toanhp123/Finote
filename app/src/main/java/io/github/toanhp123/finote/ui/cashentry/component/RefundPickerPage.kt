package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.cashentry.RefundLinkUi
import io.github.toanhp123.finote.ui.cashentry.logic.detail
import io.github.toanhp123.finote.ui.cashentry.logic.title
import io.github.toanhp123.finote.ui.common.component.control.PickerRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.display.finoteRowItems
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val NONE_KEY = "refund_none"
private const val SKELETON_KEY = "refund_loading"
private const val SKELETON_ROWS = 3

/**
 * The original picker: "no original" first, always, then the spends the refund may be linked to ([candidates], already
 * ordered). A null [candidates] is the load; the skeleton stands under the first row, which already works.
 * [selectedId] is the current original; [isNoneSelected] marks the first row for a refund that has none.
 */
@Composable
fun RefundPickerPage(
    candidates: List<RefundLinkUi>?,
    selectedId: String?,
    isNoneSelected: Boolean,
    onPick: (String?) -> Unit,
    modifier: Modifier = Modifier,
    indent: Dp = FinoteTheme.spacing.none,
    endIndent: Dp = FinoteTheme.spacing.none,
) {
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    // A null row is "no original": one list, so the divider under it is drawn like the others.
    val rows = listOf<RefundLinkUi?>(null) + candidates.orEmpty()
    LazyColumn(modifier = modifier) {
        finoteRowItems(
            rows,
            hasLeading = false,
            key = { it?.id ?: NONE_KEY },
            indent = { indent },
            endIndent = endIndent,
        ) { row ->
            if (row == null) {
                PickerRow(
                    title = stringResource(R.string.refund_no_original),
                    isSelected = isNoneSelected,
                    onClick = { onPick(null) },
                    indent = indent,
                    endIndent = endIndent,
                )
            } else {
                PickerRow(
                    title = row.title(resources),
                    isSelected = row.id == selectedId,
                    onClick = { onPick(row.id) },
                    subtitle = row.detail(moneyString(row.amount, MoneyKind.Neutral), locale),
                    indent = indent,
                    endIndent = endIndent,
                )
            }
        }
        if (candidates == null) {
            item(key = SKELETON_KEY) {
                FinoteSkeletonList(
                    contentPadding =
                        PaddingValues(
                            start = FinoteTheme.spacing.md + indent,
                            top = FinoteTheme.spacing.md,
                            end = FinoteTheme.spacing.md + endIndent,
                        ),
                    rows = SKELETON_ROWS,
                )
            }
        }
    }
}
