package io.github.toanhp123.finote.ui.budget.component

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.finance.StressedAmountLine
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.component.finance.spokenMoneyString
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.spokenWhenHidden

/**
 * What a budget allows per day, in one sentence with one amount stressed.
 * [billsDue] is named when above zero. A null [perDay] says that the bills take all that is left.
 */
@Composable
fun BudgetPerDayLine(
    perDay: Long?,
    modifier: Modifier = Modifier,
    billsDue: Long = 0,
) {
    val bills = moneyString(billsDue, MoneyKind.Neutral)
    val daily = perDay?.let { moneyString(it, MoneyKind.Neutral) }
    val spoken =
        sentence(
            daily = perDay?.let { spokenMoneyString(it, MoneyKind.Neutral) },
            bills = spokenMoneyString(billsDue, MoneyKind.Neutral),
            hasBills = billsDue > 0,
        )
    StressedAmountLine(
        line = sentence(daily, bills, hasBills = billsDue > 0),
        amount = daily ?: bills,
        modifier = modifier.spokenWhenHidden(spoken),
    )
}

@Composable
private fun sentence(
    daily: String?,
    bills: String,
    hasBills: Boolean,
): String =
    when {
        daily == null -> stringResource(R.string.budget_bills_take_all, bills)
        hasBills -> stringResource(R.string.budget_per_day_after_bills, daily, bills)
        else -> stringResource(R.string.budget_per_day_line, daily)
    }

private const val PER_DAY_PREVIEW = 85_000L
private const val BILLS_PREVIEW = 3_480_000L

@FinotePreviews
@Composable
private fun BudgetPerDayLinePreview() {
    FinotePreviewSurface {
        Column {
            BudgetPerDayLine(perDay = PER_DAY_PREVIEW)
            BudgetPerDayLine(perDay = PER_DAY_PREVIEW, billsDue = BILLS_PREVIEW)
            BudgetPerDayLine(perDay = null, billsDue = BILLS_PREVIEW)
        }
    }
}
