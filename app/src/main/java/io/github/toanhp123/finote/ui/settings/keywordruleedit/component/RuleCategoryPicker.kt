package io.github.toanhp123.finote.ui.settings.keywordruleedit.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.common.component.control.FinoteSegmented
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * The head of the category choice: a label and an Expense or Income tab ([type]). The categories of that type follow
 * as rows of the same `LazyColumn` (see `categoryItems`), so the form and the list scroll as one.
 */
@Composable
fun RuleCategoryPicker(
    type: CategoryType,
    onTypeChange: (CategoryType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabLabels =
        mapOf(
            CategoryType.EXPENSE to stringResource(R.string.categories_tab_expense),
            CategoryType.INCOME to stringResource(R.string.categories_tab_income),
        )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        Text(
            text = stringResource(R.string.keyword_rule_edit_category),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.material.labelMedium,
        )
        FinoteSegmented(
            options = CategoryType.entries,
            selected = type,
            onSelect = onTypeChange,
            label = { tabLabels.getValue(it) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
