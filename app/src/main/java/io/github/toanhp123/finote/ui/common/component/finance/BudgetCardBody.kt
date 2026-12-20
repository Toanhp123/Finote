package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.ui.common.component.display.FinoteProgressBar
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.fractionOf
import io.github.toanhp123.finote.ui.common.format.perDayOf
import io.github.toanhp123.finote.ui.common.format.todayMarkerOf
import io.github.toanhp123.finote.ui.common.format.toneOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth

/**
 * What sits under the big figure of a total-budget card: the per-day line (current month only), the bar with today's
 * tick and the small print. Shared by the Budget tab's total card and the Overview hero, so the two cannot drift. The
 * parent card spaces its children by `xs`; so does this column.
 */
@Composable
fun BudgetCardBody(
    status: BudgetStatus,
    today: LocalDate,
    isCurrentMonth: Boolean,
    modifier: Modifier = Modifier,
) {
    val perDay = if (isCurrentMonth) perDayOf(status, today) else null
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        if (perDay != null) BudgetPerDayLine(perDay)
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
        BudgetCardBody(previewStatus(), LocalDate.of(PREVIEW_YEAR, Month.NOVEMBER, PREVIEW_DAY), isCurrentMonth = true)
    }
}
