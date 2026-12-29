package io.github.toanhp123.finote.ui.report.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteProgressBar
import io.github.toanhp123.finote.ui.common.component.display.FinoteSectionHeading
import io.github.toanhp123.finote.ui.common.component.finance.BudgetSmallPrint
import io.github.toanhp123.finote.ui.common.format.fractionOf
import io.github.toanhp123.finote.ui.common.format.toneOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A category's budget under its page total: the bar and small print of its budget row, under a heading that says what
 * they are. [marker] is today's tick, and the heading row explains it as the Budget tab does.
 */
@Composable
fun CategoryBudgetBar(
    status: BudgetStatus,
    marker: Float?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinoteSectionHeading(stringResource(R.string.tab_budget), Modifier.weight(1f))
            if (marker != null) {
                Text(
                    text = stringResource(R.string.budget_marker_hint),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.caption,
                )
            }
        }
        FinoteCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
                FinoteProgressBar(fraction = fractionOf(status), tone = toneOf(status.state), marker = marker)
                BudgetSmallPrint(status)
            }
        }
    }
}
