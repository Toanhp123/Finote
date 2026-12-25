package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.ui.overview.BudgetUi
import io.github.toanhp123.finote.ui.overview.OverviewState
import java.math.BigDecimal
import java.math.RoundingMode

private const val SHARE_SCALE = 4

/** How much of the hero's bar the bills take, as a share of what can be spent; 0 when there is nothing to share. */
fun reservedShareOf(
    status: BudgetStatus,
    dues: MonthDues?,
): Float {
    // A rolling budget can carry out all of its limit, so there is nothing to divide by.
    if (dues == null || status.available <= 0) return 0f
    return BigDecimal
        .valueOf(dues.total)
        .divide(BigDecimal.valueOf(status.available), SHARE_SCALE, RoundingMode.HALF_UP)
        .toFloat()
}

/** The budget on the hero, or null while there is none or its read failed. */
fun budgetForBlocks(state: OverviewState): BudgetUi.Loaded? = state.hero?.budget as? BudgetUi.Loaded
