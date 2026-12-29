package io.github.toanhp123.finote.ui.report.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.report.model.CategoryPart
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.bucketLook
import io.github.toanhp123.finote.ui.common.format.moneyOf

/** What a category's month is made of: each subcategory, and what sits on [pageCategoryId] itself. No row opens. */
@Composable
fun CategoryPartList(
    parts: List<CategoryPart>,
    pageCategoryId: String,
    categoriesById: Map<String, Category>,
    modifier: Modifier = Modifier,
) {
    FinoteSection(title = stringResource(R.string.category_parts), modifier = modifier) {
        FinoteRowList(parts, key = { it.categoryId }) { part ->
            val look = bucketLook(ReportFilter.ByCategory(part.categoryId), categoriesById)
            FinoteListRow(
                title =
                    if (part.categoryId == pageCategoryId) stringResource(R.string.category_part_own) else look.title,
                // One TalkBack stop: the name with its amount.
                modifier = Modifier.semantics(mergeDescendants = true) {},
                leading = { CategoryIcon(look.iconRes, look.colorArgb, contentDescription = null) },
                trailing = {
                    val (amount, kind) = moneyOf(part.amount)
                    MoneyText(amount = amount, kind = kind)
                },
            )
        }
    }
}
