package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.Month
import java.time.YearMonth

/** What a rolling budget carried in or out. Nothing is drawn without a carry. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetCarryLine(
    status: BudgetStatus,
    modifier: Modifier = Modifier,
) {
    if (!status.budget.isRollover || status.carry == 0L) return
    val gap = Arrangement.spacedBy(FinoteTheme.spacing.xs)
    val amount = smallAmountStyle()
    // A carry in is income-colored with "+", a carry out keeps the text color with the minus sign.
    FlowRow(
        modifier = modifier,
        horizontalArrangement = gap,
        verticalArrangement = gap,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.budget_carry),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.caption,
        )
        if (status.carry > 0) {
            MoneyText(amount = status.carry, kind = MoneyKind.Income, style = amount)
        } else {
            MoneyText(amount = Math.negateExact(status.carry), kind = MoneyKind.Expense, style = amount)
        }
    }
}

private const val PREVIEW_YEAR = 2026
private const val PREVIEW_LIMIT = 2_000_000L
private const val PREVIEW_CARRY = 300_000L
private const val PREVIEW_ALERT = 80

@FinotePreviews
@Composable
private fun BudgetCarryLinePreview() {
    val month = YearMonth.of(PREVIEW_YEAR, Month.NOVEMBER)
    val status =
        BudgetStatus(
            budget = Budget("preview", null, PREVIEW_LIMIT, month, true, PREVIEW_ALERT, null, 0, 0),
            spent = 0,
            carry = PREVIEW_CARRY,
            available = PREVIEW_LIMIT + PREVIEW_CARRY,
            state = BudgetState.NORMAL,
            percent = 0,
        )
    FinotePreviewSurface { BudgetCarryLine(status) }
}
