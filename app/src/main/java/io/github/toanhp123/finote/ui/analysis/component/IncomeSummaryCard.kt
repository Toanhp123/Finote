package io.github.toanhp123.finote.ui.analysis.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.IncomeReport
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.ui.analysis.logic.incomeChangeOf
import io.github.toanhp123.finote.ui.common.component.display.DeltaTone
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteDeltaChip
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.YearMonth

/** The month's income with its change against last month: here a rise is good news and a fall is bad. */
@Composable
fun IncomeSummaryCard(
    report: MonthReport,
    modifier: Modifier = Modifier,
) {
    FinoteCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.analysis_received),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.caption,
                )
                MoneyText(
                    amount = report.income,
                    kind = MoneyKind.Neutral,
                    style = FinoteTheme.typography.amountLarge,
                    shrinkToFit = true,
                )
            }
            incomeChangeOf(report)?.let { change ->
                FinoteDeltaChip(amount = change.amount, percent = change.percent, tone = toneOf(change.amount))
            }
            // Says why the chip is gone, and that "received" covers rows still to come.
            if (report.hasFutureRows) {
                Text(
                    text = stringResource(R.string.analysis_income_future_note),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.caption,
                )
            }
        }
    }
}

private fun toneOf(delta: Long) =
    when {
        delta > 0 -> DeltaTone.Good
        delta < 0 -> DeltaTone.Bad
        else -> DeltaTone.Neutral
    }

@FinotePreviews
@Composable
private fun IncomeSummaryCardPreview() {
    val report =
        MonthReport(
            month = YearMonth.of(2026, 11),
            income = 18_000_000,
            expense = 0,
            net = 18_000_000,
            buckets = emptyList(),
            merchants = emptyList(),
            expenseByCategory = emptyMap(),
            pace = Pace(percent = null, thisMonth = emptyList(), lastMonth = emptyList()),
            hasFutureRows = false,
            incomeReport = IncomeReport(lastMonth = 15_000_000, percent = 20),
        )
    FinotePreviewSurface { IncomeSummaryCard(report) }
}
