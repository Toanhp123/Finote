package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.recurring.model.DueBill
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeleton
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.BudgetUi
import io.github.toanhp123.finote.ui.overview.HeroUi
import io.github.toanhp123.finote.ui.overview.OverviewState
import java.time.YearMonth

/**
 * A sample budget hero with a per-day line and a bills line, the card most users with a budget see, drawn invisibly
 * under a skeleton so the content below does not jump, whatever the net worth row and font scale. Without a budget the
 * skeleton is taller than the card that replaces it; the screen then animates the height.
 */
@Composable
fun HeroSkeleton(
    state: OverviewState,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        val sample = state.copy(hero = sampleHero(state.month))
        OverviewHero(sample, {}, Modifier.alpha(0f).clearAndSetSemantics {})
        FinoteSkeleton(Modifier.matchParentSize(), FinoteTheme.shapes.xl)
    }
}

private const val SAMPLE_LIMIT = 10_000_000L
private const val SAMPLE_SPENT = 4_000_000L
private const val SAMPLE_BILL = 1_000_000L
private const val SAMPLE_ALERT = 80
private const val SAMPLE_PERCENT = 40

// Made-up figures that are never shown: only the height of the card they draw counts.
private fun sampleHero(month: YearMonth): HeroUi {
    val budget = Budget("sample", null, SAMPLE_LIMIT, month, false, SAMPLE_ALERT, null, 0, 0)
    val total = BudgetStatus(budget, SAMPLE_SPENT, 0, SAMPLE_LIMIT, BudgetState.NORMAL, SAMPLE_PERCENT)
    val day = month.atEndOfMonth()
    val plan =
        RecurringPlan(
            id = "sample",
            name = "",
            amount = SAMPLE_BILL,
            type = TransactionType.EXPENSE,
            accountId = "sample",
            toAccountId = null,
            categoryId = null,
            merchantName = null,
            frequency = RecurrenceFrequency.MONTHLY,
            intervalCount = 1,
            startDate = day,
            nextDueDate = day,
            shouldAutoCreate = false,
            autoWriteFrom = day,
            remindDaysBefore = 0,
            isActive = true,
            createdAt = 0,
            updatedAt = 0,
        )
    val pace = Pace(percent = null, thisMonth = emptyList(), lastMonth = emptyList())
    val report = MonthReport(month, 0, 0, 0, emptyList(), emptyList(), emptyMap(), pace, hasFutureRows = false)
    val dues = MonthDues(month, listOf(DueBill(plan, listOf(day))))
    return HeroUi(month, report, BudgetUi.Loaded(total, attention = emptyList()), dues)
}
