package io.github.toanhp123.finote.ui.search.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.IncomeExpense
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * Expense and income of the rows found, by the report rules, then a note that nothing else is counted. Each amount is
 * its own [MoneyText] in a [FlowRow], so a large font moves one pair to the next line instead of cutting a number.
 * Expense below zero (refunds above spending) reads as the refund words with the amount's absolute value.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchTotalLine(
    totals: IncomeExpense,
    modifier: Modifier = Modifier,
) {
    val isRefund = totals.expense < 0
    Column(
        modifier = modifier.padding(horizontal = FinoteTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        ) {
            TotalPart(
                label = stringResource(if (isRefund) R.string.overview_spent_refund else R.string.cash_entry_expense),
                amount = if (isRefund) Math.negateExact(totals.expense) else totals.expense,
            )
            TotalPart(label = stringResource(R.string.cash_entry_income), amount = totals.income)
        }
        Text(
            text = stringResource(R.string.search_total_note),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.material.bodySmall,
        )
    }
}

@Composable
private fun TotalPart(
    label: String,
    amount: Long,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.material.bodyMedium,
        )
        MoneyText(amount = amount, kind = MoneyKind.Neutral, style = FinoteTheme.typography.amountMedium)
    }
}
