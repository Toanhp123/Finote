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
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.ui.analysis.AnalysisIntent
import io.github.toanhp123.finote.ui.analysis.logic.BucketRise
import io.github.toanhp123.finote.ui.analysis.logic.averagePerDay
import io.github.toanhp123.finote.ui.analysis.logic.biggestRise
import io.github.toanhp123.finote.ui.common.component.display.DeltaTone
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteCardInset
import io.github.toanhp123.finote.ui.common.component.display.FinoteDeltaChip
import io.github.toanhp123.finote.ui.common.component.display.FinoteListDivider
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.SpentChangeChip
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.bucketLook
import io.github.toanhp123.finote.ui.common.format.spentChangeOf
import io.github.toanhp123.finote.ui.common.format.spentFigureOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * The month's spending at a glance: what was spent with its change against the same days of last month, the bucket
 * that rose most (a tap opens it) and the average per day. A line with nothing to say is left out.
 */
@Composable
fun SpendingSummaryCard(
    report: MonthReport,
    categoriesById: Map<String, Category>,
    onIntent: (AnalysisIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rise = biggestRise(report)
    val average = averagePerDay(report.pace)
    FinoteCard(modifier = modifier.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
        FinoteCardInset { SpentFigure(report) }
        if (rise != null) {
            FinoteListDivider(hasLeading = true)
            RiseRow(rise, categoriesById) { onIntent(AnalysisIntent.BucketClicked(rise.filter)) }
        }
        if (average != null) {
            FinoteListDivider(hasLeading = false)
            FinoteListRow(
                title = stringResource(R.string.analysis_average),
                // One TalkBack stop: the label with its amount.
                modifier = Modifier.semantics(mergeDescendants = true) {},
                trailing = { MoneyText(amount = average, kind = MoneyKind.Neutral) },
            )
        }
    }
}

@Composable
private fun SpentFigure(report: MonthReport) {
    val (label, amount) = spentFigureOf(report.expense)
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        ) {
            Text(
                text = stringResource(label),
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.caption,
            )
            MoneyText(
                amount = amount,
                kind = MoneyKind.Neutral,
                style = FinoteTheme.typography.amountLarge,
                shrinkToFit = true,
            )
        }
        spentChangeOf(report)?.let { SpentChangeChip(it) }
    }
}

@Composable
private fun RiseRow(
    rise: BucketRise,
    categoriesById: Map<String, Category>,
    onClick: () -> Unit,
) {
    val look = bucketLook(rise.filter, categoriesById)
    FinoteListRow(
        title = look.title,
        subtitle = stringResource(R.string.analysis_biggest_rise),
        leading = { CategoryIcon(iconRes = look.iconRes, colorArgb = look.colorArgb, contentDescription = null) },
        // A node of its own: the chip's description would replace the row's text for TalkBack.
        trailing = {
            FinoteDeltaChip(
                amount = rise.amount,
                percent = null,
                tone = DeltaTone.Bad,
                modifier = Modifier.semantics(mergeDescendants = true) {},
            )
        },
        onClick = onClick,
    )
}
