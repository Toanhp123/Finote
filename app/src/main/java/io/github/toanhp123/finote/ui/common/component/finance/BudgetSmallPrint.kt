package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.wordOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.Month
import java.time.YearMonth

/**
 * The small print under a budget's bar, the same on a row and on a total card: "X / Y" (Y is what can be spent, limit
 * plus carry) with the state word, and [BudgetCarryLine].
 */
@Composable
fun BudgetSmallPrint(
    status: BudgetStatus,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        FiguresAndWord(status)
        BudgetCarryLine(status)
    }
}

/** "X / Y" under the bar and, at the end of the line, the word of a warning or a breach. The word wraps under it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FiguresAndWord(status: BudgetStatus) {
    val spent = moneyString(status.spent, MoneyKind.Neutral)
    val available = moneyString(status.available, MoneyKind.Neutral)
    val figures = "$spent / $available"
    // The bar above shows that this is spending; a screen reader has no bar, so it hears "Spent".
    val spoken =
        stringResource(R.string.budget_spent) + " " +
            spokenMoneyString(status.spent, MoneyKind.Neutral) + " / " +
            spokenMoneyString(status.available, MoneyKind.Neutral)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = figures,
            modifier =
                Modifier
                    .padding(end = FinoteTheme.spacing.sm)
                    .clearAndSetSemantics { text = AnnotatedString(spoken) },
            style = smallAmountStyle(),
        )
        wordOf(status)?.let {
            Text(stringResource(it), color = stateColor(status.state), style = FinoteTheme.typography.caption)
        }
    }
}

/** The color of the state's words: plain when normal, so only a warning or a breach stands out. */
@Composable
internal fun stateColor(state: BudgetState): Color =
    when (state) {
        BudgetState.NORMAL -> FinoteTheme.scheme.onSurface
        BudgetState.WARNING -> FinoteTheme.colors.warning.color
        BudgetState.OVER -> FinoteTheme.scheme.error
    }

/** An amount at the size of its label, so a line of small print does not mix two sizes. */
@Composable
internal fun smallAmountStyle(): TextStyle {
    val label = FinoteTheme.typography.caption
    return FinoteTheme.typography.amountSmall.copy(
        color = FinoteTheme.scheme.onSurfaceVariant,
        fontSize = label.fontSize,
        lineHeight = label.lineHeight,
    )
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
