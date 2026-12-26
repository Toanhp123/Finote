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
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.ui.analysis.logic.CashFlowNote
import io.github.toanhp123.finote.ui.analysis.logic.cashFlowNoteOf
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.finance.FinoteStatPair
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.StatItem
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.component.finance.spokenMoneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.spentFigureOf
import io.github.toanhp123.finote.ui.common.spokenWhenHidden
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.YearMonth

/**
 * The month's net with income and spending under it, and a sentence on what was kept or overspent. The net says "so
 * far" only while [report]'s month is [currentMonth] and nothing in it is dated ahead.
 */
@Composable
fun CashFlowSummaryCard(
    report: MonthReport,
    currentMonth: YearMonth,
    modifier: Modifier = Modifier,
) {
    val isSoFar = report.month == currentMonth && !report.hasFutureRows
    val (spentLabel, spent) = spentFigureOf(report.expense)
    FinoteCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
            ) {
                Text(
                    text = stringResource(if (isSoFar) R.string.analysis_net_so_far else R.string.balance_net),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.caption,
                )
                MoneyText(
                    amount = report.net,
                    kind = MoneyKind.Neutral,
                    style = FinoteTheme.typography.amountLarge,
                    shrinkToFit = true,
                )
            }
            FinoteStatPair(
                first = StatItem(stringResource(R.string.balance_income), report.income),
                second = StatItem(stringResource(spentLabel), spent),
            )
            cashFlowNoteOf(report)?.let { NoteText(it) }
        }
    }
}

@Composable
private fun NoteText(note: CashFlowNote) {
    val text: String
    val spoken: String
    when (note) {
        is CashFlowNote.Kept -> {
            text = stringResource(R.string.analysis_kept, note.percent)
            spoken = text
        }

        is CashFlowNote.Overspent -> {
            text = stringResource(R.string.analysis_overspent, moneyString(note.by, MoneyKind.Neutral))
            spoken = stringResource(R.string.analysis_overspent, spokenMoneyString(note.by, MoneyKind.Neutral))
        }
    }
    Text(
        text = text,
        modifier = Modifier.spokenWhenHidden(spoken),
        color = FinoteTheme.scheme.onSurfaceVariant,
        style = FinoteTheme.typography.body,
    )
}
