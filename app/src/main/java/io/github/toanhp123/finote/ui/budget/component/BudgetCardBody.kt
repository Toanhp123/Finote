package io.github.toanhp123.finote.ui.budget.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.ui.common.component.display.FinoteProgressBar
import io.github.toanhp123.finote.ui.common.component.finance.BudgetSmallPrint
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.fractionOf
import io.github.toanhp123.finote.ui.common.format.freeOf
import io.github.toanhp123.finote.ui.common.format.perDayOf
import io.github.toanhp123.finote.ui.common.format.todayMarkerOf
import io.github.toanhp123.finote.ui.common.format.toneOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth

/**
 * What sits under the big figure of the Budget tab's total card: the per-day line (current month only), the bar with
 * today's tick and the small print. The parent card spaces its children by `xs`; so does this column. There is no
 * per-day line while [dues] is null.
 */
@Composable
fun BudgetCardBody(
    status: BudgetStatus,
    dues: MonthDues?,
    today: LocalDate,
    isCurrentMonth: Boolean,
    modifier: Modifier = Modifier,
) {
    // Null: the bills are unknown, nothing is available or the month is not the current one, so there is no line.
    val free = if (isCurrentMonth) freeOf(status, dues) else null
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        if (free != null && dues != null) {
            val perDay = perDayOf(status, dues, today)
            // Without a per-day amount there is a line only when the bills are what took the rest.
            val isTakenByBills = dues.total > 0 && status.remaining >= 0
            if (perDay != null || isTakenByBills) BudgetPerDayLine(perDay, billsDue = dues.total)
        }
        FinoteProgressBar(
            fraction = fractionOf(status),
            tone = toneOf(status.state),
            modifier = Modifier.padding(top = FinoteTheme.spacing.sm),
            marker = todayMarkerOf(today, isCurrentMonth),
        )
        BudgetSmallPrint(status)
    }
}

private const val PREVIEW_YEAR = 2026
private const val PREVIEW_DAY = 15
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
private fun BudgetCardBodyPreview() {
    FinotePreviewSurface {
        val status = previewStatus()
        val today = LocalDate.of(PREVIEW_YEAR, Month.NOVEMBER, PREVIEW_DAY)
        BudgetCardBody(status, MonthDues(status.budget.month, emptyList()), today, isCurrentMonth = true)
    }
}
