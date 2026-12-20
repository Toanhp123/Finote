package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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

/**
 * The small print of a budget: "Spent X / Y" (Y is what can be spent, limit plus carry) and, when the budget rolls
 * over a carry that is not zero, the carry line. [between] is drawn between the two, so a row can put its bar there.
 * Each amount is its own [MoneyText] in a [FlowRow], so a large font wraps the line instead of clipping a number.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetSmallPrint(
    status: BudgetStatus,
    modifier: Modifier = Modifier,
    between: (@Composable () -> Unit)? = null,
) {
    val gap = Arrangement.spacedBy(FinoteTheme.spacing.xs)
    val label = FinoteTheme.typography.caption
    val color = FinoteTheme.scheme.onSurfaceVariant
    // An amount at the size of its label, so a line of small print does not mix two sizes.
    val amount =
        FinoteTheme.typography.amountSmall.copy(color = color, fontSize = label.fontSize, lineHeight = label.lineHeight)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        FlowRow(
            horizontalArrangement = gap,
            verticalArrangement = gap,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = stringResource(R.string.budget_spent), color = color, style = label)
            MoneyText(amount = status.spent, kind = MoneyKind.Neutral, style = amount)
            Text(text = "/", color = color, style = label)
            MoneyText(amount = status.available, kind = MoneyKind.Neutral, style = amount)
        }
        between?.invoke()
        if (status.budget.isRollover && status.carry != 0L) {
            // A carry in is income-colored with "+", a carry out is expense-colored with the minus sign.
            FlowRow(
                horizontalArrangement = gap,
                verticalArrangement = gap,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = stringResource(R.string.budget_carry), color = color, style = label)
                if (status.carry > 0) {
                    MoneyText(amount = status.carry, kind = MoneyKind.Income, style = amount)
                } else {
                    MoneyText(amount = Math.negateExact(status.carry), kind = MoneyKind.Expense, style = amount)
                }
            }
        }
    }
}

private const val PREVIEW_YEAR = 2026
private const val PREVIEW_LIMIT = 2_000_000L
private const val PREVIEW_SPENT = 1_700_000L
private const val PREVIEW_ALERT = 80
private const val PREVIEW_PERCENT = 85

private fun previewStatus() =
    BudgetStatus(
        budget =
            Budget(
                "preview",
                null,
                PREVIEW_LIMIT,
                YearMonth.of(PREVIEW_YEAR, Month.NOVEMBER),
                false,
                PREVIEW_ALERT,
                null,
                0,
                0,
            ),
        spent = PREVIEW_SPENT,
        carry = 0,
        available = PREVIEW_LIMIT,
        state = BudgetState.WARNING,
        percent = PREVIEW_PERCENT,
    )

@FinotePreviews
@Composable
private fun BudgetSmallPrintPreview() {
    FinotePreviewSurface { BudgetSmallPrint(previewStatus()) }
}
