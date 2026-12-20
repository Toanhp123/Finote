package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.display.SectionAction
import io.github.toanhp123.finote.ui.common.component.finance.BudgetRow
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.logic.AttentionRow

/**
 * What needs a look this month: [rows] (from `attentionRows`) in one card under a header whose action ([onBudgetLink])
 * opens the budget tab. With no row the block, header included, is not drawn.
 */
@Composable
fun AttentionBlock(
    rows: List<AttentionRow>,
    onCategoryClick: (String) -> Unit,
    onUncategorizedClick: () -> Unit,
    onBudgetLink: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (rows.isEmpty()) return
    FinoteSection(
        title = stringResource(R.string.overview_attention),
        modifier = modifier,
        action = SectionAction(stringResource(R.string.tab_budget), onBudgetLink),
    ) {
        FinoteRowList(rows) { row ->
            when (row) {
                is AttentionRow.Uncategorized -> {
                    UncategorizedRow(row.count, onUncategorizedClick)
                }

                is AttentionRow.Budget -> {
                    val category = row.category
                    BudgetRow(
                        status = row.status,
                        title = displayName(category.name, category.nameKey),
                        onClick = { onCategoryClick(category.id) },
                        leading = {
                            CategoryIcon(
                                iconRes = iconRes(category.icon),
                                colorArgb = category.color,
                                contentDescription = null,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun UncategorizedRow(
    count: Int,
    onClick: () -> Unit,
) {
    FinoteListRow(
        title = pluralStringResource(R.plurals.overview_uncategorized, count, count),
        leading = {
            CategoryIcon(
                iconRes = R.drawable.ic_more_horiz,
                colorArgb = FinoteTheme.scheme.onSurfaceVariant.toArgb(),
                contentDescription = null,
            )
        },
        trailing = {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                tint = FinoteTheme.scheme.onSurfaceVariant,
            )
        },
        onClick = onClick,
    )
}
